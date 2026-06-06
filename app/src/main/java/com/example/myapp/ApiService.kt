package com.example.myapp

import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

private val gson = Gson()
private val JSON = "application/json; charset=utf-8".toMediaType()

private val httpClient = OkHttpClient.Builder()
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(120, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .build()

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
    onChunk: (content: String, reasoning: String) -> Unit,
    onError: (String) -> Unit,
    prefs: android.content.SharedPreferences? = null
) = withContext(Dispatchers.IO) {
    var response: okhttp3.Response? = null
    var reader: java.io.BufferedReader? = null
    val requestUrl = "${baseUrl.trimEnd('/')}/v1/chat/completions"
    val msgCount = messages.size
    var reqSummary = "POST $requestUrl\nModel: $model\nMessages: $msgCount"
    try {
        val apiMessages = mutableListOf<Map<String, Any>>()
        if (systemPrompt.isNotBlank()) {
            apiMessages.add(mapOf("role" to "system", "content" to systemPrompt))
        }
        for (msg in messages) {
            if (msg.role != "system" && msg.role != "search" && msg.role != "link") {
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

        val body = JsonObject().apply {
            addProperty("model", model)
            add("messages", gson.toJsonTree(apiMessages))
            addProperty("stream", true)
            addProperty("temperature", temperature)
            if (topP < 1.0f) addProperty("top_p", String.format("%.2f", topP).toFloat())
            if (maxTokens > 0) addProperty("max_tokens", maxTokens)
            if (thinkingMode != ThinkingMode.OFF) {
                addProperty("enable_thinking", true)
            }
        }

        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(JSON))
            .build()

        reqSummary = "POST $requestUrl\nModel: $model\nMessages: $msgCount\nBody: ${body.toString()}"
        response = httpClient.newCall(request).execute()

        if (!response.isSuccessful) {
            val errorBody = response?.body?.string() ?: "Unknown error"
            val errMsg = "HTTP ${response!!.code}"
            prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "streamChat", request = reqSummary, response = "HTTP ${response!!.code}\n$errorBody", error = errMsg), it) }
            onError("API 错误 (${response!!.code}): $errorBody")
            return@withContext
        }

        val responseBody = response?.body ?: run {
            prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "streamChat", request = reqSummary, response = "", error = "响应体为空"), it) }
            onError("响应体为空")
            return@withContext
        }

        reader = responseBody.charStream().buffered()
        val respBuf = StringBuilder()
        var chunkCount = 0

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
                    val delta = chunk.choices?.firstOrNull()?.delta
                    val content = delta?.content ?: ""
                    val reasoning = delta?.reasoningContent ?: ""

                    if (content.isNotEmpty() || reasoning.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            onChunk(content, reasoning)
                        }
                    }
                } catch (_: kotlinx.coroutines.CancellationException) {
                    throw kotlinx.coroutines.CancellationException()
                } catch (_: Exception) {
                }
            }
        }
        val respPreview = respBuf.toString()
        prefs?.let { LogStore.add(LogEntry(level = "INFO", tag = "streamChat",
            request = reqSummary,
            response = "HTTP ${response?.code}\nChunks: $chunkCount\n$respPreview"), it) }
    } catch (_: kotlinx.coroutines.CancellationException) {
        throw kotlinx.coroutines.CancellationException()
    } catch (e: Exception) {
        val errMsg = "连接失败: ${e.message}"
        prefs?.let { LogStore.add(LogEntry(level = "ERROR", tag = "streamChat", request = reqSummary, response = "", error = errMsg), it) }
        onError(errMsg)
    } finally {
        try { reader?.close() } catch (_: Exception) {}
        try { response?.close() } catch (_: Exception) {}
    }
}

// ─── 获取可用模型列表 ────────────────────────────

suspend fun fetchModels(
    baseUrl: String,
    apiKey: String
): Result<List<String>> = withContext(Dispatchers.IO) {
    try {
        val request = Request.Builder()
            .url("${baseUrl.removeSuffix("/")}/v1/models")
            .header("Authorization", "Bearer $apiKey")
            .get()
            .build()

        val response = httpClient.newCall(request).execute()

        if (!response.isSuccessful) {
            val errorBody = response.body?.string() ?: "Unknown error"
            return@withContext Result.failure(Exception("API 错误 (${response.code}): $errorBody"))
        }

        val body = response.body?.string() ?: ""
        val modelsResponse = gson.fromJson(body, ModelsResponse::class.java)
        val models = modelsResponse.data?.map { it.id }?.sorted() ?: emptyList()

        response.close()
        Result.success(models)
    } catch (e: Exception) {
        Result.failure(Exception("获取模型失败: ${e.message}"))
    }
}

// ─── 测试模型连通性 ──────────────────────────────

suspend fun testModel(
    baseUrl: String,
    apiKey: String,
    model: String
): TestResult = withContext(Dispatchers.IO) {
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
            .url("${baseUrl.trimEnd('/')}/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(JSON))
            .build()

        val response = testClient.newCall(request).execute()
        try {
            if (response.isSuccessful) {
                TestResult(model, true, "可用")
            } else {
                val error = response.body?.string() ?: ""
                val msg = if (error.length > 80) error.take(80) + "..." else error
                TestResult(model, false, "错误 ${response.code}: $msg")
            }
        } finally {
            response.close()
        }
    } catch (e: java.net.SocketTimeoutException) {
        TestResult(model, false, "超时 (>10s)")
    } catch (e: Exception) {
        TestResult(model, false, e.message ?: "连接失败")
    }
}

// ─── 联网搜索（SearXNG）──────────────────────────

suspend fun searchWeb(
    query: String,
    config: SearchConfig
): List<SearchResult> = withContext(Dispatchers.IO) {
    try {
        val url = "${config.instanceUrl.trimEnd('/')}/search?" +
                "q=${java.net.URLEncoder.encode(query, "UTF-8")}" +
                "&format=json&pageno=1"

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()

        val client = httpClient.newBuilder()
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        val response = client.newCall(request).execute()
        try {
            if (!response.isSuccessful) return@withContext emptyList()

            val body = response.body?.string() ?: return@withContext emptyList()
            val json = gson.fromJson(body, com.google.gson.JsonObject::class.java)
            val results = json.getAsJsonArray("results") ?: return@withContext emptyList()

            results.take(config.resultCount.coerceAtLeast(1)).mapNotNull { item ->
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
    } catch (_: Exception) {
        emptyList()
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
            .url("${baseUrl.trimEnd('/')}/v1/chat/completions")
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
            .url("${baseUrl.trimEnd('/')}/v1/chat/completions")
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
