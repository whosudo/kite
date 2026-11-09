package com.example.myapp

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

// ═══════════════════════ 多协议支持 ═══════════════════════
//
// 本文件实现 Anthropic Messages(/v1/messages) 与 OpenAI Responses(/v1/responses) 两条线协议，
// 原先的 OpenAI Chat Completions 路径仍留在 ApiService.kt 且**未做任何改动**。
//
// 范围说明：这里只覆盖**普通对话**——流式、非流式、图片输入、推理内容提取。
// 工具调用（function calling）目前仅在 Chat Completions 下可用：
// Screens.kt 对 `useAgent` 做了协议门控，选了其它协议的供应商会自动以普通对话模式运行。
//
// 线格式依据（均对真实中转站实测过，非凭记忆）：
//   Anthropic 非流式：{type:"message", content:[{type:"text",text}|{type:"tool_use",...}], usage:{input_tokens,output_tokens}}
//   Anthropic 流式：event: message_start | content_block_start | content_block_delta | content_block_stop |
//                          message_delta | message_stop
//                   content_block_delta.delta.type ∈ {text_delta, thinking_delta, input_json_delta}
//                   message_start 带 input_tokens，message_delta 带 output_tokens 与 stop_reason
//   Responses 非流式：{object:"response", output:[{type:"message",content:[{type:"output_text",text}]}],
//                     usage:{input_tokens,output_tokens,total_tokens}}
//   Responses 流式：data: {"type":"response.output_text.delta","delta":"..."} … "response.completed"

internal const val ANTHROPIC_VERSION = "2023-06-01"

private val PROTO_JSON = "application/json; charset=utf-8".toMediaType()

