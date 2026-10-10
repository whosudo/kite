package com.example.myapp

import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

private val JSON = "application/json; charset=utf-8".toMediaType()

private val httpClient = OkHttpClient.Builder()
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(120, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .build()

// ─── baseUrl 归一化 ───────────────────────────────────────────
//
// 下面所有端点都自行拼接版本段（/chat/completions、/models），因此 baseUrl 若已自带
// 版本段就不能再补一个 /v1，否则会拼出 /v1/v1/… 这种必然 404 的路径。
// 服务商模板给的大多是自带版本段的形态（OpenAI /v1、智谱 /api/paas/v4、火山 /api/v3、
// Groq /openai/v1），Gemini 给到 /v1beta/openai，同样视为「已就位」；
// 阿里通义给的 /compatible-mode 不带版本段，正常补 /v1。

/** 结尾已是版本段（/v1、/v1beta…）或 OpenAI 兼容面（/openai）时，视为 API 根已完整。 */
private val API_ROOT_SUFFIX = Regex("""/(v\d+[a-z]*|openai)$""", RegexOption.IGNORE_CASE)

/** 去掉用户可能多填的完整端点尾巴，得到裸 baseUrl。 */
private fun bareBaseUrl(baseUrl: String): String = baseUrl.trim()
    .trimEnd('/')
    .removeSuffix("/chat/completions")
    .removeSuffix("/completions")
    .removeSuffix("/models")
    .trimEnd('/')

/** 归一化成 API 根：已自带版本段则原样使用，否则补 /v1。 */
internal fun apiRoot(baseUrl: String): String {
    val bare = bareBaseUrl(baseUrl)
    return if (API_ROOT_SUFFIX.containsMatchIn(bare)) bare else "$bare/v1"
}

/** 对话补全端点。 */
internal fun chatCompletionsUrl(baseUrl: String): String = "${apiRoot(baseUrl)}/chat/completions"

/** 模型列表端点。 */
internal fun modelsUrl(baseUrl: String): String = "${apiRoot(baseUrl)}/models"

// ─── 流式聊天（支持系统消息、温度、思考模式）────────

suspend fun streamChat(
    baseUrl: String,
    apiKey: String,
    model: String,
    messages: List<ChatMessage>,
    systemPrompt: String = "",
    temperature: Float = 0.7f,
    topP: Float = 1.0f,
    thinkingMode: ThinkingMode = ThinkingMode.OFF,
    maxTokens: Int = 0,
    tools: List<ToolDefinition>? = null,
    onChunk: (content: String, reasoning: String) -> Unit,
    onToolCalls: ((List<ToolCall>) -> Unit)? = null,
    onError: (String) -> Unit,
    prefs: android.content.SharedPreferences? = null,
    protocol: ApiProtocol = ApiProtocol.CHAT_COMPLETIONS
): AgentStreamResult = withContext(Dispatchers.IO) {
    // 非 Chat Completions 协议走 ApiProtocols.kt 的独立实现；下面这条路一行未改，保证老行为不回归
    if (protocol != ApiProtocol.CHAT_COMPLETIONS) {
        val r = protocolChatStream(
            protocol = protocol, baseUrl = baseUrl, apiKey = apiKey, model = model,
            messages = messages, systemPrompt = systemPrompt, temperature = temperature,
            topP = topP, maxTokens = maxTokens,
            onDelta = { c, rs -> if (c.isNotEmpty() || rs.isNotEmpty()) onChunk(c, rs) },
            prefs = prefs
        )
        if (r.error.isNotBlank() && r.content.isEmpty()) onError(r.error)
        return@withContext AgentStreamResult(
            content = r.content,
            toolCalls = r.toolCalls,
            error = r.error,
            promptTokens = r.promptTokens,
            completionTokens = r.completionTokens,
            totalTokens = r.totalTokens,
            finishReason = r.finishReason,
            httpCode = r.httpCode,
            retryAfterSec = r.retryAfterSec
        )
    }
    var response: okhttp3.Response? = null
    var reader: java.io.BufferedReader? = null
    val requestUrl = chatCompletionsUrl(baseUrl)
    val msgCount = messages.size
    var reqSummary = "POST $requestUrl\nModel: $model\nMessages: $msgCount"
    try {
        val apiMessages = mutableListOf<Map<String, Any>>()
        if (systemPrompt.isNotBlank()) {
            apiMessages.add(mapOf("role" to "system", "content" to systemPrompt))
        }
        for (msg in messages) {
            if (msg.role != "system" && msg.role != "search" && msg.role != "link" && msg.role != "status" && msg.role != "agent_step") {
                val imageAttachments = msg.attachments.filter { it.isImage && it.base64Data.isNotEmpty() }
                if (imageAttachments.isNotEmpty()) {
                    val parts = mutableListOf<Map<String, Any>>()
                    if (msg.content.isNotEmpty()) {
                        parts.add(mapOf("type" to "text", "text" to msg.content))
                    }
                    for (img in imageAttachments) {
                        val mime = img.mimeType.ifEmpty { "image/jpeg" }
                        parts.add(mapOf(
                            "type" to "image_url",
                            "image_url" to mapOf("url" to "data:$mime;base64,${img.base64Data}")
                        ))
                    }
                    apiMessages.add(mapOf("role" to msg.role, "content" to parts))
                } else {
                    apiMessages.add(mapOf("role" to msg.role, "content" to msg.content))
                }
            }
        }

        // minimal=true 时仅发送广泛兼容的标准字段，用于对 stream_options / enable_thinking
        // 等非标准字段敏感的服务商（如阶跃星辰 step-*、部分严格 OpenAI 端点）做回退重试。
        fun buildBody(minimal: Boolean): JsonObject = JsonObject().apply {
            addProperty("model", model)
            add("messages", gson.toJsonTree(apiMessages))
            addProperty("stream", true)
            addProperty("temperature", temperature)
            if (topP < 1.0f) addProperty("top_p", String.format("%.2f", topP).toFloat())
            if (maxTokens > 0) addProperty("max_tokens", maxTokens)
            if (!minimal) {
                // 请求服务端在流式结束时返回 token 用量（OpenAI 兼容；部分服务商不支持，失败会自动去掉重试）
                add("stream_options", JsonObject().apply { addProperty("include_usage", true) })
                if (thinkingMode != ThinkingMode.OFF) addProperty("enable_thinking", true)
            }
            if (tools != null && tools.isNotEmpty()) {
                add("tools", gson.toJsonTree(tools))
            }
        }

        fun execute(minimal: Boolean): okhttp3.Response {
            val body = buildBody(minimal)
            reqSummary = "POST $requestUrl\nModel: $model\nMessages: $msgCount\nBody: ${body}"
            val request = Request.Builder()
                .url(requestUrl)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(body.toString().toRequestBody(JSON))
                .build()
            return httpClient.newCall(request).execute()
        }

        var resp = execute(minimal = false)
        // 兼容性回退：收到 400 时去掉 stream_options / enable_thinking 等非标准字段重试一次，保证流式可用。
        if (!resp.isSuccessful && resp.code == 400) {
            val firstErr = try { resp.body?.string() } catch (_: Exception) { "" }
            try { resp.close() } catch (_: Exception) {}
            prefs?.let { LogStore.add(LogEntry(level = "WARN", tag = "streamChat", request = reqSummary, response = "HTTP 400: $firstErr", error = "回退到最简参数重试"), it) }
            resp = execute(minimal = true)
        }
        response = resp

        if (!resp.isSuccessful) {
            val errorBody = resp.body?.string() ?: "Unknown error"
            val errMsg = "HTTP ${resp.code}"
            prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "streamChat", request = reqSummary, response = "HTTP ${resp.code}\n$errorBody", error = errMsg), it) }
            onError("API 错误 (${resp.code}): $errorBody")
            return@withContext AgentStreamResult(
                error = errMsg,
                httpCode = resp.code,
                retryAfterSec = resp.header("Retry-After")?.trim()?.toIntOrNull()
            )
        }

        val responseBody = response?.body ?: run {
            prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "streamChat", request = reqSummary, response = "", error = "响应体为空"), it) }
            onError("响应体为空")
            return@withContext AgentStreamResult(error = "响应体为空")
        }

        reader = responseBody.charStream().buffered()
        val respBuf = StringBuilder()
        var chunkCount = 0
        val collectedToolCalls = mutableListOf<ToolCall>()
        val contentBuf = StringBuilder()
        var usagePrompt = 0
        var usageCompletion = 0
        var usageTotal = 0
        var finishReason = ""

        while (true) {
            val line = reader!!.readLine() ?: break
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            if (trimmed.startsWith("data: ")) {
                val data = trimmed.substring(6).trim()
                if (data == "[DONE]") break
                respBuf.appendLine(data)
                chunkCount++

                try {
                    val chunk = gson.fromJson(data, StreamChunk::class.java)
                    chunk.usage?.let {
                        usagePrompt = it.promptTokens
                        usageCompletion = it.completionTokens
                        usageTotal = it.totalTokens
                    }
                    chunk.choices?.firstOrNull()?.finishReason?.let {
                        if (it.isNotEmpty()) finishReason = it
                    }
                    val delta = chunk.choices?.firstOrNull()?.delta
                    val content = delta?.content ?: ""
                    val reasoning = delta?.reasoningContent ?: ""

                    if (content.isNotEmpty() || reasoning.isNotEmpty()) {
                        contentBuf.append(content)
                        withContext(Dispatchers.Main) {
                            onChunk(content, reasoning)
                        }
                    }
                    // 收集 tool_calls（流式增量拼接）
                    delta?.toolCalls?.forEach { tc ->
                        while (collectedToolCalls.size <= (tc.id.takeIf { it.isNotEmpty() }?.let { 0 }
                            ?: collectedToolCalls.size)) {
                            collectedToolCalls.add(ToolCall(id = "", function = ToolCallFunction()))
                        }
                        val idx = collectedToolCalls.indexOfFirst { it.id == tc.id || it.id.isEmpty() }
                        if (idx >= 0) {
                            val existing = collectedToolCalls[idx]
                            collectedToolCalls[idx] = existing.copy(
                                id = tc.id.ifEmpty { existing.id },
                                type = tc.type.ifEmpty { existing.type },
                                function = tc.function?.let { fn ->
                                    ToolCallFunction(
                                        name = fn.name.ifEmpty { existing.function?.name ?: "" },
                                        arguments = (existing.function?.arguments ?: "") + fn.arguments
                                    )
                                } ?: existing.function
                            )
                        } else {
                            collectedToolCalls.add(tc)
                        }
                    }
                } catch (_: kotlinx.coroutines.CancellationException) {
                    throw kotlinx.coroutines.CancellationException()
                } catch (_: Exception) {
                }
            }
        }
        val respPreview = respBuf.toString().take(2000)
        prefs?.let { LogStore.add(LogEntry(level = "INFO", tag = "streamChat",
            request = reqSummary,
            response = "HTTP ${response?.code}\nChunks: $chunkCount\n$respPreview"), it) }
        val validToolCalls = collectedToolCalls.filter { it.id.isNotEmpty() && it.function != null }
        if (validToolCalls.isNotEmpty()) {
            onToolCalls?.let { withContext(Dispatchers.Main) { it(validToolCalls) } }
            return@withContext AgentStreamResult(toolCalls = validToolCalls)
        }
        return@withContext AgentStreamResult(
            content = contentBuf.toString(),
            promptTokens = usagePrompt,
            completionTokens = usageCompletion,
            totalTokens = usageTotal,
            finishReason = finishReason
        )
    } catch (_: kotlinx.coroutines.CancellationException) {
        throw kotlinx.coroutines.CancellationException()
    } catch (e: Exception) {
        val errMsg = "连接失败: ${e.message}"
        prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "streamChat", request = reqSummary, response = "", error = errMsg), it) }
        onError(errMsg)
        return@withContext AgentStreamResult(error = errMsg)
    } finally {
        try { reader?.close() } catch (_: Exception) {}
        try { response?.close() } catch (_: Exception) {}
    }
}

