package com.example.myapp

import com.google.gson.annotations.SerializedName

// ═══════════════════════ OpenAI 格式 ═══════════════════════

data class ModelsResponse(val data: List<ModelInfo>?)

/**
 * /models 返回的单个模型。
 * 除 id 外各家还会附带一些可选字段：显示名（display_name）与上下文窗口（字段名不统一，取常见的两种）。
 * 缺省即未知，调用方据此决定是否自动补全元数据。
 */
data class ModelInfo(
    val id: String,
    @SerializedName("display_name")
    val displayName: String? = null,
    @SerializedName("context_length")
    val contextLength: Int? = null,
    @SerializedName("max_context_length")
    val maxContextLength: Int? = null
) {
    /** 厂商自报的上下文窗口；都没有则为 null。 */
    val reportedContextWindow: Int? get() = contextLength ?: maxContextLength
}
data class StreamChunk(val choices: List<StreamChoice>?, val usage: Usage? = null)
data class StreamChoice(
    val delta: StreamDelta?,
    val message: StreamDelta?,
    @SerializedName("finish_reason")
    val finishReason: String? = null
)

data class Usage(
    @SerializedName("prompt_tokens")
    val promptTokens: Int = 0,
    @SerializedName("completion_tokens")
    val completionTokens: Int = 0,
    @SerializedName("total_tokens")
    val totalTokens: Int = 0
)

data class StreamDelta(
    val content: String?,
    @SerializedName("reasoning_content")
    val reasoningContent: String?,
    val toolCalls: List<ToolCall>?
)

data class ToolCall(
    val id: String = "",
    val type: String = "function",
    val function: ToolCallFunction?
)

data class ToolCallFunction(
    val name: String = "",
    val arguments: String = ""
)

data class ToolDefinition(
    val type: String = "function",
    val function: ToolFunctionDef
)

data class ToolFunctionDef(
    val name: String,
    val description: String,
    val parameters: Map<String, Any>
)

data class AgentStreamResult(
    val content: String = "",
    val toolCalls: List<ToolCall> = emptyList(),
    val error: String = "",
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val totalTokens: Int = 0,
    val finishReason: String = "",
    /** 失败时的 HTTP 状态码；**0 表示没拿到响应**（超时/网络异常）。用于密钥状态判定与轮换。 */
    val httpCode: Int = 0,
    /** 服务端 `Retry-After`（秒）。429 时优先采用它而不是自己算退避。 */
    val retryAfterSec: Int? = null
)

/** 底层流式补全的单轮原始结果（供 AgentEngine 使用；同时携带文本、思考、工具调用与用量）。 */
data class RawStreamResult(
    val content: String = "",
    val reasoning: String = "",
    val toolCalls: List<ToolCall> = emptyList(),
    val finishReason: String = "",
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val totalTokens: Int = 0,
    val error: String = "",
    /** 失败时的 HTTP 状态码；**0 表示没拿到响应**（超时/网络异常）。用于密钥状态判定与轮换。 */
    val httpCode: Int = 0,
    /** 服务端 `Retry-After`（秒）。429 时优先采用它而不是自己算退避。 */
    val retryAfterSec: Int? = null
)

data class TestResult(val model: String, val success: Boolean, val message: String, val latencyMs: Long = 0L)

// ═══════════════════════ 联网搜索 ═══════════════════════

data class SearchConfig(
    var enabled: Boolean = false,
    var engine: String = "searxng",
    var instanceUrl: String = "https://searx.be",
    var apiKey: String = "",
    var resultCount: Int = 10
)

enum class SearchEngine(val label: String, val needsKey: Boolean) {
    SEARXNG("SearXNG (免费自建)", false),
    BING("Bing (免费)", false),
    SOGOU("搜狗 (免费)", false),
    SO360("360搜索 (免费)", false),
    TAVILY("Tavily (付费)", true),
    DUCKDUCKGO("DuckDuckGo (免费)", false)
}

data class SearchResult(
    val title: String,
    val url: String,
    val content: String
)

// ═══════════════════════ 网页抓取规则 ═══════════════════════

data class WebFetchConfig(
    val enabled: Boolean = false,
    val rules: List<WebFetchRule> = emptyList()
)

data class WebFetchRule(
    val trigger: String = "",
    val urls: List<String> = emptyList()
)

data class AttachedFile(
    val name: String,
    val content: String,
    val uri: String,
    val type: String = "",
    val isImage: Boolean = false,
    val base64Data: String = "",
    val fileSize: Long = 0L
)