/** 协议专用客户端：比通用客户端更长的读超时（非流式大模型可能很慢）。 */
private val protoClient = okhttp3.OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(180, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .build()

/** 单条待发送消息的协议无关形态。images 元素为 (mediaType, base64)。 */
private data class PlainMessage(
    val role: String,
    val text: String,
    val images: List<Pair<String, String>>
)

/**
 * 把 ChatMessage 列表压成协议无关形态。
 * 过滤规则与 Chat Completions 路径保持一致：只发 user / assistant，跳过 search / link / status / agent_step。
 */
private fun toPlainMessages(messages: List<ChatMessage>): List<PlainMessage> =
    messages.filter { it.role == "user" || it.role == "assistant" }
        .map { m ->
            val imgs = m.attachments
                .filter { it.isImage && it.base64Data.isNotEmpty() }
                .map { it.mimeType.ifEmpty { "image/jpeg" } to it.base64Data }
            PlainMessage(m.role, m.content, imgs)
        }

/** 按协议构造完整端点 URL（复用 ApiService 的 apiRoot 归一化）。 */
internal fun protocolRequestUrl(baseUrl: String, protocol: ApiProtocol): String =
    apiRoot(baseUrl) + protocol.endpointTail

/** 按协议附加鉴权头：Anthropic 用 x-api-key + anthropic-version，其余用 Bearer。 */
internal fun Request.Builder.withProtocolAuth(protocol: ApiProtocol, apiKey: String): Request.Builder = apply {
    when (protocol) {
        ApiProtocol.ANTHROPIC_MESSAGES -> {
            header("x-api-key", apiKey)
            header("anthropic-version", ANTHROPIC_VERSION)
        }
        else -> header("Authorization", "Bearer $apiKey")
    }
}

// ─── JSON 取值小工具（对 JsonNull / 缺失一律返回 null，避免解析抛异常）──

private fun JsonObject.str(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive }?.asString

private fun JsonObject.int(key: String): Int =
    get(key)?.takeIf { it.isJsonPrimitive }?.asInt ?: 0

private fun JsonObject.obj(key: String): JsonObject? =
    get(key)?.takeIf { it.isJsonObject }?.asJsonObject

private fun JsonObject.arr(key: String): JsonArray? =
    get(key)?.takeIf { it.isJsonArray }?.asJsonArray

// ─── 请求体（含思考参数落盘与 400 回退）─────────────
//
// 关闭思考必须**显式下发**：旧实现只在开启时加 enable_thinking，关闭时什么都不发，
// 服务端于是用它自己的默认值（DeepSeek V4 / Qwen3.5 / GLM-4.6+ 默认都是开启），
// 用户看到的就是「思考模式关了，模型其实还在想，只是不显示」。
// 字段形状统一由 ThinkingParams.kt 的 thinkingRequest() 给出，这里只负责落盘与回退。

/** 400 回退阶梯的第 2、3 级；第 1 级是 (minimal=false, tune=true)。 */
private val TUNING_FALLBACK_RUNGS = listOf(false to false, true to false)

/**
 * 去掉深度调节、只保留开关，用于 400 回退的第 2 级。
 *
 * - `thinking_budget`：纯预算调节项，直接丢；
 * - `reasoning_effort`：`low` / `medium` / `high` 是调节，但 **`none` 就是「关闭」开关本身**，
 *   必须保留（否则正好复发「关了还在想」这个 bug）；
 * - `thinking` 对象：`budget_tokens` 是调节项。剥掉后若仍是合法开关就留下；
 *   但 Anthropic 要求 `type:"enabled"` **必须**带 `budget_tokens`，剥掉反而变成非法请求，
 *   这种情况宁可整体不发（退回服务端默认）。`type:"disabled"` 则完整保留——关思考的信号不能丢；
 * - `reasoning`（Responses）：`effort` 本身就是开关（`none` 即关闭），没有可单独剥离的调节项。
 */
private fun ThinkingRequest.withoutTuning(): ThinkingRequest {
    val kept = LinkedHashMap<String, Any>()
    var droppedBudget = false
    for ((key, value) in fields) {
        when {
            key == "thinking_budget" -> Unit
            key == "reasoning_effort" && value != "none" -> Unit
            key == "thinking" && value is JsonObject -> {
                // 只需要去掉一个键，浅拷贝就够（deepCopy 的泛型返回值在 Kotlin 里要显式推断）
                val hadBudget = value.has("budget_tokens")
                val obj = JsonObject()
                for ((k, v) in value.entrySet()) if (k != "budget_tokens") obj.add(k, v)
                if (hadBudget && value.str("type") == "enabled") {
                    droppedBudget = true
                } else {
                    kept[key] = obj
                }
            }
            else -> kept[key] = value
        }
    }
    // 思考整体不发时，建议下限也一并作废（否则会把 max_tokens 无谓地撑大）
    return copy(fields = kept, minMaxTokens = if (droppedBudget) 0 else minMaxTokens)
}

/**
 * 本次请求实际要下发的思考字段。
 *
 * - `minimal=true`：一个字段都不发（严格服务端只认标准字段，对应回退阶梯第 3 级）；
 * - `tune=false`：保留开关、丢掉深度调节（第 2 级）。
 */
private fun resolveThinking(
    protocol: ApiProtocol,
    style: ThinkingStyle,
    baseUrl: String,
    model: String,
    mode: ThinkingMode,
    minimal: Boolean,
    tune: Boolean
): ThinkingRequest {
    if (minimal) return ThinkingRequest()
    val req = thinkingRequest(protocol, style, baseUrl, model, mode)
    return if (tune) req else req.withoutTuning()
}

/**
 * Anthropic 的 `max_tokens`：必填，且**必须大于** `thinking.budget_tokens`。
 * 预算吃满 max_tokens 会拿到空回复，所以开启思考时取两者较大值。
 */
private fun anthropicMaxTokens(maxTokens: Int, thinking: ThinkingRequest): Int = when {
    maxTokens > 0 -> maxOf(maxTokens, thinking.minMaxTokens)
    thinking.minMaxTokens > 0 -> thinking.minMaxTokens
    else -> 4096
}

/**
 * 400 回退阶梯（与 ApiService.kt 的 streamChat / agentStream 同构）：
 * `(minimal=false, tune=true)` → 400 → `(false, false)` → 400 → `(true, false)`。
 *
 * 逐级收敛而不是一次到底：先只丢「调节类」思考字段（保留开关，语义不变），
 * 再退到只发标准字段。非 400 的失败立即返回，由调用方带着状态码交给密钥轮换。
 *
 * 返回的响应由调用方负责关闭。
 */
private fun executeWithThinkingFallback(
    tag: String,
    url: String,
    model: String,
    prefs: android.content.SharedPreferences?,
    build: (minimal: Boolean, tune: Boolean) -> JsonObject,
    execute: (JsonObject) -> okhttp3.Response
): okhttp3.Response {
    var resp = execute(build(false, true))
    for (rung in TUNING_FALLBACK_RUNGS) {
        if (resp.isSuccessful || resp.code != 400) return resp
        val err = runCatching { resp.body?.string() }.getOrNull() ?: ""
        runCatching { resp.close() }
        prefs?.let {
            LogStore.add(
                LogEntry(
                    level = "WARN",
                    tag = tag,
                    request = "POST $url ($model)",
                    response = "HTTP 400: ${err.take(200)}",
                    error = "回退重试：minimal=${rung.first}, tune=${rung.second}"
                ),
                it
            )
        }
        resp = execute(build(rung.first, rung.second))
    }
    return resp
}

private fun buildAnthropicBody(
    model: String,
    msgs: List<PlainMessage>,
    systemPrompt: String,
    stream: Boolean,
    temperature: Float,
    topP: Float,
    maxTokens: Int
): JsonObject = JsonObject().apply {
    addProperty("model", model)
    // Anthropic 的 max_tokens 是必填项，缺省给一个保守值
    addProperty("max_tokens", if (maxTokens > 0) maxTokens else 4096)
    if (systemPrompt.isNotBlank()) addProperty("system", systemPrompt)
    add("messages", JsonArray().apply {
        for (m in msgs) add(JsonObject().apply {
            addProperty("role", m.role)
            if (m.images.isEmpty()) {
                addProperty("content", m.text)
            } else {
                add("content", JsonArray().apply {
                    // 图片在前、文本在后（Anthropic 的推荐顺序）
                    for ((media, data) in m.images) add(JsonObject().apply {
                        addProperty("type", "image")
                        add("source", JsonObject().apply {
                            addProperty("type", "base64")
                            addProperty("media_type", media)
                            addProperty("data", data)
                        })
                    })
                    if (m.text.isNotEmpty()) add(JsonObject().apply {
                        addProperty("type", "text")
                        addProperty("text", m.text)
                    })
                })
            }
        })
    })
    addProperty("stream", stream)
    // Anthropic 的 temperature 取值 0~1，超出会被拒；负值表示调用方不想带该参数
    if (temperature >= 0f) addProperty("temperature", temperature.coerceAtMost(1f))
    if (topP < 1.0f) addProperty("top_p", topP)
}

private fun buildResponsesBody(
    model: String,
    msgs: List<PlainMessage>,
    systemPrompt: String,
    stream: Boolean,
    temperature: Float,
    topP: Float,
    maxTokens: Int
): JsonObject = JsonObject().apply {
    addProperty("model", model)
    add("input", JsonArray().apply {
        for (m in msgs) add(JsonObject().apply {
            addProperty("role", m.role)
            add("content", JsonArray().apply {
                if (m.text.isNotEmpty()) add(JsonObject().apply {
                    // 助手历史内容用 output_text，用户输入用 input_text
                    addProperty("type", if (m.role == "assistant") "output_text" else "input_text")
                    addProperty("text", m.text)
                })
                for ((media, data) in m.images) add(JsonObject().apply {
                    addProperty("type", "input_image")
                    addProperty("image_url", "data:$media;base64,$data")
                })
            })
        })
    })
    // Responses 用 instructions 承载系统提示，而不是 messages 里的一条
    if (systemPrompt.isNotBlank()) addProperty("instructions", systemPrompt)
    addProperty("stream", stream)
    if (maxTokens > 0) addProperty("max_output_tokens", maxTokens)
    if (temperature >= 0f) addProperty("temperature", temperature.coerceAtMost(2f))
    if (topP < 1.0f) addProperty("top_p", topP)
}

/**
 * 协议无关的请求体构造（纯消息形态）。
 *
 * [minimal] / [tune] 只服务于 400 回退阶梯，见 [executeWithThinkingFallback]：
 * minimal 时不发任何思考字段，tune=false 时只保留开关、不发深度调节。
 */
private fun buildBody(
    protocol: ApiProtocol,
    model: String,
    msgs: List<PlainMessage>,
    systemPrompt: String,
    stream: Boolean,
    temperature: Float,
    topP: Float,
    maxTokens: Int,
    thinkingMode: ThinkingMode = ThinkingMode.OFF,
    thinkingStyle: ThinkingStyle = ThinkingStyle.AUTO,
    baseUrl: String = "",
    minimal: Boolean = false,
    tune: Boolean = true
): JsonObject {
    val thinking = resolveThinking(protocol, thinkingStyle, baseUrl, model, thinkingMode, minimal, tune)
    val body = when (protocol) {
        ApiProtocol.ANTHROPIC_MESSAGES -> buildAnthropicBody(
            model, msgs, systemPrompt, stream, temperature, topP,
            // Anthropic 要求 max_tokens > budget_tokens
            anthropicMaxTokens(maxTokens, thinking)
        )
        else -> buildResponsesBody(model, msgs, systemPrompt, stream, temperature, topP, maxTokens)
    }
    // 思考字段最后落盘：Anthropic 写 thinking / Responses 写 reasoning，形状由 thinkingRequest 决定
    body.applyThinking(thinking)
    return body
}

// ─── 非流式整体解析 ────────────────────────────────

internal fun parseAnthropicFull(json: String): RawStreamResult {
    val root = JsonParser.parseString(json).asJsonObject
    val text = StringBuilder()
    val reasoning = StringBuilder()
    val calls = mutableListOf<ToolCall>()
    root.arr("content")?.forEach { el ->
        val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
        when (o.str("type")) {
            "text" -> text.append(o.str("text") ?: "")
            "thinking" -> reasoning.append(o.str("thinking") ?: "")
            "tool_use" -> calls.add(
                ToolCall(
                    id = o.str("id") ?: "",
                    function = ToolCallFunction(
                        name = o.str("name") ?: "",
                        arguments = o.get("input")?.toString() ?: "{}"
                    )
                )
            )
        }
    }
    val usage = root.obj("usage")
    val inTok = usage?.int("input_tokens") ?: 0
    val outTok = usage?.int("output_tokens") ?: 0
    return RawStreamResult(
        content = text.toString(),
        reasoning = reasoning.toString(),
        toolCalls = calls,
        finishReason = root.str("stop_reason") ?: "",
        promptTokens = inTok,
        completionTokens = outTok,
        totalTokens = inTok + outTok
    )
}

internal fun parseResponsesFull(json: String): RawStreamResult {
    val root = JsonParser.parseString(json).asJsonObject
    val text = StringBuilder()
    val reasoning = StringBuilder()
    val calls = mutableListOf<ToolCall>()
    root.arr("output")?.forEach { el ->
        val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
        when (o.str("type")) {
            "message" -> o.arr("content")?.forEach { c ->
                val co = c.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                if (co.str("type") == "output_text") text.append(co.str("text") ?: "")
            }
            "function_call" -> calls.add(
                ToolCall(
                    id = o.str("call_id") ?: o.str("id") ?: "",
                    function = ToolCallFunction(
                        name = o.str("name") ?: "",
                        arguments = o.str("arguments") ?: "{}"
                    )
                )
            )
            "reasoning" -> o.arr("summary")?.forEach { s ->
                val so = s.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                reasoning.append(so.str("text") ?: "")
            }
        }
    }
    val usage = root.obj("usage")
    val inTok = usage?.int("input_tokens") ?: 0
    val outTok = usage?.int("output_tokens") ?: 0
    val total = usage?.int("total_tokens") ?: 0
    return RawStreamResult(
        content = text.toString(),
        reasoning = reasoning.toString(),
        toolCalls = calls,
        finishReason = root.str("status") ?: "",
        promptTokens = inTok,
        completionTokens = outTok,
        totalTokens = if (total > 0) total else inTok + outTok
    )
}

internal fun parseFull(protocol: ApiProtocol, json: String): RawStreamResult =
    when (protocol) {
        ApiProtocol.ANTHROPIC_MESSAGES -> parseAnthropicFull(json)
        else -> parseResponsesFull(json)
    }

// ─── 流式增量解析状态 ──────────────────────────────
//
// 下面这些解析函数刻意是 internal 而不是 private：协议层的字段路径（事件名、JSON 路径、
// 用量累积口径）一旦理解错，症状是"token 统计永远走估算"或"工具调用参数拼不全"这类
// 极难在真机上定位的问题。做成 internal 后就能被 app/src/test/ 的 JVM 单测直接覆盖，
// 不需要设备、不需要真实密钥、也不需要 Python 复刻脚本。

/** 流式过程中累积的工具调用槽（Anthropic 与 Responses 的参数都是分片下发的）。 */
internal class ToolSlot(val id: String, val name: String) {
    val args = StringBuilder()
    fun toToolCall() = ToolCall(id = id, function = ToolCallFunction(name = name, arguments = args.toString().ifBlank { "{}" }))
}

internal class StreamState {
    val text = StringBuilder()
    val reasoning = StringBuilder()
    val slots = mutableListOf<ToolSlot>()
    var finishReason = ""
    var promptTokens = 0
    var completionTokens = 0
    var totalTokens = 0

    fun toResult() = RawStreamResult(
        content = text.toString(),
        reasoning = reasoning.toString(),
        toolCalls = slots.map { it.toToolCall() },
        finishReason = finishReason,
        promptTokens = promptTokens,
        completionTokens = completionTokens,
        totalTokens = if (totalTokens > 0) totalTokens else promptTokens + completionTokens
    )
}

/** 一条 SSE data 载荷的解析结果：要发给 UI 的增量。 */
internal class Delta(val content: String = "", val reasoning: String = "")

internal fun handleAnthropicData(data: String, st: StreamState): Delta {
    val root = runCatching { JsonParser.parseString(data).asJsonObject }.getOrNull() ?: return Delta()
    when (root.str("type")) {
        "message_start" -> root.obj("message")?.obj("usage")?.let {
            // 只取非零值：部分网关（实测的中转站就是）把 message_start 里的 input_tokens 填 0
            val ci = it.int("input_tokens"); if (ci > 0) st.promptTokens = ci
            val co = it.int("output_tokens"); if (co > 0) st.completionTokens = co
        }
        "content_block_start" -> {
            val cb = root.obj("content_block")
            val cbType = cb?.str("type")
            if (cbType == "tool_use") {
                st.slots.add(ToolSlot(cb?.str("id") ?: "", cb?.str("name") ?: ""))
            } else if (cbType == "text") {
                val t = cb?.str("text") ?: ""
                if (t.isNotEmpty()) {
                    st.text.append(t)
                    return Delta(content = t)
                }
            } else if (cbType == "thinking") {
                val t = cb?.str("thinking") ?: ""
                if (t.isNotEmpty()) {
                    st.reasoning.append(t)
                    return Delta(reasoning = t)
                }
            }
        }
        "content_block_delta" -> {
            val d = root.obj("delta")
            when (d?.str("type")) {
                "text_delta" -> {
                    val t = d.str("text") ?: ""
                    if (t.isNotEmpty()) {
                        st.text.append(t)
                        return Delta(content = t)
                    }
                }
                "thinking_delta" -> {
                    val t = d.str("thinking") ?: ""
                    if (t.isNotEmpty()) {
                        st.reasoning.append(t)
                        return Delta(reasoning = t)
                    }
                }
                // 工具参数分片：累积到当前槽位，不发给 UI
                "input_json_delta" -> st.slots.lastOrNull()?.args?.append(d.str("partial_json") ?: "")
                else -> Unit
            }
        }
        "message_delta" -> {
            val d = root.obj("delta")
            if (d != null) st.finishReason = d.str("stop_reason") ?: st.finishReason
            // Anthropic 的 message_delta.usage 带累计用量，且是 input_tokens 唯一可靠的来源
            // （实测：message_start 里是 0，这里才是真实值）
            val usage = root.obj("usage")
            if (usage != null) {
                val ci = usage.int("input_tokens")
                if (ci > 0) st.promptTokens = ci
                val co = usage.int("output_tokens")
                if (co > 0) st.completionTokens = co
            }
        }
        else -> Unit
    }
    return Delta()
}

internal fun handleResponsesData(data: String, st: StreamState): Delta {
    if (data == "[DONE]") return Delta()
    val root = runCatching { JsonParser.parseString(data).asJsonObject }.getOrNull() ?: return Delta()
    when (root.str("type")) {
        "response.output_text.delta" -> {
            val t = root.str("delta") ?: ""
            if (t.isNotEmpty()) { st.text.append(t); return Delta(content = t) }
        }
        "response.reasoning_summary_text.delta", "response.reasoning_text.delta" -> {
            val t = root.str("delta") ?: ""
            if (t.isNotEmpty()) { st.reasoning.append(t); return Delta(reasoning = t) }
        }
        "response.output_item.added" -> {
            val item = root.obj("item")
            if (item != null && item.str("type") == "function_call") {
                st.slots.add(ToolSlot(item.str("call_id") ?: item.str("id") ?: "", item.str("name") ?: ""))
                val args = item.str("arguments")
                if (!args.isNullOrBlank()) st.slots.last().args.append(args)
            }
        }
        "response.function_call_arguments.delta" -> {
            st.slots.lastOrNull()?.args?.append(root.str("delta") ?: "")
        }
        "response.completed" -> {
            val r = root.obj("response")
            if (r != null) {
                val status = r.str("status")
                if (status != null) st.finishReason = status
                val u = r.obj("usage")
                if (u != null) {
                    st.promptTokens = u.int("input_tokens")
                    st.completionTokens = u.int("output_tokens")
                    st.totalTokens = u.int("total_tokens")
                }
            }
        }
        else -> Unit
    }
    return Delta()
}

internal fun handleData(protocol: ApiProtocol, data: String, st: StreamState): Delta =
    when (protocol) {
        ApiProtocol.ANTHROPIC_MESSAGES -> handleAnthropicData(data, st)
        else -> handleResponsesData(data, st)
    }

// ─── 对外入口 ──────────────────────────────────────

/**
 * 非流式一次性补全（Anthropic / Responses）。
 * 仅用于连通性测试与非流式回退，失败时把原因放进 [RawStreamResult.error]。
 */
internal suspend fun protocolChatOnce(
    protocol: ApiProtocol,
    baseUrl: String,
    apiKey: String,
    model: String,
    messages: List<ChatMessage>,
    systemPrompt: String,
    temperature: Float,
    topP: Float,
    maxTokens: Int,
    thinkingMode: ThinkingMode = ThinkingMode.OFF,
    thinkingStyle: ThinkingStyle = ThinkingStyle.AUTO,
    prefs: android.content.SharedPreferences? = null
): RawStreamResult = withContext(Dispatchers.IO) {
    val url = protocolRequestUrl(baseUrl, protocol)
    val plain = toPlainMessages(messages)
    fun build(minimal: Boolean, tune: Boolean): JsonObject = buildBody(
        protocol, model, plain, systemPrompt, false, temperature, topP, maxTokens,
        thinkingMode, thinkingStyle, baseUrl, minimal, tune
    )
    fun execute(body: JsonObject): okhttp3.Response = Request.Builder()
        .url(url)
        .withProtocolAuth(protocol, apiKey)
        .header("Content-Type", "application/json")
        .post(body.toString().toRequestBody(PROTO_JSON))
        .build()
        .let { protoClient.newCall(it).execute() }
    try {
        executeWithThinkingFallback("protocolOnce", url, model, prefs, { m, t -> build(m, t) }, { execute(it) }).use { resp ->
            val text = resp.body?.string() ?: ""
            if (!resp.isSuccessful) {
                prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "protocolOnce", request = "POST $url", response = "HTTP ${resp.code}", error = text.take(300)), it) }
                return@withContext RawStreamResult(
                    error = "HTTP ${resp.code}: ${text.take(200)}",
                    httpCode = resp.code,
                    retryAfterSec = resp.header("Retry-After")?.trim()?.toIntOrNull()
                )
            }
            prefs?.let { LogStore.add(LogEntry(level = "INFO", tag = "protocolOnce", request = "POST $url ($model)", response = text.take(300)), it) }
            parseFull(protocol, text)
        }
    } catch (e: Exception) {
        prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "protocolOnce", request = "POST $url", error = e.message ?: "unknown"), it) }
        RawStreamResult(error = e.message ?: "请求失败")
    }
}

