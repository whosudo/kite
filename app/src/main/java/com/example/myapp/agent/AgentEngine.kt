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
        for (m in history) {
            if (m.role == "user" || m.role == "assistant") apiMessages.add(buildMessage(m))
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

    private fun buildMessage(m: ChatMessage): Map<String, Any> {
        val imgs = m.attachments.filter { it.isImage && it.base64Data.isNotEmpty() }
        if (imgs.isEmpty()) return mapOf("role" to m.role, "content" to m.content)
        val parts = ArrayList<Map<String, Any>>()
        if (m.content.isNotEmpty()) parts.add(mapOf("type" to "text", "text" to m.content))
        for (img in imgs) {
            val mime = img.mimeType.ifEmpty { "image/jpeg" }
            parts.add(mapOf("type" to "image_url", "image_url" to mapOf("url" to "data:$mime;base64,${img.base64Data}")))
        }
        return mapOf("role" to m.role, "content" to parts)
    }

    private fun parseArgs(raw: String?): JsonObject =
        try { gson.fromJson(raw ?: "{}", JsonObject::class.java) ?: JsonObject() } catch (_: Exception) { JsonObject() }

    private fun toolMsg(callId: String, content: String): Map<String, Any> =
        mapOf("role" to "tool", "tool_call_id" to callId, "content" to content)
}

/** 把参数 JSON 压缩为便于展示的 key=value 串。 */
internal fun prettyArgs(args: JsonObject): String {
    if (args.size() == 0) return ""
    return args.entrySet().joinToString(", ") { (k, v) ->
        val s = when {
            v.isJsonNull -> "null"
            v.isJsonPrimitive -> v.asString
            else -> v.toString()
        }
        val short = if (s.length > 60) s.take(60) + "…" else s
        "$k=$short"
    }
}
