package com.example.myapp.agent

import com.example.myapp.ApiProvider
import com.example.myapp.ChatMessage
import com.example.myapp.KeyAttempt
import com.example.myapp.RawStreamResult
import com.example.myapp.ThinkingMode
import com.example.myapp.gson
import com.example.myapp.streamChatCompletion
import com.example.myapp.withKeyRotation
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ═══════════════════════════════════════════════════
//  Agent 引擎：流式 + 多工具 + 风险审批的多轮循环
// ═══════════════════════════════════════════════════

class AgentEngine(
    /** 整个供应商（含多密钥与轮换策略）——轮换在引擎内部完成，调用方不必关心用哪条 key。 */
    private val provider: ApiProvider,
    private val model: String,
    tools: List<Tool>,
    private val ctx: ToolContext,
    private val approvalPolicy: ApprovalPolicy,
    private val maxRounds: Int,
    private val prefs: android.content.SharedPreferences?
) {
    private val toolsByName: Map<String, Tool> = tools.associateBy { it.name }
    private val toolDefs = tools.map { it.toDefinition() }

    /**
     * 运行 Agent 循环。
     *
     * @param systemPrompt 系统提示词（可空）
     * @param history      对话历史（仅取 user/assistant；末尾应为当前用户消息）
     * @param onEvent      过程事件回调（可能在 IO 线程触发，处理方需自行切主线程）
     * @param confirm      审批回调：返回 true 表示用户同意执行
     * @return 最后一轮的原始结果（含 usage / finishReason）
     */
    suspend fun run(
        systemPrompt: String,
        history: List<ChatMessage>,
        temperature: Float,
        topP: Float,
        maxTokens: Int,
        thinkingMode: ThinkingMode = ThinkingMode.OFF,
        onEvent: suspend (AgentEvent) -> Unit,
        confirm: suspend (tool: Tool, argsPretty: String) -> Boolean
    ): RawStreamResult = withContext(Dispatchers.IO) {
        val apiMessages = ArrayList<Map<String, Any>>()
        if (systemPrompt.isNotBlank()) apiMessages.add(mapOf("role" to "system", "content" to systemPrompt))
        // 带 tools 的请求必须把历史轮次的思考内容原样回传（DeepSeek 官方 Thinking Mode 要求，否则 400）。
        val includeReasoning = thinkingMode != ThinkingMode.OFF
        for (m in history) {
            if (m.role == "user" || m.role == "assistant") apiMessages.add(buildMessage(m, includeReasoning))
        }

        var round = 0
        var last = RawStreamResult()
        while (round < maxRounds) {
            round++
            onEvent(AgentEvent.RoundStarted(round))

            // 密钥轮换：401/403/429/5xx 时自动换下一条 key 重试（已在输出内容则不重试，避免半截重复）
            var streamed = false
            val attempt = withKeyRotation(provider) { key ->
                val started = System.currentTimeMillis()
                val r = streamChatCompletion(
                    baseUrl = provider.baseUrl, apiKey = key, model = model,
                    apiMessages = apiMessages, tools = toolDefs,
                    temperature = temperature, topP = topP, maxTokens = maxTokens,
                    thinkingMode = thinkingMode,
                    thinkingStyle = provider.thinkingStyle,
                    onDelta = { c, rs ->
                        if (c.isNotEmpty() || rs.isNotEmpty()) {
                            streamed = true
                            onEvent(AgentEvent.Delta(c, rs))
                        }
                    },
                    prefs = prefs,
                    protocol = provider.protocol
                )
                KeyAttempt(
                    payload = r,
                    success = r.error.isEmpty(),
                    httpCode = r.httpCode,
                    error = r.error,
                    latencyMs = System.currentTimeMillis() - started,
                    streamed = streamed,
                    retryAfterSec = r.retryAfterSec
                )
            }
            val result = attempt.payload
                ?: RawStreamResult(error = attempt.error, httpCode = attempt.httpCode)
            if (result.error.isNotEmpty()) {
                onEvent(AgentEvent.Failed(result.error))
                return@withContext result
            }
            last = result

            // 无工具调用 → 最终回答，结束
            if (result.toolCalls.isEmpty()) {
                if (result.content.isBlank()) {
                    onEvent(AgentEvent.Failed("模型未返回内容（该模型可能不支持 function-calling 流式响应，可尝试关闭 Agent 引擎）"))
                }
                return@withContext result
            }

            // 记录 assistant 的 tool_calls 消息。content 为空时省略该字段：
            // 部分服务商（百炼 Qwen 等）对「空字符串 content + tool_calls」会报错，需省略或置 null。
            val assistantMsg = LinkedHashMap<String, Any>()
            assistantMsg["role"] = "assistant"
            // 本轮的思考内容也要随 tool_calls 一起回传，否则下一轮带 tools 的请求会 400。
            if (thinkingMode != ThinkingMode.OFF && result.reasoning.isNotEmpty()) {
                assistantMsg["reasoning_content"] = result.reasoning
            }
            if (result.content.isNotBlank()) assistantMsg["content"] = result.content
            assistantMsg["tool_calls"] = result.toolCalls.map { tc ->
                mapOf(
                    "id" to tc.id,
                    "type" to "function",
                    "function" to mapOf(
                        "name" to (tc.function?.name ?: ""),
                        "arguments" to (tc.function?.arguments ?: "")
                    )
                )
            }
            apiMessages.add(assistantMsg)

            // 逐个执行工具调用
            for (tc in result.toolCalls) {
                val name = tc.function?.name ?: ""
                val argsJson = parseArgs(tc.function?.arguments)
                val argsPretty = prettyArgs(argsJson)
                val tool = toolsByName[name]

                if (tool == null) {
                    onEvent(AgentEvent.ToolStarted(tc.id, name, argsPretty, RiskLevel.READ))
                    val msg = "未知工具「$name」，已忽略。"
                    onEvent(AgentEvent.ToolFinished(tc.id, name, "未知工具", false))
                    apiMessages.add(toolMsg(tc.id, msg))
                    continue
                }

                onEvent(AgentEvent.ToolStarted(tc.id, name, argsPretty, tool.risk))

                // 审批门
                if (approvalPolicy.requiresConfirmation(tool.risk)) {
                    val approved = confirm(tool, argsPretty)
                    if (!approved) {
                        onEvent(AgentEvent.ToolFinished(tc.id, name, "已取消", false))
                        apiMessages.add(toolMsg(tc.id, "用户拒绝执行该操作。请不要重试，改为向用户说明或询问。"))
                        continue
                    }
                }

                val toolResult = try {
                    tool.execute(argsJson, ctx)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ToolResult(content = "工具执行异常：${e.message}", success = false, summary = "执行异常")
                }
                val summary = toolResult.summary.ifEmpty { if (toolResult.success) "完成" else "失败" }
                onEvent(AgentEvent.ToolFinished(tc.id, name, summary, toolResult.success))
                apiMessages.add(toolMsg(tc.id, toolResult.content))
            }
        }

        onEvent(AgentEvent.Failed("已达到最大工具轮数（$maxRounds）。"))
        last
    }

    // ── helpers ──────────────────────────────────────

    /**
     * 把历史消息转成 API 消息。
     *
     * [includeReasoning] 为 true（思考模式开启）时，assistant 历史消息会额外带上 `reasoning_content`：
     * DeepSeek 官方要求带 tools 的请求把之前所有轮次的思考内容原样回传，否则 400；
     * 不带 tools 时该字段会被忽略。content 的形状（字符串 / 图文 parts）保持不变。
     */
    private fun buildMessage(m: ChatMessage, includeReasoning: Boolean): Map<String, Any> {
        val imgs = m.attachments.filter { it.isImage && it.base64Data.isNotEmpty() }
        val msg = LinkedHashMap<String, Any>()
        msg["role"] = m.role
        if (imgs.isEmpty()) {
            msg["content"] = m.content
        } else {
            val parts = ArrayList<Map<String, Any>>()
            if (m.content.isNotEmpty()) parts.add(mapOf("type" to "text", "text" to m.content))
            for (img in imgs) {
                val mime = img.mimeType.ifEmpty { "image/jpeg" }
                parts.add(mapOf("type" to "image_url", "image_url" to mapOf("url" to "data:$mime;base64,${img.base64Data}")))
            }
            msg["content"] = parts
        }
        if (includeReasoning && m.role == "assistant" && m.reasoningContent.isNotEmpty()) {
            msg["reasoning_content"] = m.reasoningContent
        }
        return msg
    }

    private fun parseArgs(raw: String?): JsonObject =
        try { gson.fromJson(raw ?: "{}", JsonObject::class.java) ?: JsonObject() } catch (_: Exception) { JsonObject() }

    private fun toolMsg(callId: String, content: String): Map<String, Any> =
        mapOf("role" to "tool", "tool_call_id" to callId, "content" to content)
}