/**
 * 流式补全（Anthropic / Responses）。逐段回调 [onDelta]，结束后返回汇总结果。
 * Anthropic 用消息事件而非 [DONE] 结束，因此以读到 EOF / message_stop 为准。
 */
internal suspend fun protocolChatStream(
    protocol: ApiProtocol,
    baseUrl: String,
    apiKey: String,
    model: String,
    messages: List<ChatMessage>,
    systemPrompt: String,
    temperature: Float,
    topP: Float,
    maxTokens: Int,
    thinkingMode: ThinkingMode = ThinkingMode.OFF,
    thinkingStyle: ThinkingStyle = ThinkingStyle.AUTO,
    onDelta: suspend (content: String, reasoning: String) -> Unit,
    prefs: android.content.SharedPreferences? = null
): RawStreamResult = withContext(Dispatchers.IO) {
    val url = protocolRequestUrl(baseUrl, protocol)
    val plain = toPlainMessages(messages)
    fun build(minimal: Boolean, tune: Boolean): JsonObject = buildBody(
        protocol, model, plain, systemPrompt, true, temperature, topP, maxTokens,
        thinkingMode, thinkingStyle, baseUrl, minimal, tune
    )
    fun execute(body: JsonObject): okhttp3.Response = Request.Builder()
        .url(url)
        .withProtocolAuth(protocol, apiKey)
        .header("Content-Type", "application/json")
        .header("Accept", "text/event-stream")
        .post(body.toString().toRequestBody(PROTO_JSON))
        .build()
        .let { protoClient.newCall(it).execute() }
    val st = StreamState()
    var response: okhttp3.Response? = null
    try {
        response = executeWithThinkingFallback("protocolStream", url, model, prefs, { m, t -> build(m, t) }, { execute(it) })
        if (!response.isSuccessful) {
            val err = response.body?.string() ?: ""
            prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "protocolStream", request = "POST $url ($model)", response = "HTTP ${response.code}", error = err.take(300)), it) }
            return@withContext RawStreamResult(
                error = "HTTP ${response.code}: ${err.take(200)}",
                httpCode = response.code,
                retryAfterSec = response.header("Retry-After")?.trim()?.toIntOrNull()
            )
        }
        val reader = response.body?.byteStream()?.bufferedReader() ?: return@withContext RawStreamResult(error = "响应体为空")
        reader.use { r ->
            var line: String?
            while (r.readLine().also { line = it } != null) {
                val cur = line ?: continue
                // SSE：只关心 data: 行（Anthropic 的 event: 行本身不含数据，类型在 data 的 type 字段里）
                if (!cur.startsWith("data:")) continue
                val data = cur.removePrefix("data:").trim()
                if (data.isEmpty()) continue
                val d = handleData(protocol, data, st)
                if (d.content.isNotEmpty() || d.reasoning.isNotEmpty()) {
                    onDelta(d.content, d.reasoning)
                }
                if (protocol == ApiProtocol.ANTHROPIC_MESSAGES && data.contains("\"message_stop\"")) break
            }
        }
        prefs?.let { LogStore.add(LogEntry(level = "INFO", tag = "protocolStream", request = "POST $url ($model)", response = "content=${st.text.length} chars, finish=${st.finishReason}"), it) }
        st.toResult()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "protocolStream", request = "POST $url", error = e.message ?: "unknown"), it) }
        // 已经有内容就当作部分成功，避免丢字
        if (st.text.isNotEmpty()) st.toResult() else RawStreamResult(error = e.message ?: "请求失败")
    } finally {
        runCatching { response?.close() }
    }
}

