package com.example.myapp

/**
 * 内置 API 提供商模板库。
 *
 * 均采用 OpenAI 兼容端点（大多数厂商官方提供 /v1 兼容接口），
 * 因此可直接被现有 [streamChat] 复用，无需额外协议适配即可流式对话。
 * “自定义（空白）” 用于手动填写任意兼容服务。
 */
data class ProviderTemplate(
    val name: String,
    val baseUrl: String,
    val models: List<String>,
    val needsKey: Boolean = true,
    val note: String = ""
)

val providerTemplates: List<ProviderTemplate> = listOf(
    ProviderTemplate(
        "OpenAI", "https://api.openai.com/v1",
        listOf("gpt-4o", "gpt-4o-mini", "gpt-4-turbo", "o1", "o1-mini")
    ),
    ProviderTemplate(
        "DeepSeek", "https://api.deepseek.com",
        listOf("deepseek-chat", "deepseek-reasoner")
    ),
    ProviderTemplate(
        "Anthropic Claude", "https://api.anthropic.com/v1",
        listOf("claude-3-5-sonnet-20241022", "claude-3-5-haiku-20241022", "claude-3-opus-20240229"),
        note = "需 OpenAI 兼容网关或代理"
    ),
    ProviderTemplate(
        "Google Gemini", "https://generativelanguage.googleapis.com/v1beta/openai",
        listOf("gemini-2.0-flash", "gemini-1.5-pro", "gemini-1.5-flash")
    ),
    ProviderTemplate(
        "Moonshot (Kimi)", "https://api.moonshot.cn/v1",
        listOf("moonshot-v1-8k", "moonshot-v1-32k", "moonshot-v1-128k")
    ),
    ProviderTemplate(
        "智谱 GLM", "https://open.bigmodel.cn/api/paas/v4",
        listOf("glm-4-plus", "glm-4-flash", "glm-4-air")
    ),
    ProviderTemplate(
        "阿里通义 Qwen", "https://dashscope.aliyuncs.com/compatible-mode/v1",
        listOf("qwen-max", "qwen-plus", "qwen-turbo")
    ),
    ProviderTemplate(
        "SiliconFlow", "https://api.siliconflow.cn/v1",
        listOf("deepseek-ai/DeepSeek-V3", "Qwen/Qwen2.5-72B-Instruct")
    ),
    ProviderTemplate(
        "OpenRouter", "https://openrouter.ai/api/v1",
        listOf("openai/gpt-4o", "anthropic/claude-3.5-sonnet", "google/gemini-2.0-flash-exp")
    ),
    ProviderTemplate(
        "Groq", "https://api.groq.com/openai/v1",
        listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant", "mixtral-8x7b-32768")
    ),
    ProviderTemplate(
        "xAI Grok", "https://api.x.ai/v1",
        listOf("grok-2-latest", "grok-2-vision-latest")
    ),
    ProviderTemplate(
        "火山方舟 (豆包)", "https://ark.cn-beijing.volces.com/api/v3",
        listOf("doubao-pro-32k", "doubao-lite-32k")
    ),
    ProviderTemplate(
        "自定义（空白）", "", emptyList()
    )
)