/**
 * 敏感参数名：值一律打码，不进入展示串。
 *
 * 这些值会经 `Screens.kt` 写进 `agent_step` 消息并落进 `sessions`，
 * 而 `sessions` 在导出白名单里 → 全量备份文件中明文出现，用户分享备份即外泄。
 * key 必然来自用户自己刚发的消息，所以增量危害有限，但这份复制毫无必要且不可撤销。
 */
private val SENSITIVE_ARG_KEYS = setOf(
    "api_key", "apikey", "key", "token", "password", "secret", "authorization", "auth"
)

/** 打码阈值：短于它的敏感值只露首尾，长于它的连首尾都不给。 */
private const val SECRET_MASK_MIN = 8

/** 把参数 JSON 压缩为便于展示的 key=value 串；敏感字段打码。 */
internal fun prettyArgs(args: JsonObject): String {
    if (args.size() == 0) return ""
    return args.entrySet().joinToString(", ") { (k, v) ->
        val s = when {
            v.isJsonNull -> "null"
            v.isJsonPrimitive -> v.asString
            else -> v.toString()
        }
        val short = when {
            // 敏感字段：连长度都不暴露，只说明已打码
            k.lowercase() in SENSITIVE_ARG_KEYS -> "***"
            s.length > 60 -> s.take(60) + "…"
            else -> s
        }
        "$k=$short"
    }
}

/** 掩码展示（保留给需要看到"确实有值"的场景；当前 prettyArgs 直接用 "***"）。 */
internal fun maskSecret(value: String): String =
    if (value.length <= SECRET_MASK_MIN) "***"
    else value.take(2) + "***" + value.takeLast(2)