// ─── 底层流式补全（供 AgentEngine 复用；直接接受已构建的 apiMessages）─────
//
// 与 streamChat 的区别：调用方自行组装 messages（含 assistant.tool_calls / role=tool），
// 支持多个工具调用的 index 增量拼接，返回原始结果交由引擎驱动多轮循环。

/**
 * 流式安全地从 content 文本流中剥离 <think>…</think> 段落，把其中文字归入 reasoning。
 * 通过 holdback 机制处理可能被拆分到多个 chunk 的标签边界，保证不会把半个标签当正文吐出，
 * 也不会让思考草稿（常含 ## 标题、`代码` 等）污染最终 Markdown。
 */
internal class ThinkSplitter {
    private var inThink = false
    private val buf = StringBuilder()

    fun feed(chunk: String, onContent: (String) -> Unit, onReasoning: (String) -> Unit) {
        if (chunk.isEmpty()) return
        buf.append(chunk)
        while (buf.isNotEmpty()) {
            if (!inThink) {
                val open = buf.indexOf(OPEN)
                if (open >= 0) {
                    if (open > 0) onContent(buf.substring(0, open))
                    buf.delete(0, open + OPEN.length)
                    inThink = true
                } else {
                    val keep = partialTail(buf, OPEN)
                    if (buf.length > keep) { onContent(buf.substring(0, buf.length - keep)); buf.delete(0, buf.length - keep) }
                    break
                }
            } else {
                val close = buf.indexOf(CLOSE)
                if (close >= 0) {
                    if (close > 0) onReasoning(buf.substring(0, close))
                    buf.delete(0, close + CLOSE.length)
                    inThink = false
                } else {
                    val keep = partialTail(buf, CLOSE)
                    if (buf.length > keep) { onReasoning(buf.substring(0, buf.length - keep)); buf.delete(0, buf.length - keep) }
                    break
                }
            }
        }
    }

    fun flush(onContent: (String) -> Unit, onReasoning: (String) -> Unit) {
        if (buf.isEmpty()) return
        if (inThink) onReasoning(buf.toString()) else onContent(buf.toString())
        buf.setLength(0)
    }

    /** 若末尾是 tag 的某个前缀则返回需保留的长度，避免把跨 chunk 的标签拆开误判。 */
    private fun partialTail(sb: StringBuilder, tag: String): Int {
        val max = minOf(tag.length - 1, sb.length)
        for (k in max downTo 1) {
            var match = true
            val start = sb.length - k
            for (i in 0 until k) if (sb[start + i] != tag[i]) { match = false; break }
            if (match) return k
        }
        return 0
    }

    companion object { private const val OPEN = "<think>"; private const val CLOSE = "</think>" }
}