// ─── 工具调用支持（Anthropic / Responses）────────────────────────────
//
// AgentEngine 交给网络层的是 **OpenAI 形状**的 apiMessages：
//   {role:"system", content:String}
//   {role:"user"|"assistant", content:String 或 [{type:"text",text} | {type:"image_url",image_url:{url}}]}
//   {role:"assistant", content?:String, tool_calls:[{id, type:"function", function:{name, arguments}}]}
//   {role:"tool", tool_call_id:String, content:String}
// 这里把它翻译成各协议自己的形状；流式累积出的工具调用复用上面已经验证过的解析逻辑。

/** 把 OpenAI 形状的 content 拆成纯文本与 (mediaType, base64) 图片列表。 */
private fun splitOpenAiContent(content: Any?): Pair<String, MutableList<Pair<String, String>>> {
    val text = StringBuilder()
    val images = mutableListOf<Pair<String, String>>()
    if (content is String) {
        text.append(content)
    } else if (content is List<*>) {
        for (part in content) {
            val p = part as? Map<*, *> ?: continue
            when (p["type"]) {
                "text" -> text.append(p["text"] as? String ?: "")
                "image_url" -> {
                    val url = ((p["image_url"] as? Map<*, *>)?.get("url") as? String) ?: ""
                    val marker = "base64,"
                    val i = url.indexOf(marker)
                    if (i >= 0) {
                        val media = url.substringAfter("data:", "").substringBefore(";").ifBlank { "image/jpeg" }
                        images.add(media to url.substring(i + marker.length))
                    }
                }
            }
        }
    }
    return text.toString() to images
}

