package com.example.myapp

import com.google.gson.JsonObject

// ═══════════════════ 思考参数（供应商方言） ═══════════════════
//
// 「思考模式关闭却仍在思考」的根因不是 UI 隐藏了思考内容，而是**请求里从没下发过关闭信号**：
// 旧实现只在开启时加 `enable_thinking: true`，关闭时什么都不发，于是服务端用它的默认值。
// 而 DeepSeek V4 / Qwen3.5 / GLM-4.6+ 的默认值都是「思考开启」——用户看到的就是
// 「关了还在想，只是不显示」。
//
// 各家关闭思考的参数名并不统一（见下），猜错时服务端通常**静默忽略**而不是报错，
// 所以这里既做自动识别，也允许用户在供应商设置里手动指定方言。
//
// 官方依据：
// - DeepSeek   https://api-docs.deepseek.com/guides/thinking_mode
//              OpenAI 格式 {"thinking":{"type":"enabled|disabled"}} + {"reasoning_effort":"low|high|max"}
//              Anthropic 格式 {"reasoning":{"effort":"none|low|high|max"}}（none 即关闭）
// - 阿里百炼    https://help.aliyun.com/zh/model-studio/deep-thinking
//              {"enable_thinking": true|false} + {"thinking_budget": N}
// - OpenAI     {"reasoning_effort": "minimal|low|medium|high"}（GPT-5 系列支持 none）
// - Anthropic  {"thinking":{"type":"enabled","budget_tokens":N}} / {"type":"disabled"}
//
// 本文件**不碰 Android API**，因此可以被 JVM 单测直接覆盖（见 ThinkingParamsTest）。

/** 思考参数的「方言」。AUTO 时按服务商地址与模型名推断。 */
enum class ThinkingStyle(val label: String, val hint: String) {
    AUTO("自动识别", "按服务商地址与模型名推断，绝大多数情况选这个"),
    ENABLE_THINKING("enable_thinking", "通义千问 / 百炼 / vLLM 等 OpenAI 兼容实现"),
    DEEPSEEK("thinking.type", "DeepSeek V3.2 / V4 官方接口"),
    GLM("thinking.type", "智谱 GLM 官方接口"),
    KIMI("thinking.type", "Moonshot Kimi K2"),
    REASONING_EFFORT("reasoning_effort", "OpenAI o 系列 / GPT-5"),
    NONE("不发送", "服务商不接受任何思考参数，保持其默认行为")
}

/** 一次请求要合并进 body 的思考字段，以及 max_tokens 的建议下限。 */
data class ThinkingRequest(
    val fields: Map<String, Any> = emptyMap(),
    /**
     * 建议的 max_tokens 下限。Anthropic 要求 `budget_tokens < max_tokens`，
     * 否则请求会被直接拒绝；调用方应取 `max(maxTokens, minMaxTokens)`。
     */
    val minMaxTokens: Int = 0
)

private const val BUDGET_LOW = 1024
private const val BUDGET_MEDIUM = 4096
private const val BUDGET_HIGH = 16384

/**
 * 「最高」档的预算。
 *
 * 比 HIGH 再翻一倍：留给多步推理/长链工具规划。
 * 注意调用方会取 `max(budget + 1024, 用户设的 max_tokens)`，
 * 所以这里只负责表达「想要多少思考预算」，不负责保证能塞下。
 */
private const val BUDGET_MAX = 32768

/** 档位 → 预算 token。 */
fun thinkingBudget(mode: ThinkingMode): Int = when (mode) {
    ThinkingMode.OFF -> 0
    ThinkingMode.LOW -> BUDGET_LOW
    ThinkingMode.MEDIUM -> BUDGET_MEDIUM
    ThinkingMode.HIGH -> BUDGET_HIGH
    ThinkingMode.MAX -> BUDGET_MAX
}

/** 档位 → `reasoning_effort` 字符串。 */
fun thinkingEffort(mode: ThinkingMode): String = when (mode) {
    ThinkingMode.OFF -> "none"
    ThinkingMode.LOW -> "low"
    ThinkingMode.MEDIUM -> "medium"
    ThinkingMode.HIGH -> "high"
    // OpenAI 系目前只到 high；「最高」对它们退化为 high，
    // 但预算（thinking_budget 方言）仍按 BUDGET_MAX 下发，不吃亏。
    ThinkingMode.MAX -> "high"
}

/**
 * 把 AUTO 解析成具体方言。
 *
 * 判定顺序：**地址优先于模型名**。同一个模型在不同中转站上的方言可能不同
 * （例如 `deepseek-v4-flash` 走官方是 `thinking.type`，走百炼是 `enable_thinking`），
 * 地址是更可靠的信号。
 */
fun resolveThinkingStyle(style: ThinkingStyle, baseUrl: String, model: String): ThinkingStyle {
    if (style != ThinkingStyle.AUTO) return style
    return styleByUrl(baseUrl.lowercase()) ?: styleByModel(model.lowercase())
}

/** 按服务商地址判定；判不出返回 null，交给模型名兜底。 */
private fun styleByUrl(url: String): ThinkingStyle? = when {
    url.contains("deepseek") -> ThinkingStyle.DEEPSEEK
    url.contains("bigmodel") || url.contains("zhipu") -> ThinkingStyle.GLM
    url.contains("moonshot") -> ThinkingStyle.KIMI
    url.contains("dashscope") || url.contains("aliyuncs") -> ThinkingStyle.ENABLE_THINKING
    url.contains("openai.com") || url.contains("azure") -> ThinkingStyle.REASONING_EFFORT
    else -> null
}