suspend fun streamChatCompletion(
    baseUrl: String,
    apiKey: String,
    model: String,
    apiMessages: List<Map<String, Any>>,
    tools: List<ToolDefinition>?,
    temperature: Float,
    topP: Float,
    maxTokens: Int,
    thinkingMode: ThinkingMode = ThinkingMode.OFF,
    onDelta: suspend (content: String, reasoning: String) -> Unit,
    prefs: android.content.SharedPreferences? = null,
    protocol: ApiProtocol = ApiProtocol.CHAT_COMPLETIONS
): RawStreamResult = withContext(Dispatchers.IO) {
    // 非 Chat Completions 协议走 ApiProtocols.kt 的独立实现（含工具映射）；下面这条路一行未改
    if (protocol != ApiProtocol.CHAT_COMPLETIONS) {
        return@withContext protocolChatStreamWithTools(
            protocol = protocol, baseUrl = baseUrl, apiKey = apiKey, model = model,
            apiMessages = apiMessages, tools = tools,
            temperature = temperature, topP = topP, maxTokens = maxTokens,
            onDelta = onDelta, prefs = prefs
        )
    }
    val requestUrl = chatCompletionsUrl(baseUrl)
    var response: okhttp3.Response? = null
    var reader: java.io.BufferedReader? = null
    var reqSummary = "POST $requestUrl\nModel: $model\nMessages: ${apiMessages.size}"
    try {
        fun buildBody(minimal: Boolean): JsonObject = JsonObject().apply {
            addProperty("model", model)
            add("messages", gson.toJsonTree(apiMessages))
            addProperty("stream", true)
            addProperty("temperature", temperature)
            if (topP < 1.0f) addProperty("top_p", String.format("%.2f", topP).toFloat())
            if (maxTokens > 0) addProperty("max_tokens", maxTokens)
            if (!minimal) {
                add("stream_options", JsonObject().apply { addProperty("include_usage", true) })
                // 与非 agent 路径一致：思考模式开启时请求 enable_thinking（部分服务商需要；不支持会在 400 回退时去掉）
                if (thinkingMode != ThinkingMode.OFF) addProperty("enable_thinking", true)
            }
            if (!tools.isNullOrEmpty()) add("tools", gson.toJsonTree(tools))
        }
        fun execute(minimal: Boolean): okhttp3.Response {
            val body = buildBody(minimal)
            reqSummary = "POST $requestUrl\nModel: $model\nMessages: ${apiMessages.size}\nBody: $body"
            val request = Request.Builder()
                .url(requestUrl)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(body.toString().toRequestBody(JSON))
                .build()
            return httpClient.newCall(request).execute()
        }

        var resp = execute(minimal = false)
        if (!resp.isSuccessful && resp.code == 400) {
            val firstErr = try { resp.body?.string() } catch (_: Exception) { "" }
            try { resp.close() } catch (_: Exception) {}
            prefs?.let { LogStore.add(LogEntry(level = "WARN", tag = "agentStream", request = reqSummary, response = "HTTP 400: $firstErr", error = "回退到最简参数重试"), it) }
            resp = execute(minimal = true)
        }
        response = resp
        if (!resp.isSuccessful) {
            val errorBody = resp.body?.string() ?: "Unknown error"
            prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "agentStream", request = reqSummary, response = "HTTP ${resp.code}\n$errorBody", error = "HTTP ${resp.code}"), it) }
            return@withContext RawStreamResult(
                error = "API 错误 (${resp.code}): $errorBody",
                httpCode = resp.code,
                retryAfterSec = resp.header("Retry-After")?.trim()?.toIntOrNull()
            )
        }
        val responseBody = resp.body ?: return@withContext RawStreamResult(error = "响应体为空")
        reader = responseBody.charStream().buffered()

        class Acc { var id = ""; var name = ""; val args = StringBuilder() }
        val toolMap = LinkedHashMap<Int, Acc>()
        val contentBuf = StringBuilder()
        val reasoningBuf = StringBuilder()
        val splitter = ThinkSplitter()
        var usagePrompt = 0; var usageCompletion = 0; var usageTotal = 0
        var finishReason = ""
        var chunkCount = 0
        var lastToolIdx = -1  // 用于无 index 服务商的分片归位

        while (true) {
            val line = reader!!.readLine() ?: break
            val trimmed = line.trim()
            if (trimmed.isEmpty() || !trimmed.startsWith("data:")) continue
            val data = trimmed.substringAfter("data:").trim()
            if (data == "[DONE]") break
            chunkCount++
            try {
                val obj = gson.fromJson(data, JsonObject::class.java) ?: continue
                obj.getAsJsonObject("usage")?.let { u ->
                    u.get("prompt_tokens")?.takeIf { !it.isJsonNull }?.let { usagePrompt = it.asInt }
                    u.get("completion_tokens")?.takeIf { !it.isJsonNull }?.let { usageCompletion = it.asInt }
                    u.get("total_tokens")?.takeIf { !it.isJsonNull }?.let { usageTotal = it.asInt }
                }
                val choices = obj.getAsJsonArray("choices")
                if (choices != null && choices.size() > 0) {
                    val choice = choices[0].asJsonObject
                    choice.get("finish_reason")?.takeIf { !it.isJsonNull }?.asString?.let { if (it.isNotEmpty()) finishReason = it }
                    val delta = choice.getAsJsonObject("delta")
                    if (delta != null) {
                        val c = delta.get("content")?.takeIf { !it.isJsonNull }?.asString ?: ""
                        // reasoning_content 为主流字段；部分服务商用 reasoning，两者都读做兜底。
                        val r = (delta.get("reasoning_content")?.takeIf { !it.isJsonNull }?.asString
                            ?: delta.get("reasoning")?.takeIf { !it.isJsonNull }?.asString) ?: ""
                        var outC = ""; var outR = r
                        if (r.isNotEmpty()) reasoningBuf.append(r)
                        // content 内可能夹带 <think>…</think>（DeepSeek-R1/QwQ 等），流式安全剥离到思考区，避免污染 Markdown。
                        if (c.isNotEmpty()) splitter.feed(c,
                            onContent = { seg -> contentBuf.append(seg); outC += seg },
                            onReasoning = { seg -> reasoningBuf.append(seg); outR += seg })
                        if (outC.isNotEmpty() || outR.isNotEmpty()) onDelta(outC, outR)
                        delta.getAsJsonArray("tool_calls")?.forEach { el ->
                            val tcObj = el.asJsonObject
                            // index 为标准分片键；个别服务商不发 index，则据 id/name 视为新调用另起槽位，
                            // 纯 arguments 续片则接上一次的槽位，避免多工具并行时全部并入 index 0。
                            val explicitIdx = tcObj.get("index")?.takeIf { !it.isJsonNull }?.asInt
                            val hasIdOrName = tcObj.get("id")?.takeIf { !it.isJsonNull } != null ||
                                tcObj.getAsJsonObject("function")?.get("name")?.takeIf { !it.isJsonNull } != null
                            val idx = when {
                                explicitIdx != null -> explicitIdx
                                hasIdOrName -> toolMap.size
                                lastToolIdx >= 0 -> lastToolIdx
                                else -> 0
                            }
                            lastToolIdx = idx
                            val acc = toolMap.getOrPut(idx) { Acc() }
                            tcObj.get("id")?.takeIf { !it.isJsonNull }?.asString?.let { if (it.isNotEmpty()) acc.id = it }
                            tcObj.getAsJsonObject("function")?.let { fn ->
                                fn.get("name")?.takeIf { !it.isJsonNull }?.asString?.let { if (it.isNotEmpty()) acc.name = it }
                                // arguments 标准为字符串分片累加；个别服务商会直接给 JSON 对象，也停兜底。
                                fn.get("arguments")?.takeIf { !it.isJsonNull }?.let { argEl ->
                                    acc.args.append(if (argEl.isJsonPrimitive) argEl.asString else argEl.toString())
                                }
                            }
                        }
                    }
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                throw kotlinx.coroutines.CancellationException()
            } catch (_: Exception) {
            }
        }

        // 冲刷 <think> 分离器中挂起的尾部（仅在流以半个标签结尾的边缘情况才有内容）
        // ── 回退：流式 + tools 在部分服务商（如阿里 Qwen/百炼）下既不返回 content
        //    也不返回可解析的 tool_calls，导致 AgentEngine 拿到空结果而静默空白。
        //    此时用非流式重试一次，从 choices[0].message 取真实结果。
        if (chunkCount == 0 || (contentBuf.isEmpty() && toolMap.values.none { it.name.isNotEmpty() })) {
            prefs?.let { LogStore.add(LogEntry(level = "WARN", tag = "agentStream", request = reqSummary, response = "流式无内容/无工具调用，回退非流式", error = "stream+tools fallback"), it) }
            val fbBody = JsonObject().apply {
                addProperty("model", model)
                add("messages", gson.toJsonTree(apiMessages))
                addProperty("stream", false)
                addProperty("temperature", temperature)
                if (topP < 1.0f) addProperty("top_p", String.format("%.2f", topP).toFloat())
                if (maxTokens > 0) addProperty("max_tokens", maxTokens)
                if (thinkingMode != ThinkingMode.OFF) addProperty("enable_thinking", true)
                if (!tools.isNullOrEmpty()) add("tools", gson.toJsonTree(tools))
            }
            try {
                val fbReq = Request.Builder()
                    .url(requestUrl)
                    .header("Authorization", "Bearer $apiKey")
                    .header("Content-Type", "application/json")
                    .post(fbBody.toString().toRequestBody(JSON))
                    .build()
                val fbClient = httpClient.newBuilder().readTimeout(120, TimeUnit.SECONDS).build()
                fbClient.newCall(fbReq).execute().use { fbResp ->
                    if (fbResp.isSuccessful) {
                        val fbText = fbResp.body?.string() ?: ""
                        prefs?.let { LogStore.add(LogEntry(level = "INFO", tag = "agentStream", request = reqSummary, response = "回退响应 HTTP ${fbResp.code}\n${fbText.take(500)}"), it) }
                        val fbObj = gson.fromJson(fbText, JsonObject::class.java)
                        val fbChoice = fbObj?.getAsJsonArray("choices")?.firstOrNull()?.asJsonObject
                        val fbMessage = fbChoice?.getAsJsonObject("message")
                        if (fbMessage != null) {
                            val fbContent = fbMessage.get("content")?.takeIf { !it.isJsonNull }?.asString ?: ""
                            val fbReasoning = (fbMessage.get("reasoning_content")?.takeIf { !it.isJsonNull }?.asString
                                ?: fbMessage.get("reasoning")?.takeIf { !it.isJsonNull }?.asString) ?: ""
                            var outC = ""; var outR = ""
                            if (fbReasoning.isNotEmpty()) { reasoningBuf.append(fbReasoning); outR += fbReasoning }
                            if (fbContent.isNotEmpty()) {
                                splitter.feed(fbContent,
                                    onContent = { seg -> contentBuf.append(seg); outC += seg },
                                    onReasoning = { seg -> reasoningBuf.append(seg); outR += seg })
                            }
                            if (outC.isNotEmpty() || outR.isNotEmpty()) onDelta(outC, outR)
                            fbMessage.getAsJsonArray("tool_calls")?.forEach { el ->
                                val tcObj = el.asJsonObject
                                val idx = toolMap.size
                                val acc = toolMap.getOrPut(idx) { Acc() }
                                tcObj.get("id")?.takeIf { !it.isJsonNull }?.asString?.let { if (it.isNotEmpty()) acc.id = it }
                                tcObj.getAsJsonObject("function")?.let { fn ->
                                    fn.get("name")?.takeIf { !it.isJsonNull }?.asString?.let { if (it.isNotEmpty()) acc.name = it }
                                    fn.get("arguments")?.takeIf { !it.isJsonNull }?.let { arg ->
                                        acc.args.append(if (arg.isJsonPrimitive) arg.asString else arg.toString())
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                throw kotlinx.coroutines.CancellationException()
            } catch (_: Exception) {
            }
        }

        run {
            val fc = StringBuilder(); val fr = StringBuilder()
            splitter.flush({ fc.append(it) }, { fr.append(it) })
            if (fc.isNotEmpty()) contentBuf.append(fc)
            if (fr.isNotEmpty()) reasoningBuf.append(fr)
            if (fc.isNotEmpty() || fr.isNotEmpty()) onDelta(fc.toString(), fr.toString())
        }

        val toolCalls = toolMap.entries.sortedBy { it.key }.mapNotNull { (i, acc) ->
            if (acc.name.isEmpty()) null
            else ToolCall(
                id = acc.id.ifEmpty { "call_$i" }, type = "function",
                function = ToolCallFunction(name = acc.name, arguments = acc.args.toString())
            )
        }
        prefs?.let { LogStore.add(LogEntry(level = "INFO", tag = "agentStream", request = reqSummary, response = "HTTP ${resp.code}\nChunks: $chunkCount, tools: ${toolCalls.size}, finish: $finishReason"), it) }
        return@withContext RawStreamResult(
            content = contentBuf.toString(), reasoning = reasoningBuf.toString(),
            toolCalls = toolCalls, finishReason = finishReason,
            promptTokens = usagePrompt, completionTokens = usageCompletion, totalTokens = usageTotal
        )
    } catch (_: kotlinx.coroutines.CancellationException) {
        throw kotlinx.coroutines.CancellationException()
    } catch (e: Exception) {
        val errMsg = "连接失败: ${e.message}"
        prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "agentStream", request = reqSummary, response = "", error = errMsg), it) }
        return@withContext RawStreamResult(error = errMsg)
    } finally {
        try { reader?.close() } catch (_: Exception) {}
        try { response?.close() } catch (_: Exception) {}
    }
}

// ─── Agent 搜索工具定义 ────────────────────────────

val searchToolDef = ToolDefinition(
    function = ToolFunctionDef(
        name = "web_search",
        description = "在互联网上搜索信息。当用户的问题需要最新信息、事实验证、或你不确定的知识时使用此工具。",
        parameters = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "query" to mapOf(
                    "type" to "string",
                    "description" to "搜索关键词，简洁精准"
                )
            ),
            "required" to listOf("query")
        )
    )
)