/** Anthropic 的工具定义：{name, description, input_schema}。 */
private fun anthropicToolsJson(tools: List<ToolDefinition>?): JsonArray? {
    if (tools.isNullOrEmpty()) return null
    val arr = JsonArray()
    for (t in tools) {
        arr.add(JsonObject().apply {
            addProperty("name", t.function.name)
            addProperty("description", t.function.description)
            add("input_schema", gson.toJsonTree(t.function.parameters))
        })
    }
    return arr
}

/** Responses 的工具定义：{type:"function", name, description, parameters}。 */
private fun responsesToolsJson(tools: List<ToolDefinition>?): JsonArray? {
    if (tools.isNullOrEmpty()) return null
    val arr = JsonArray()
    for (t in tools) {
        arr.add(JsonObject().apply {
            addProperty("type", "function")
            addProperty("name", t.function.name)
            addProperty("description", t.function.description)
            add("parameters", gson.toJsonTree(t.function.parameters))
        })
    }
    return arr
}

/**
 * Anthropic：system 抽出来单独传；assistant 的 tool_calls 变成 `tool_use` 内容块；
 * role:"tool" 变 `tool_result` 且**连续多条合并进同一条 user 消息**（Anthropic 要求 tool_result 出现在 user 消息里）。
 */
private fun toAnthropicMessages(apiMessages: List<Map<String, Any>>): Pair<String, JsonArray> {
    val system = StringBuilder()
    val out = JsonArray()
    var pendingToolResults: MutableList<JsonObject>? = null

    fun flushToolResults() {
        val pend = pendingToolResults ?: return
        if (pend.isNotEmpty()) {
            out.add(JsonObject().apply {
                addProperty("role", "user")
                add("content", JsonArray().apply { pend.forEach { add(it) } })
            })
        }
        pendingToolResults = null
    }

    for (m in apiMessages) {
        val role = m["role"] as? String ?: continue
        if (role == "system") {
            val t = splitOpenAiContent(m["content"]).first
            if (t.isNotBlank()) {
                if (system.isNotEmpty()) system.append("\n\n")
                system.append(t)
            }
            continue
        }
        if (role == "tool") {
            val bucket = pendingToolResults ?: mutableListOf<JsonObject>().also { pendingToolResults = it }
            bucket.add(JsonObject().apply {
                addProperty("type", "tool_result")
                addProperty("tool_use_id", m["tool_call_id"] as? String ?: "")
                addProperty("content", splitOpenAiContent(m["content"]).first)
            })
            continue
        }
        flushToolResults()
        val (text, images) = splitOpenAiContent(m["content"])
        val toolCalls = m["tool_calls"] as? List<*>
        if (role == "assistant" && !toolCalls.isNullOrEmpty()) {
            val blocks = JsonArray()
            if (text.isNotEmpty()) {
                blocks.add(JsonObject().apply {
                    addProperty("type", "text")
                    addProperty("text", text)
                })
            }
            for (tc in toolCalls) {
                val tco = tc as? Map<*, *> ?: continue
                val fn = tco["function"] as? Map<*, *> ?: continue
                blocks.add(JsonObject().apply {
                    addProperty("type", "tool_use")
                    addProperty("id", tco["id"] as? String ?: "")
                    addProperty("name", fn["name"] as? String ?: "")
                    // Anthropic 的 input 必须是对象，而 OpenAI 形状里 arguments 是 JSON 字符串
                    val parsed = runCatching { JsonParser.parseString(fn["arguments"] as? String ?: "{}") }.getOrNull()
                    add("input", if (parsed != null && parsed.isJsonObject) parsed else JsonObject())
                })
            }
            out.add(JsonObject().apply {
                addProperty("role", "assistant")
                add("content", blocks)
            })
            continue
        }
        out.add(JsonObject().apply {
            addProperty("role", role)
            if (images.isEmpty()) {
                addProperty("content", text)
            } else {
                val blocks = JsonArray()
                for ((media, data) in images) {
                    blocks.add(JsonObject().apply {
                        addProperty("type", "image")
                        add("source", JsonObject().apply {
                            addProperty("type", "base64")
                            addProperty("media_type", media)
                            addProperty("data", data)
                        })
                    })
                }
                if (text.isNotEmpty()) {
                    blocks.add(JsonObject().apply {
                        addProperty("type", "text")
                        addProperty("text", text)
                    })
                }
                add("content", blocks)
            }
        })
    }
    flushToolResults()
    return system.toString() to out
}