/** 按模型名判定。兜底选 enable_thinking：国内 OpenAI 兼容实现里它最常见。 */
private fun styleByModel(m: String): ThinkingStyle = when {
    m.startsWith("deepseek") -> ThinkingStyle.DEEPSEEK
    m.startsWith("glm") -> ThinkingStyle.GLM
    m.startsWith("kimi") || m.startsWith("moonshot") -> ThinkingStyle.KIMI
    m.startsWith("qwen") || m.startsWith("qwq") -> ThinkingStyle.ENABLE_THINKING
    m.startsWith("gpt-5") || m.startsWith("o1") || m.startsWith("o3") ||
        m.startsWith("o4") -> ThinkingStyle.REASONING_EFFORT
    else -> ThinkingStyle.ENABLE_THINKING
}

private fun thinkingObject(type: String, budget: Int = 0): Map<String, Any> {
    val o = JsonObject()
    o.addProperty("type", type)
    if (budget > 0) o.addProperty("budget_tokens", budget)
    return mapOf("thinking" to o)
}

private fun reasoningObject(effort: String): Map<String, Any> {
    val o = JsonObject()
    o.addProperty("effort", effort)
    return mapOf("reasoning" to o)
}

/**
 * 生成一次请求的思考字段。
 *
 * @param protocol 线协议。Anthropic / Responses 有各自固定的形状，不看 [style]。
 * @param style    供应商方言（AUTO 会先解析）
 * @param baseUrl  供应商 baseUrl（用于 AUTO 判定）
 * @param model    模型 id（用于 AUTO 判定）
 * @param mode     用户选择的思考档位
 */
fun thinkingRequest(
    protocol: ApiProtocol,
    style: ThinkingStyle,
    baseUrl: String,
    model: String,
    mode: ThinkingMode
): ThinkingRequest =
    if (mode == ThinkingMode.OFF) disabledThinking(protocol, style, baseUrl, model)
    else enabledThinking(protocol, style, baseUrl, model, mode)

/** 关闭档：**必须显式下发关闭**。不发就等于用服务端默认值，而主流新模型默认是开启的。 */
private fun disabledThinking(
    protocol: ApiProtocol,
    style: ThinkingStyle,
    baseUrl: String,
    model: String
): ThinkingRequest = ThinkingRequest(
    when (protocol) {
        ApiProtocol.ANTHROPIC_MESSAGES -> thinkingObject("disabled")
        ApiProtocol.OPENAI_RESPONSES -> reasoningObject("none")
        ApiProtocol.CHAT_COMPLETIONS -> when (resolveThinkingStyle(style, baseUrl, model)) {
            ThinkingStyle.DEEPSEEK,
            ThinkingStyle.GLM,
            ThinkingStyle.KIMI -> thinkingObject("disabled")
            ThinkingStyle.REASONING_EFFORT -> mapOf("reasoning_effort" to "none")
            ThinkingStyle.NONE -> emptyMap()
            else -> mapOf("enable_thinking" to false)
        }
    }
)

/** 开启档：把档位映射成各家的强度参数。 */
private fun enabledThinking(
    protocol: ApiProtocol,
    style: ThinkingStyle,
    baseUrl: String,
    model: String,
    mode: ThinkingMode
): ThinkingRequest = when (protocol) {
    ApiProtocol.ANTHROPIC_MESSAGES -> {
        val budget = thinkingBudget(mode)
        ThinkingRequest(
            fields = thinkingObject("enabled", budget),
            // 必须给回答留出空间，否则 budget 吃满 max_tokens 会拿到空回复
            minMaxTokens = budget + 1024
        )
    }
    ApiProtocol.OPENAI_RESPONSES -> ThinkingRequest(reasoningObject(thinkingEffort(mode)))
    ApiProtocol.CHAT_COMPLETIONS -> when (resolveThinkingStyle(style, baseUrl, model)) {
        ThinkingStyle.DEEPSEEK -> ThinkingRequest(
            // DeepSeek 官方：thinking 是开关，reasoning_effort 是深度
            thinkingObject("enabled") + mapOf("reasoning_effort" to thinkingEffort(mode))
        )
        ThinkingStyle.GLM, ThinkingStyle.KIMI ->
            // GLM / Kimi 只支持开关，不支持分级
            ThinkingRequest(thinkingObject("enabled"))
        ThinkingStyle.REASONING_EFFORT ->
            ThinkingRequest(mapOf("reasoning_effort" to thinkingEffort(mode)))
        ThinkingStyle.NONE -> ThinkingRequest()
        else -> ThinkingRequest(
            mapOf(
                "enable_thinking" to true,
                "thinking_budget" to thinkingBudget(mode)
            )
        )
    }
}

/** 把思考字段写进请求体。布尔/数字/字符串直接写，对象走 JsonObject。 */
fun JsonObject.applyThinking(req: ThinkingRequest) {
    for ((key, value) in req.fields) {
        when (value) {
            is Boolean -> addProperty(key, value)
            is Number -> addProperty(key, value)
            is String -> addProperty(key, value)
            is JsonObject -> add(key, value)
            else -> add(key, gson.toJsonTree(value))
        }
    }
}

/**
 * 该方言是否**无法真正关闭**思考（只思考模型）。
 *
 * Kimi K2 / `*-thinking` / `deepseek-reasoner` 这类模型没有关闭开关。
 * UI 据此把「仍在思考」解释给用户，而不是假装关闭成功。
 */
fun cannotDisableThinking(model: String): Boolean {
    val m = model.lowercase()
    return m.contains("thinking") || m.contains("reasoner") || m.startsWith("qwq")
}