// ─── Agent 聊天（支持多轮工具调用）────────────────────

suspend fun agentChat(
    baseUrl: String,
    apiKey: String,
    model: String,
    messages: List<ChatMessage>,
    systemPrompt: String = "",
    temperature: Float = 0.7f,
    topP: Float = 1.0f,
    maxTokens: Int = 0,
    maxRounds: Int = 10,
    searchConfig: SearchConfig,
    onChunk: (content: String, reasoning: String) -> Unit,
    onSearchStatus: (String) -> Unit,
    onError: (String) -> Unit,
    prefs: android.content.SharedPreferences? = null
): AgentStreamResult = withContext(Dispatchers.IO) {
    val apiMessages = mutableListOf<Map<String, Any>>()
    if (systemPrompt.isNotBlank()) {
        apiMessages.add(mapOf("role" to "system", "content" to systemPrompt))
    }
    for (msg in messages) {
        if (msg.role != "search" && msg.role != "link") {
            apiMessages.add(mapOf("role" to msg.role, "content" to msg.content))
        }
    }

    var round = 0
    while (round < maxRounds) {
        round++
        prefs?.let { LogStore.add(LogEntry(level = "INFO", tag = "agentChat", request = "第 $round 轮请求 (${apiMessages.size} 条消息)"), it) }

        // 用非流式请求检测 tool_calls（mimo-v2.5 流式模式不返回 tool_calls）
        val requestUrl = chatCompletionsUrl(baseUrl)
        val body = JsonObject().apply {
            addProperty("model", model)
            add("messages", gson.toJsonTree(apiMessages))
            addProperty("stream", false)
            addProperty("temperature", temperature)
            if (topP < 1.0f) addProperty("top_p", String.format("%.2f", topP).toFloat())
            if (maxTokens > 0) addProperty("max_tokens", maxTokens)
            add("tools", gson.toJsonTree(listOf(searchToolDef)))
        }

        val request = Request.Builder()
            .url(requestUrl)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(JSON))
            .build()

        val client = httpClient.newBuilder().readTimeout(60, TimeUnit.SECONDS).build()
        val response = client.newCall(request).execute()
        try {
            if (!response.isSuccessful) {
                val err = "HTTP ${response.code}"
                withContext(Dispatchers.Main) { onError(err) }
                return@withContext AgentStreamResult(error = err)
            }

            val respBody = response.body?.string() ?: ""
            prefs?.let { LogStore.add(LogEntry(level = "INFO", tag = "agentChat", request = "响应长度: ${respBody.length}", response = respBody.take(500)), it) }
            val respJson = try {
                gson.fromJson(respBody, com.google.gson.JsonObject::class.java)
            } catch (e: Exception) {
                val errMsg = "响应解析失败: ${e.message}"
                prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "agentChat", request = "JSON解析", error = errMsg), it) }
                withContext(Dispatchers.Main) { onError(errMsg) }
                return@withContext AgentStreamResult(error = errMsg)
            }
            val choice = respJson.getAsJsonArray("choices")?.get(0)?.asJsonObject
            val finishReason = choice?.get("finish_reason")?.asString ?: ""
            val message = choice?.getAsJsonObject("message")
            val toolCallsJson = message?.get("tool_calls")?.let { if (it is com.google.gson.JsonArray) it else null }
            prefs?.let { LogStore.add(LogEntry(level = "INFO", tag = "agentChat", request = "finish_reason=$finishReason, tool_calls=${toolCallsJson?.size() ?: 0}"), it) }

            if (finishReason == "tool_calls" && toolCallsJson != null && toolCallsJson.size() > 0) {
                // 解析 tool_calls
                val parsedToolCalls = mutableListOf<ToolCall>()
                for (i in 0 until toolCallsJson.size()) {
                    val tcJson = toolCallsJson.get(i).asJsonObject
                    val fnJson = tcJson.getAsJsonObject("function")
                    parsedToolCalls.add(ToolCall(
                        id = tcJson.get("id")?.asString ?: "call_$i",
                        type = "function",
                        function = ToolCallFunction(
                            name = fnJson?.get("name")?.asString ?: "",
                            arguments = fnJson?.get("arguments")?.asString ?: ""
                        )
                    ))
                }

                // 将 assistant 消息（含 tool_calls）加入 API 消息历史
                apiMessages.add(mapOf(
                    "role" to "assistant",
                    "content" to (message?.get("content")?.let { if (it.isJsonNull) "" else it.asString } ?: ""),
                    "tool_calls" to parsedToolCalls.map { tc ->
                        mapOf(
                            "id" to tc.id,
                            "type" to "function",
                            "function" to mapOf(
                                "name" to (tc.function?.name ?: ""),
                                "arguments" to (tc.function?.arguments ?: "")
                            )
                        )
                    }
                ))

                // 执行工具调用
                for (tc in parsedToolCalls) {
                    if (tc.function?.name == "web_search") {
                        prefs?.let { LogStore.add(LogEntry(level = "INFO", tag = "agentChat", request = "执行工具: ${tc.function.name}, args: ${tc.function.arguments}"), it) }
                        val args = try {
                            gson.fromJson(tc.function.arguments, com.google.gson.JsonObject::class.java)
                        } catch (_: Exception) { null }
                        val query = args?.get("query")?.asString ?: ""
                        if (query.isNotBlank()) {
                            withContext(Dispatchers.Main) {
                                onSearchStatus("🔍 搜索中: $query")
                            }
                            val searchResults = try {
                                searchWeb(query, searchConfig)
                            } catch (e: Exception) {
                                prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "agentChat", error = "搜索失败: ${e.message}"), it) }
                                emptyList()
                            }
                            val resultText = if (searchResults.isNotEmpty()) {
                                searchResults.take(5).mapIndexed { i, r ->
                                    "[${i + 1}] ${r.title}\n${r.url}\n${r.content}"
                                }.joinToString("\n\n")
                            } else {
                                "未找到相关结果"
                            }
                            // 将 tool 结果加入 API 消息历史
                            apiMessages.add(mapOf(
                                "role" to "tool",
                                "tool_call_id" to tc.id,
                                "content" to resultText
                            ))
                            withContext(Dispatchers.Main) {
                                onSearchStatus("🔍 搜索「$query」找到 ${searchResults.size} 条结果\n$resultText")
                            }
                        }
                    }
                }
                continue // 下一轮
            }

            // 无 tool_calls → 最终回答，用流式展示给用户
            prefs?.let { LogStore.add(LogEntry(level = "INFO", tag = "agentChat", request = "第 $round 轮完成, 返回最终回答"), it) }
            val finalContent = message?.get("content")?.let { if (it.isJsonNull) "" else it.asString } ?: ""
            val finalReasoning = message?.get("reasoning_content")?.let { if (it.isJsonNull) "" else it.asString } ?: ""
            if (finalReasoning.isNotEmpty()) {
                withContext(Dispatchers.Main) { onChunk("", finalReasoning) }
            }
            if (finalContent.isNotEmpty()) {
                withContext(Dispatchers.Main) { onChunk(finalContent, "") }
            }
            return@withContext AgentStreamResult(content = finalContent)

        } finally {
            response.close()
        }
    }

    return@withContext AgentStreamResult(error = "Agent 搜索达到最大轮数 ($maxRounds)")
}