/**
 * Responses：system 变 `instructions`；工具调用与结果是与 message **并列的 item**
 * （`function_call` / `function_call_output`），不像 Chat Completions 那样挂在消息上。
 */
private fun toResponsesInput(apiMessages: List<Map<String, Any>>): Pair<String, JsonArray> {
    val instructions = StringBuilder()
    val out = JsonArray()
    for (m in apiMessages) {
        val role = m["role"] as? String ?: continue
        if (role == "system") {
            val t = splitOpenAiContent(m["content"]).first
            if (t.isNotBlank()) {
                if (instructions.isNotEmpty()) instructions.append("\n\n")
                instructions.append(t)
            }
            continue
        }
        if (role == "tool") {
            out.add(JsonObject().apply {
                addProperty("type", "function_call_output")
                addProperty("call_id", m["tool_call_id"] as? String ?: "")
                addProperty("output", splitOpenAiContent(m["content"]).first)
            })
            continue
        }
        val (text, images) = splitOpenAiContent(m["content"])
        if (text.isNotEmpty() || images.isNotEmpty()) {
            val parts = JsonArray()
            if (text.isNotEmpty()) {
                parts.add(JsonObject().apply {
                    addProperty("type", if (role == "assistant") "output_text" else "input_text")
                    addProperty("text", text)
                })
            }
            for ((media, data) in images) {
                parts.add(JsonObject().apply {
                    addProperty("type", "input_image")
                    addProperty("image_url", "data:$media;base64,$data")
                })
            }
            out.add(JsonObject().apply {
                addProperty("role", role)
                add("content", parts)
            })
        }
        val toolCalls = m["tool_calls"] as? List<*>
        if (!toolCalls.isNullOrEmpty()) {
            for (tc in toolCalls) {
                val tco = tc as? Map<*, *> ?: continue
                val fn = tco["function"] as? Map<*, *> ?: continue
                out.add(JsonObject().apply {
                    addProperty("type", "function_call")
                    addProperty("call_id", tco["id"] as? String ?: "")
                    addProperty("name", fn["name"] as? String ?: "")
                    addProperty("arguments", fn["arguments"] as? String ?: "{}")
                })
            }
        }
    }
    return instructions.toString() to out
}

