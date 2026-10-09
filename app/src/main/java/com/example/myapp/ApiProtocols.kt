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

// ─── 请求体 ────────────────────────────────────────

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

private fun buildBody(
    protocol: ApiProtocol,
    model: String,
    msgs: List<PlainMessage>,
    systemPrompt: String,
    stream: Boolean,
    temperature: Float,
    topP: Float,
    maxTokens: Int
): JsonObject = when (protocol) {
    ApiProtocol.ANTHROPIC_MESSAGES -> buildAnthropicBody(model, msgs, systemPrompt, stream, temperature, topP, maxTokens)
    else -> buildResponsesBody(model, msgs, systemPrompt, stream, temperature, topP, maxTokens)
}

// ─── 非流式整体解析 ────────────────────────────────

private fun parseAnthropicFull(json: String): RawStreamResult {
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

private fun parseResponsesFull(json: String): RawStreamResult {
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

private fun parseFull(protocol: ApiProtocol, json: String): RawStreamResult =
    when (protocol) {
        ApiProtocol.ANTHROPIC_MESSAGES -> parseAnthropicFull(json)
        else -> parseResponsesFull(json)
    }

// ─── 流式增量解析状态 ──────────────────────────────

/** 流式过程中累积的工具调用槽（Anthropic 与 Responses 的参数都是分片下发的）。 */
private class ToolSlot(val id: String, val name: String) {
    val args = StringBuilder()
    fun toToolCall() = ToolCall(id = id, function = ToolCallFunction(name = name, arguments = args.toString().ifBlank { "{}" }))
}

private class StreamState {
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
private class Delta(val content: String = "", val reasoning: String = "")

private fun handleAnthropicData(data: String, st: StreamState): Delta {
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

private fun handleResponsesData(data: String, st: StreamState): Delta {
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

private fun handleData(protocol: ApiProtocol, data: String, st: StreamState): Delta =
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
    prefs: android.content.SharedPreferences? = null
): RawStreamResult = withContext(Dispatchers.IO) {
    val url = protocolRequestUrl(baseUrl, protocol)
    val body = buildBody(protocol, model, toPlainMessages(messages), systemPrompt, false, temperature, topP, maxTokens)
    try {
        val request = Request.Builder()
            .url(url)
            .withProtocolAuth(protocol, apiKey)
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(PROTO_JSON))
            .build()
        protoClient.newCall(request).execute().use { resp ->
            val text = resp.body?.string() ?: ""
            if (!resp.isSuccessful) {
                prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "protocolOnce", request = "POST $url", response = "HTTP ${resp.code}", error = text.take(300)), it) }
                return@withContext RawStreamResult(error = "HTTP ${resp.code}: ${text.take(200)}")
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
    onDelta: suspend (content: String, reasoning: String) -> Unit,
    prefs: android.content.SharedPreferences? = null
): RawStreamResult = withContext(Dispatchers.IO) {
    val url = protocolRequestUrl(baseUrl, protocol)
    val body = buildBody(protocol, model, toPlainMessages(messages), systemPrompt, true, temperature, topP, maxTokens)
    val st = StreamState()
    var response: okhttp3.Response? = null
    try {
        val request = Request.Builder()
            .url(url)
            .withProtocolAuth(protocol, apiKey)
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .post(body.toString().toRequestBody(PROTO_JSON))
            .build()
        response = protoClient.newCall(request).execute()
        if (!response.isSuccessful) {
            val err = response.body?.string() ?: ""
            prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "protocolStream", request = "POST $url ($model)", response = "HTTP ${response.code}", error = err.take(300)), it) }
            return@withContext RawStreamResult(error = "HTTP ${response.code}: ${err.take(200)}")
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