// ─── 获取可用模型列表 ────────────────────────────

/**
 * 拉模型列表，并**保留 HTTP 状态码**（供密钥轮换判定：401 判失效、429 冷却、5xx 换 key 重试）。
 *
 * 兼容旧签名见下面的 [fetchModels]——那层薄包装只为不打扰既有调用点与测试。
 */
suspend fun fetchModelsAttempt(
    baseUrl: String,
    apiKey: String,
    protocol: ApiProtocol = ApiProtocol.CHAT_COMPLETIONS
): KeyAttempt<List<ModelInfo>> = withContext(Dispatchers.IO) {
    val started = System.currentTimeMillis()
    try {
        val request = Request.Builder()
            .url(modelsUrl(baseUrl))
            .withProtocolAuth(protocol, apiKey)
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            val latency = System.currentTimeMillis() - started
            if (!response.isSuccessful) {
                val errorBody = try { response.body?.string() ?: "" } catch (_: Exception) { "" }
                return@withContext KeyAttempt(
                    null, false, response.code,
                    "API 错误 (${response.code}): ${errorBody.take(200)}",
                    latency,
                    retryAfterSec = response.header("Retry-After")?.trim()?.toIntOrNull()
                )
            }
            val body = try { response.body?.string() ?: "" } catch (_: Exception) { "" }
            // 保留厂商给出的 display_name / 上下文窗口等附加字段，供导入时自动补全元数据
            val models = try {
                gson.fromJson(body, ModelsResponse::class.java)?.data
                    ?.filter { it.id.isNotBlank() }
                    ?.sortedBy { it.id }
                    ?: emptyList()
            } catch (_: Exception) { emptyList() }
            KeyAttempt(models, true, response.code, "", latency)
        }
    } catch (e: Exception) {
        KeyAttempt(null, false, 0, "获取模型失败: ${e.message}", System.currentTimeMillis() - started)
    }
}

suspend fun fetchModels(
    baseUrl: String,
    apiKey: String,
    protocol: ApiProtocol = ApiProtocol.CHAT_COMPLETIONS
): Result<List<ModelInfo>> {
    val a = fetchModelsAttempt(baseUrl, apiKey, protocol)
    return if (a.success) Result.success(a.payload ?: emptyList())
    else Result.failure(Exception(a.error))
}

// ─── 单个 API Key 的体检（密钥状态监测用）────────

/**
 * 用一个密钥请求 `/models`，用于密钥状态体检。
 *
 * 只做一次轻量 GET：能列出模型即视为该密钥可用。重点是拿到**明确的 HTTP 状态码**——
 * 401/403 表示鉴权失败、429 表示限流、5xx 表示服务端问题，这三类在 [KeyRotationPolicy] 里
 * 有完全不同的处置方式，所以不能只回一个布尔值。
 */