/** 由 OpenAI 形状的 apiMessages（可含工具）构造请求体。 */
private fun buildBodyFromApi(
    protocol: ApiProtocol,
    model: String,
    apiMessages: List<Map<String, Any>>,
    tools: List<ToolDefinition>?,
    stream: Boolean,
    temperature: Float,
    topP: Float,
    maxTokens: Int,
    thinkingMode: ThinkingMode = ThinkingMode.OFF,
    thinkingStyle: ThinkingStyle = ThinkingStyle.AUTO,
    baseUrl: String = "",
    minimal: Boolean = false,
    tune: Boolean = true
): JsonObject {
    val body = JsonObject()
    val thinking = resolveThinking(protocol, thinkingStyle, baseUrl, model, thinkingMode, minimal, tune)
    body.addProperty("model", model)
    body.addProperty("stream", stream)
    if (temperature >= 0f) {
        val t = if (protocol == ApiProtocol.ANTHROPIC_MESSAGES) temperature.coerceAtMost(1f) else temperature.coerceAtMost(2f)
        body.addProperty("temperature", t)
    }
    if (topP < 1.0f) body.addProperty("top_p", topP)
    if (protocol == ApiProtocol.ANTHROPIC_MESSAGES) {
        val pair = toAnthropicMessages(apiMessages)
        // Anthropic 的 max_tokens 必填，且必须大于 thinking.budget_tokens
        body.addProperty("max_tokens", anthropicMaxTokens(maxTokens, thinking))
        if (pair.first.isNotBlank()) body.addProperty("system", pair.first)
        body.add("messages", pair.second)
        val toolsJson = anthropicToolsJson(tools)
        if (toolsJson != null) body.add("tools", toolsJson)
    } else {
        val pair = toResponsesInput(apiMessages)
        if (maxTokens > 0) body.addProperty("max_output_tokens", maxTokens)
        if (pair.first.isNotBlank()) body.addProperty("instructions", pair.first)
        body.add("input", pair.second)
        val toolsJson = responsesToolsJson(tools)
        if (toolsJson != null) body.add("tools", toolsJson)
    }
    // 思考字段最后落盘：Anthropic 写 thinking / Responses 写 reasoning，形状由 thinkingRequest 决定
    body.applyThinking(thinking)
    return body
}

private fun protocolRequest(
    protocol: ApiProtocol,
    url: String,
    apiKey: String,
    body: JsonObject,
    acceptSse: Boolean
): Request {
    val builder = Request.Builder()
        .url(url)
        .withProtocolAuth(protocol, apiKey)
        .header("Content-Type", "application/json")
    if (acceptSse) builder.header("Accept", "text/event-stream")
    return builder.post(body.toString().toRequestBody(PROTO_JSON)).build()
}

/** 非流式 + 工具（用于连通性回退）。 */
internal suspend fun protocolChatOnceWithTools(
    protocol: ApiProtocol,
    baseUrl: String,
    apiKey: String,
    model: String,
    apiMessages: List<Map<String, Any>>,
    tools: List<ToolDefinition>?,
    temperature: Float,
    topP: Float,
    maxTokens: Int,
    thinkingMode: ThinkingMode = ThinkingMode.OFF,
    thinkingStyle: ThinkingStyle = ThinkingStyle.AUTO,
    prefs: android.content.SharedPreferences? = null
): RawStreamResult = withContext(Dispatchers.IO) {
    val url = protocolRequestUrl(baseUrl, protocol)
    fun build(minimal: Boolean, tune: Boolean): JsonObject = buildBodyFromApi(
        protocol, model, apiMessages, tools, false, temperature, topP, maxTokens,
        thinkingMode, thinkingStyle, baseUrl, minimal, tune
    )
    fun execute(body: JsonObject): okhttp3.Response =
        protoClient.newCall(protocolRequest(protocol, url, apiKey, body, false)).execute()
    try {
        executeWithThinkingFallback("protocolTools", url, model, prefs, { m, t -> build(m, t) }, { execute(it) }).use { resp ->
            val text = resp.body?.string() ?: ""
            if (!resp.isSuccessful) {
                prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "protocolTools", request = "POST $url ($model)", response = "HTTP ${resp.code}", error = text.take(300)), it) }
                return@withContext RawStreamResult(
                    error = "HTTP ${resp.code}: ${text.take(200)}",
                    httpCode = resp.code,
                    retryAfterSec = resp.header("Retry-After")?.trim()?.toIntOrNull()
                )
            }
            parseFull(protocol, text)
        }
    } catch (e: Exception) {
        prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "protocolTools", request = "POST $url ($model)", error = e.message ?: "unknown"), it) }
        RawStreamResult(error = e.message ?: "请求失败")
    }
}

/**
 * 流式 + 工具（Anthropic / Responses 的 Agent 路径）。
 *
 * 与普通对话版一样带**空流回退**：某些网关在 `stream + tools` 组合下既不返回内容也不返回工具调用
 * （Qwen/DashScope 就是这个毛病），此时自动改为非流式重试一次，避免出现空白气泡。
 */
internal suspend fun protocolChatStreamWithTools(
    protocol: ApiProtocol,
    baseUrl: String,
    apiKey: String,
    model: String,
    apiMessages: List<Map<String, Any>>,
    tools: List<ToolDefinition>?,
    temperature: Float,
    topP: Float,
    maxTokens: Int,
    thinkingMode: ThinkingMode = ThinkingMode.OFF,
    thinkingStyle: ThinkingStyle = ThinkingStyle.AUTO,
    onDelta: suspend (content: String, reasoning: String) -> Unit,
    prefs: android.content.SharedPreferences? = null
): RawStreamResult = withContext(Dispatchers.IO) {
    val url = protocolRequestUrl(baseUrl, protocol)
    fun build(minimal: Boolean, tune: Boolean): JsonObject = buildBodyFromApi(
        protocol, model, apiMessages, tools, true, temperature, topP, maxTokens,
        thinkingMode, thinkingStyle, baseUrl, minimal, tune
    )
    fun execute(body: JsonObject): okhttp3.Response =
        protoClient.newCall(protocolRequest(protocol, url, apiKey, body, true)).execute()
    val st = StreamState()
    var response: okhttp3.Response? = null
    var failure = ""
    // 失败时必须把状态码带给上层：KeyRotationPolicy.classify(0) 会判成 TRANSIENT，
    // 于是 401/403 不会标 INVALID、429 也不吃 Retry-After，密钥轮换实际失效。
    var failCode = 0
    var failRetryAfter: Int? = null
    try {
        response = executeWithThinkingFallback("protocolTools", url, model, prefs, { m, t -> build(m, t) }, { execute(it) })
        if (!response.isSuccessful) {
            val err = response.body?.string() ?: ""
            failure = "HTTP ${response.code}: ${err.take(200)}"
            failCode = response.code
            failRetryAfter = response.header("Retry-After")?.trim()?.toIntOrNull()
        } else {
            val reader = response.body?.byteStream()?.bufferedReader()
            if (reader == null) {
                failure = "响应体为空"
            } else {
                reader.use { r ->
                    while (true) {
                        val cur = r.readLine() ?: break
                        if (!cur.startsWith("data:")) continue
                        val data = cur.removePrefix("data:").trim()
                        if (data.isEmpty()) continue
                        val d = handleData(protocol, data, st)
                        if (d.content.isNotEmpty() || d.reasoning.isNotEmpty()) {
                            onDelta(d.content, d.reasoning)
                        }
                        if (protocol == ApiProtocol.ANTHROPIC_MESSAGES && data.contains("\"message_stop\"")) break
                    }
                }
            }
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        failure = e.message ?: "请求失败"
    } finally {
        runCatching { response?.close() }
    }

    val streamed = st.toResult()
    val empty = streamed.content.isBlank() && streamed.toolCalls.isEmpty()
    if (failure.isBlank() && empty) {
        prefs?.let { LogStore.add(LogEntry(level = "WARN", tag = "protocolTools", request = "流式无内容，回退非流式 ($model)"), it) }
        val full = protocolChatOnceWithTools(
            protocol, baseUrl, apiKey, model, apiMessages, tools, temperature, topP, maxTokens,
            thinkingMode, thinkingStyle, prefs
        )
        // 回退结果优先：它带着 HTTP 状态码与 Retry-After，而 streamed 的 httpCode 恒为 0，
        // 会让上层把 401/429 误判成"没拿到响应"（TRANSIENT），密钥轮换就此失效。
        return@withContext full
    }
    if (failure.isNotBlank() && empty) {
        prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "protocolTools", request = "POST $url ($model)", error = failure), it) }
        return@withContext RawStreamResult(
            error = failure,
            httpCode = failCode,
            retryAfterSec = failRetryAfter
        )
    }
    prefs?.let { LogStore.add(LogEntry(level = "INFO", tag = "protocolTools", request = "POST $url ($model)", response = "content=${streamed.content.length}, tools=${streamed.toolCalls.size}, finish=${streamed.finishReason}"), it) }
    streamed
}