suspend fun testApiKey(
    baseUrl: String,
    apiKey: String,
    protocol: ApiProtocol = ApiProtocol.CHAT_COMPLETIONS
): KeyAttempt<Int> = withContext(Dispatchers.IO) {
    val start = System.currentTimeMillis()
    try {
        val request = Request.Builder()
            .url(modelsUrl(baseUrl))
            .withProtocolAuth(protocol, apiKey)
            .get()
            .build()
        httpClient.newCall(request).execute().use { resp ->
            val latency = System.currentTimeMillis() - start
            val body = try { resp.body?.string() ?: "" } catch (_: Exception) { "" }
            if (!resp.isSuccessful) {
                return@withContext KeyAttempt(
                    null, false, resp.code,
                    "HTTP ${resp.code}: ${body.take(160)}",
                    latency,
                    retryAfterSec = resp.header("Retry-After")?.trim()?.toIntOrNull()
                )
            }
            val count = try {
                gson.fromJson(body, ModelsResponse::class.java)?.data?.size ?: 0
            } catch (_: Exception) { 0 }
            KeyAttempt(count, true, resp.code, "", latency)
        }
    } catch (e: Exception) {
        KeyAttempt(null, false, 0, e.message ?: "请求失败", System.currentTimeMillis() - start)
    }
}

// ─── 测试模型连通性 ──────────────────────────────

suspend fun testModel(
    baseUrl: String,
    apiKey: String,
    model: String,
    protocol: ApiProtocol = ApiProtocol.CHAT_COMPLETIONS
): TestResult = withContext(Dispatchers.IO) {
    val startTime = System.currentTimeMillis()

    // 非 Chat Completions 协议用该协议原生的最小请求探测连通性；
    // 加 20s 上限，避免点了「测试」按钮后长时间无响应。
    if (protocol != ApiProtocol.CHAT_COMPLETIONS) {
        val r = withTimeoutOrNull(20_000L) {
            protocolChatOnce(
                protocol = protocol, baseUrl = baseUrl, apiKey = apiKey, model = model,
                messages = listOf(ChatMessage(role = "user", content = "Hi")),
                systemPrompt = "", temperature = 1f, topP = 1f, maxTokens = 16
            )
        }
        val elapsed = System.currentTimeMillis() - startTime
        return@withContext when {
            r == null -> TestResult(model, false, "超时 (>20s)", elapsed)
            r.error.isBlank() -> TestResult(model, true, "可用", elapsed)
            else -> TestResult(model, false, r.error.take(120), elapsed)
        }
    }

    try {
        val testClient = httpClient.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()

        val messages = listOf(mapOf("role" to "user", "content" to "Hi"))
        val body = JsonObject().apply {
            addProperty("model", model)
            add("messages", gson.toJsonTree(messages))
            addProperty("max_tokens", 5)
        }

        val request = Request.Builder()
            .url(chatCompletionsUrl(baseUrl))
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(JSON))
            .build()

        val response = testClient.newCall(request).execute()
        val elapsed = System.currentTimeMillis() - startTime
        try {
            if (response.isSuccessful) {
                TestResult(model, true, "可用", elapsed)
            } else {
                val error = response.body?.string() ?: ""
                val msg = if (error.length > 80) error.take(80) + "..." else error
                TestResult(model, false, "错误 ${response.code}: $msg", elapsed)
            }
        } finally {
            response.close()
        }
    } catch (e: java.net.SocketTimeoutException) {
        TestResult(model, false, "超时 (>10s)", System.currentTimeMillis() - startTime)
    } catch (e: Exception) {
        TestResult(model, false, e.message ?: "连接失败", System.currentTimeMillis() - startTime)
    }
}

// ─── 联网搜索（多引擎支持）──────────────────────────

suspend fun searchWeb(
    query: String,
    config: SearchConfig
): List<SearchResult> = withContext(Dispatchers.IO) {
    try {
        val engine = try { SearchEngine.valueOf(config.engine.uppercase()) } catch (_: Exception) { SearchEngine.SEARXNG }
        when (engine) {
            SearchEngine.SEARXNG -> searchSearXNG(query, config)
            SearchEngine.BING -> searchBing(query, config.resultCount)
            SearchEngine.SOGOU -> searchSogou(query, config.resultCount)
            SearchEngine.SO360 -> search360(query, config.resultCount)
            SearchEngine.TAVILY -> searchTavily(query, config.resultCount, config.apiKey)
            SearchEngine.DUCKDUCKGO -> searchDuckDuckGo(query, config.resultCount)
        }
    } catch (_: Exception) {
        emptyList()
    }
}

// ─── SearXNG ───────────────────────────────────────

private suspend fun searchSearXNG(query: String, config: SearchConfig): List<SearchResult> {
    val url = "${config.instanceUrl.trimEnd('/')}/search?" +
            "q=${java.net.URLEncoder.encode(query, "UTF-8")}" +
            "&format=json&pageno=1"

    val request = Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .get()
        .build()

    val client = httpClient.newBuilder().readTimeout(15, TimeUnit.SECONDS).build()
    val response = client.newCall(request).execute()
    try {
        if (!response.isSuccessful) return emptyList()
        val body = response.body?.string() ?: return emptyList()
        val json = gson.fromJson(body, com.google.gson.JsonObject::class.java)
        val results = json.getAsJsonArray("results") ?: return emptyList()
        return results.take(config.resultCount.coerceAtLeast(1)).mapNotNull { item ->
            try {
                val obj = item.asJsonObject
                SearchResult(
                    title = obj.get("title")?.asString ?: "",
                    url = obj.get("url")?.asString ?: "",
                    content = obj.get("content")?.asString ?: ""
                )
            } catch (_: Exception) { null }
        }
    } finally {
        response.close()
    }
}

// ─── Bing ──────────────────────────────────────────

private suspend fun searchBing(query: String, count: Int): List<SearchResult> {
    val url = "https://www.bing.com/search?q=${java.net.URLEncoder.encode(query, "UTF-8")}&count=$count"
    val request = Request.Builder()
        .url(url)
        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
        .header("Referer", "https://www.bing.com/")
        .get()
        .build()

    val client = httpClient.newBuilder().readTimeout(15, TimeUnit.SECONDS).followRedirects(true).build()
    val response = client.newCall(request).execute()
    try {
        if (!response.isSuccessful) return emptyList()
        val html = response.body?.string() ?: return emptyList()
        val results = mutableListOf<SearchResult>()
        val itemRe = Regex("""<li class="b_algo"[^>]*>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
        val aRe = Regex("""<h2[^>]*><a[^>]+href="([^"]+)"[^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
        val snipRe = Regex("""<p[^>]*class="[^"]*b_lineclamp[^"]*"[^>]*>([\s\S]*?)</p>""", RegexOption.IGNORE_CASE)

        for (match in itemRe.findAll(html)) {
            if (results.size >= count) break
            val block = match.groupValues[1]
            val aMatch = aRe.find(block) ?: continue
            val href = aMatch.groupValues[1]
            if (href.startsWith("/") || href.startsWith("javascript:")) continue
            val title = aMatch.groupValues[2].replace(Regex("<[^>]+>"), "").trim()
            val snippet = snipRe.find(block)?.groupValues?.get(1)?.replace(Regex("<[^>]+>"), "")?.trim() ?: ""
            if (title.isNotEmpty()) {
                results.add(SearchResult(title = title, url = href, content = snippet.take(500)))
            }
        }
        return results
    } finally {
        response.close()
    }
}

// ─── 搜狗 ──────────────────────────────────────────

private suspend fun searchSogou(query: String, count: Int): List<SearchResult> {
    val url = "https://www.sogou.com/web?query=${java.net.URLEncoder.encode(query, "UTF-8")}"
    val request = Request.Builder()
        .url(url)
        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        .header("Accept-Language", "zh-CN,zh;q=0.9")
        .header("Referer", "https://www.sogou.com/")
        .get()
        .build()

    val client = httpClient.newBuilder().readTimeout(15, TimeUnit.SECONDS).followRedirects(true).build()
    val response = client.newCall(request).execute()
    try {
        if (!response.isSuccessful) return emptyList()
        val html = response.body?.string() ?: return emptyList()
        val results = mutableListOf<SearchResult>()
        val itemRe = Regex("""<div class="vrwrap"[^>]*>([\s\S]*?)</div><!--STATUS""", RegexOption.IGNORE_CASE)
        val aRe = Regex("""<h3[^>]*class="vr-title"[^>]*>[\s\S]*?<a[^>]+href="([^"]+)"[^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
        val snipRe = Regex("""<div class="fz-mid[^"]*"[^>]*>([\s\S]*?)</div>""", RegexOption.IGNORE_CASE)

        for (match in itemRe.findAll(html)) {
            if (results.size >= count) break
            val block = match.groupValues[1]
            val aMatch = aRe.find(block) ?: continue
            var href = aMatch.groupValues[1]
            if (href.startsWith("/")) href = "https://www.sogou.com$href"
            val title = aMatch.groupValues[2].replace(Regex("""<[^>]+>|<!--[\s\S]*?-->"""), "").trim()
            val snippet = snipRe.find(block)?.groupValues?.get(1)?.replace(Regex("<[^>]+>"), "")?.trim() ?: ""
            if (title.isNotEmpty()) {
                results.add(SearchResult(title = title, url = href, content = snippet.take(500)))
            }
        }
        return results
    } finally {
        response.close()
    }
}

// ─── 360搜索 ───────────────────────────────────────

private suspend fun search360(query: String, count: Int): List<SearchResult> {
    val url = "https://www.so.com/s?q=${java.net.URLEncoder.encode(query, "UTF-8")}"
    val request = Request.Builder()
        .url(url)
        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        .header("Accept-Language", "zh-CN,zh;q=0.9")
        .header("Referer", "https://www.so.com/")
        .get()
        .build()

    val client = httpClient.newBuilder().readTimeout(15, TimeUnit.SECONDS).followRedirects(true).build()
    val response = client.newCall(request).execute()
    try {
        if (!response.isSuccessful) return emptyList()
        val html = response.body?.string() ?: return emptyList()
        val results = mutableListOf<SearchResult>()
        val itemRe = Regex("""<li class="res-list">([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
        val aRe = Regex("""<h3[^>]*>[\s\S]*?<a[^>]+href="([^"]+)"[^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
        val snipRe = Regex("""<span class="res-list-summary"[^>]*>([\s\S]*?)</span>""", RegexOption.IGNORE_CASE)

        for (match in itemRe.findAll(html)) {
            if (results.size >= count) break
            val block = match.groupValues[1]
            val aMatch = aRe.find(block) ?: continue
            val href = aMatch.groupValues[1]
            val title = aMatch.groupValues[2].replace(Regex("<[^>]+>"), "").trim()
            val snippet = snipRe.find(block)?.groupValues?.get(1)?.replace(Regex("<[^>]+>"), "")?.trim() ?: ""
            if (title.isNotEmpty()) {
                results.add(SearchResult(title = title, url = href, content = snippet.take(500)))
            }
        }
        return results
    } finally {
        response.close()
    }
}

// ─── Tavily ────────────────────────────────────────

private suspend fun searchTavily(query: String, count: Int, apiKey: String): List<SearchResult> {
    if (apiKey.isBlank()) return emptyList()
    val body = JsonObject().apply {
        addProperty("api_key", apiKey)
        addProperty("query", query)
        addProperty("max_results", count)
        addProperty("search_depth", "basic")
        addProperty("include_answer", false)
        addProperty("include_raw_content", false)
    }
    val request = Request.Builder()
        .url("https://api.tavily.com/search")
        .header("Content-Type", "application/json")
        .post(body.toString().toRequestBody(JSON))
        .build()

    val client = httpClient.newBuilder().readTimeout(15, TimeUnit.SECONDS).build()
    val response = client.newCall(request).execute()
    try {
        if (!response.isSuccessful) return emptyList()
        val respBody = response.body?.string() ?: return emptyList()
        val json = gson.fromJson(respBody, com.google.gson.JsonObject::class.java)
        val results = json.getAsJsonArray("results") ?: return emptyList()
        return results.take(count).mapNotNull { item ->
            try {
                val obj = item.asJsonObject
                SearchResult(
                    title = obj.get("title")?.asString ?: "",
                    url = obj.get("url")?.asString ?: "",
                    content = obj.get("content")?.asString ?: ""
                )
            } catch (_: Exception) { null }
        }
    } finally {
        response.close()
    }
}

// ─── DuckDuckGo ────────────────────────────────────

private suspend fun searchDuckDuckGo(query: String, count: Int): List<SearchResult> {
    val url = "https://api.duckduckgo.com/?q=${java.net.URLEncoder.encode(query, "UTF-8")}&format=json&no_redirect=1&no_html=1"
    val request = Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .get()
        .build()

    val client = httpClient.newBuilder().readTimeout(15, TimeUnit.SECONDS).build()
    val response = client.newCall(request).execute()
    try {
        if (!response.isSuccessful) return emptyList()
        val body = response.body?.string() ?: return emptyList()
        val json = gson.fromJson(body, com.google.gson.JsonObject::class.java)
        val results = mutableListOf<SearchResult>()

        json.get("AbstractURL")?.asString?.let { url ->
            val text = json.get("AbstractText")?.asString ?: ""
            if (url.isNotEmpty() && text.isNotEmpty()) {
                results.add(SearchResult(
                    title = json.get("Heading")?.asString ?: query,
                    url = url,
                    content = text
                ))
            }
        }

        json.getAsJsonArray("RelatedTopics")?.forEach { topic ->
            if (results.size >= count) return@forEach
            val obj = topic.asJsonObject
            val firstUrl = obj.get("FirstURL")?.asString ?: ""
            val text = obj.get("Text")?.asString ?: ""
            if (firstUrl.isNotEmpty() && text.isNotEmpty()) {
                results.add(SearchResult(
                    title = text.split(" - ").firstOrNull()?.take(80) ?: "",
                    url = firstUrl,
                    content = text
                ))
            }
        }
        return results.take(count)
    } finally {
        response.close()
    }
}

suspend fun generateTitle(
    baseUrl: String,
    apiKey: String,
    model: String,
    userMessage: String,
    aiResponse: String
): String = withContext(Dispatchers.IO) {
    try {
        val systemPrompt = "你是一个对话标题生成器。根据用户的第一条消息和AI的回复，生成一个简短的对话标题。标题不超过20个字，直接输出标题内容，不要引号、不要多余的解释。"
        val userPrompt = "用户问：$userMessage\n\nAI回答：$aiResponse\n\n对话标题："

        val json = JsonObject().apply {
            addProperty("model", model)
            add("messages", gson.toJsonTree(listOf(
                mapOf("role" to "system", "content" to systemPrompt),
                mapOf("role" to "user", "content" to userPrompt)
            )))
            addProperty("stream", false)
            addProperty("temperature", 0.3f)
            addProperty("max_tokens", 50)
        }

        val requestBody = json.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(chatCompletionsUrl(baseUrl))
            .header("Authorization", "Bearer $apiKey")
            .post(requestBody)
            .build()

        val client = httpClient.newBuilder()
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        val response = client.newCall(request).execute()
        try {
            if (!response.isSuccessful) return@withContext ""

            val body = response.body?.string() ?: return@withContext ""
            val respJson = gson.fromJson(body, JsonObject::class.java)
            respJson
                .getAsJsonArray("choices")
                ?.get(0)?.asJsonObject
                ?.getAsJsonObject("message")
                ?.get("content")?.asString
                ?.trim()
                ?.replace(Regex("[\"「」]"), "")
                ?.take(20)
                ?: ""
        } finally {
            response.close()
        }
    } catch (_: Exception) {
        ""
    }
}

// ─── 网页抓取（HTML → Markdown）────────────────────

/**
 * 单次非流式补全，返回纯文本内容（失败返回空串）。
 * 供记忆自动提炼等后台轻量任务复用；短超时，不抛异常。
 */
suspend fun chatOnce(
    baseUrl: String,
    apiKey: String,
    model: String,
    systemPrompt: String,
    userPrompt: String,
    temperature: Float = 0.2f,
    maxTokens: Int = 400
): String = withContext(Dispatchers.IO) {
    try {
        val msgs = mutableListOf<Map<String, Any>>()
        if (systemPrompt.isNotBlank()) msgs.add(mapOf("role" to "system", "content" to systemPrompt))
        msgs.add(mapOf("role" to "user", "content" to userPrompt))
        val json = JsonObject().apply {
            addProperty("model", model)
            add("messages", gson.toJsonTree(msgs))
            addProperty("stream", false)
            addProperty("temperature", temperature)
            if (maxTokens > 0) addProperty("max_tokens", maxTokens)
        }
        val requestBody = json.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(chatCompletionsUrl(baseUrl))
            .header("Authorization", "Bearer $apiKey")
            .post(requestBody)
            .build()
        val client = httpClient.newBuilder().readTimeout(30, TimeUnit.SECONDS).build()
        val response = client.newCall(request).execute()
        try {
            if (!response.isSuccessful) return@withContext ""
            val body = response.body?.string() ?: return@withContext ""
            val respJson = gson.fromJson(body, JsonObject::class.java)
            respJson.getAsJsonArray("choices")?.get(0)?.asJsonObject
                ?.getAsJsonObject("message")?.get("content")
                ?.takeIf { !it.isJsonNull }?.asString?.trim() ?: ""
        } finally {
            response.close()
        }
    } catch (_: Exception) {
        ""
    }
}

data class FetchResult(val content: String, val success: Boolean, val error: String = "")

suspend fun fetchWebPage(url: String): FetchResult = withContext(Dispatchers.IO) {
    var response: okhttp3.Response? = null
    try {
        val client = httpClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .header("Connection", "keep-alive")
            .header("Upgrade-Insecure-Requests", "1")
            .header("Sec-Fetch-Dest", "document")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Sec-Fetch-Site", "none")
            .header("Cache-Control", "max-age=0")
            .get()
            .build()

        response = client.newCall(request).execute()
        if (!response!!.isSuccessful) {
            return@withContext FetchResult(
                "", false,
                "HTTP ${response!!.code} ${response!!.message}"
            )
        }

        val bodyStr = response!!.body?.string()
            ?: return@withContext FetchResult("", false, "响应体为空")
        val contentType = response!!.header("Content-Type", "") ?: ""
        response!!.close()
        response = null

        if (contentType.contains("json") || bodyStr.trimStart().startsWith("{")) {
            val jsonPreview = bodyStr.take(8000)
            return@withContext FetchResult("```json\n$jsonPreview\n```", true)
        }

        val doc = org.jsoup.Jsoup.parse(bodyStr, url)

        doc.select("script, style, nav, footer, header, aside, .advertisement, .ads, .sidebar").remove()

        val title = doc.title().ifBlank { "" }
        val sb = StringBuilder()
        if (title.isNotEmpty()) {
            sb.appendLine("# $title")
            sb.appendLine()
        }

        val selectors = listOf(
            "article", "main", "[role='main']",
            "div.content", "div.post-content", "div.entry-content",
            "div.article-body", "div.story-body", "#content",
            "body"
        )
        val contentEl = selectors.firstNotNullOfOrNull { doc.select(it).first() } ?: doc.body()

        contentEl.select("p, h1, h2, h3, h4, h5, h6, li, pre, blockquote, td, th, div, span, a").forEach { el ->
            val tag = el.tagName()
            val text = el.text().trim()
            if (text.isBlank()) return@forEach
            when (tag) {
                "h1" -> sb.appendLine("# $text").appendLine()
                "h2" -> sb.appendLine("## $text").appendLine()
                "h3" -> sb.appendLine("### $text").appendLine()
                "h4" -> sb.appendLine("#### $text").appendLine()
                "h5" -> sb.appendLine("##### $text").appendLine()
                "h6" -> sb.appendLine("###### $text").appendLine()
                "pre" -> sb.appendLine("```").appendLine(text).appendLine("```").appendLine()
                "blockquote" -> sb.appendLine("> $text").appendLine()
                "li" -> sb.appendLine("- $text")
                "p", "td", "th" -> sb.appendLine(text).appendLine()
                "div", "span" -> {
                    if (text.length > 10) {
                        sb.appendLine(text).appendLine()
                    }
                }
            }
        }

        var result = sb.toString().trim()

        if (result.isEmpty() || result.length < 50) {
            val fallbackText = doc.body()?.text()?.trim() ?: ""
            if (fallbackText.length > 20) {
                result = fallbackText
            }
        }

        if (result.isEmpty()) {
            return@withContext FetchResult("", false, "未提取到有效内容")
        }

        if (result.length > 12000) {
            result = result.take(12000) + "\n\n...(内容过长，已截断)"
        }

        FetchResult(result, true)
    } catch (e: java.net.UnknownHostException) {
        FetchResult("", false, "DNS 解析失败，请检查网络或网址")
    } catch (e: java.net.SocketTimeoutException) {
        FetchResult("", false, "连接超时，网页响应过慢")
    } catch (e: Exception) {
        FetchResult("", false, "抓取异常: ${e.javaClass.simpleName}")
    } finally {
        try { response?.close() } catch (_: Exception) {}
    }
}

suspend fun generateQuestions(
    baseUrl: String,
    apiKey: String,
    model: String,
    aiResponse: String,
    previousUserMessage: String = "",
    conversationMessages: List<ChatMessage> = emptyList(),
    conversationSystemPrompt: String = ""
): List<String> = withContext(Dispatchers.IO) {
    try {
        val genSystemPrompt = """你是一个对话助手。根据完整的对话历史，生成3个用户可能接下来想说或想问的内容。

要求：
- 不局限于问句，可以是请求、确认、追问、补充说明等任何自然的对话延续
- 贴合对话上下文和用户意图
- 语气自然，像真人对话
- 每行一个，不要编号，不要任何其他内容"""

        // 构建消息列表：包含完整的会话上下文
        val apiMessages = mutableListOf<Map<String, String>>()
        if (conversationSystemPrompt.isNotBlank()) {
            apiMessages.add(mapOf("role" to "system", "content" to conversationSystemPrompt))
        }
        // 添加历史消息（跳过 search/link/status 等非对话消息）
        for (msg in conversationMessages) {
            if (msg.role == "user" || msg.role == "assistant") {
                apiMessages.add(mapOf("role" to msg.role, "content" to msg.content))
            }
        }
        // 添加生成指令
        apiMessages.add(mapOf("role" to "system", "content" to genSystemPrompt))
        apiMessages.add(mapOf("role" to "user", "content" to "基于以上对话，生成3个回复建议："))

        val json = JsonObject().apply {
            addProperty("model", model)
            add("messages", gson.toJsonTree(apiMessages))
            addProperty("stream", false)
            addProperty("temperature", 0.7f)
            addProperty("max_tokens", 300)
        }

        val requestBody = json.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(chatCompletionsUrl(baseUrl))
            .header("Authorization", "Bearer $apiKey")
            .post(requestBody)
            .build()

        val client = httpClient.newBuilder()
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        val response = client.newCall(request).execute()
        try {
            if (!response.isSuccessful) return@withContext emptyList()

            val body = response.body?.string() ?: return@withContext emptyList()
            val respJson = gson.fromJson(body, JsonObject::class.java)
            val content = respJson
                .getAsJsonArray("choices")
                ?.get(0)?.asJsonObject
                ?.getAsJsonObject("message")
                ?.get("content")?.asString
                ?: return@withContext emptyList()

            content.lines()
                .map { it.trim().replace(Regex("^[0-9]+[.、)）]\\s*"), "").trim() }
                .filter { it.isNotEmpty() }
                .take(3)
        } finally {
            response.close()
        }
    } catch (_: Exception) {
        emptyList()
    }
}
