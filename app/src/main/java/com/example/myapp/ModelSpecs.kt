package com.example.myapp

/**
 * 内置常见大模型规格库。
 *
 * ─── 用途 ─────────────────────────────────────────────────────────────
 * 用户在服务商里手填一个模型 id（例如 `gpt-4o`、`claude-3-5-sonnet-20241022`、
 * `deepseek-chat`）之后，UI 调 [specFor] 把上下文窗口 / 最大输出 / 是否支持视觉 /
 * 是否推理模型自动填进去，省得每次翻文档。
 *
 * ─── 三条硬规则 ───────────────────────────────────────────────────────
 * 1. **匹配不到返回 null，绝不猜**。返回一个 `supportsVision = false` 的兜底值，
 *    会被上层读成"这个模型不支持图片"进而错误拦截图片输入，比"未知"更糟。
 *    [ModelMeta] 用 0 / false 表示未知，未知就不限制、不拦截。
 * 2. **表内顺序 = 优先级**：具体 id 必须排在它的一般形式之前（见 [SPEC_TABLE]）。
 *    例如 `gpt-4o-mini` 排在 `gpt-4o` 前、`gpt-4-turbo` 排在 `gpt-4` 前、
 *    `claude-3-5-*` 排在 `claude-3-*` 前。一旦倒过来，短模式就会把长 id 吃掉。
 * 3. **只登记有据可查的规格**，数值口径为"该模型发布时官方文档公布的值"
 *    （OpenAI / Anthropic / Google / DeepSeek / 阿里云百炼 / 智谱 / Moonshot /
 *    Meta / Mistral 的模型页）。查不到、或已退役到无法核对的，宁可不收录——
 *    不收录只是"未知"，写错就是"误判能力"。
 *
 * ─── 刻意没有收录的类别 ───────────────────────────────────────────────
 * - `glm-5*`、`kimi-k2.6` / `kimi-k2.7` / `kimi-k3`、`deepseek-v4*`、
 *   `minimax-m3`、`hy3`、`hy4-preview`：较新的中转站模型，没有可靠规格，返回 null。
 * - `grok-*`、`baichuan*`、`ernie*`、豆包等：输出上限未能核实，宁缺毋滥。
 * - 各厂商的新代际（如 `qwen3*`、`gpt-6*` 之外的未核实型号）同样返回 null。
 *   这些让服务商的 `GET /models` 接口或用户手填 `displayName` 来兜底（本文件按
 *   约定一律**不填** displayName）。
 */
fun specFor(modelId: String): ModelMeta? {
    if (modelId.isBlank()) return null
    // 顺序即优先级：返回第一个命中的模式。
    for ((pattern, meta) in SPEC_TABLE) {
        if (pattern.containsMatchIn(modelId)) return meta
    }
    return null
}

/** 内置规格库的完整条目数（供 UI 显示「已自动识别 N 个模型」之类提示）。 */
// 用 getter 而非 `= SPEC_TABLE.size`：Kotlin 顶层属性按文件顺序初始化，
// 而 SPEC_TABLE 声明在本行之后，直接初始化会报 "must be initialized"。
val modelSpecCount: Int get() = SPEC_TABLE.size

// ─────────────────────────────────────────────────────────────────────
// 内部实现（声明顺序：函数 → 常量 → 表，Kotlin 顶层属性按文件顺序初始化）
// ─────────────────────────────────────────────────────────────────────

/**
 * 把模型 id 的核心片段编译成"带边界"的正则。
 *
 * 直接用 `contains("o3")` 会误伤 `gpt-oss-120b` 这类 id；所以左侧要求
 * `^` 或非字母数字（`-` `_` `/` `.` 空格），右侧同一个字符类，并且用
 * `(?![\d.])` 挡住版本尾巴，避免 `o1` 命中 `o1.5`、`gemini-2.5` 命中 `gemini-2.5.1`。
 *
 * 于是 `gpt-4o-2024-08-06`、`anthropic/claude-3-5-sonnet`、`openai/gpt-4o:free`
 * 都能命中；大小写不敏感，`GLM-4.6` 与 `glm-4.6` 等价。
 *
 * @param core 形如 `gpt-4o` / `claude-3-5-sonnet` 的核心片段（内部 `.` 已转义）
 */
private fun m(core: String): Regex =
    Regex("(?:^|[^A-Za-z0-9])$core(?![A-Za-z0-9.])", RegexOption.IGNORE_CASE)

/** 构造规格：只填 4 个已知字段，displayName / enabled / pinned 一律留默认值。 */
private fun spec(
    contextWindow: Int,
    maxOutputTokens: Int,
    supportsVision: Boolean = false,
    supportsReasoning: Boolean = false
): ModelMeta = ModelMeta(
    contextWindow = contextWindow,
    maxOutputTokens = maxOutputTokens,
    supportsVision = supportsVision,
    supportsReasoning = supportsReasoning
)

// 高频规格的别名，避免同一串数字到处重复，也方便以后统一改。
private val CW128K_16K_VISION = spec(128_000, 16_384, supportsVision = true)
private val CW128K_8K = spec(128_000, 8_192)
private val CW128K_8K_VISION = spec(128_000, 8_192, supportsVision = true)
private val CW200K_64K_VISION = spec(200_000, 64_000, supportsVision = true, supportsReasoning = true)
private val CW1M_65K_VISION = spec(1_048_576, 65_536, supportsVision = true, supportsReasoning = true)

/**
 * 规格表：`模式 → 规格`，**顺序即优先级**。
 *
 * 同一厂商内部按"具体 → 一般"排列；跨厂商不冲突，分组顺序无所谓。
 * 新增条目时请插到对应厂商分组的正确位置，**不要图省事 append 到末尾**。
 */
private val SPEC_TABLE: List<Pair<Regex, ModelMeta>> = listOf(

    // ── OpenAI：o 系列推理模型 ─────────────────────────────────────────
    // o1-mini / o1-preview / o1-pro 必须排在裸 o1 之前，o3-mini 排在 o3 之前。
    m("o1-mini") to spec(128_000, 65_536, supportsReasoning = true),
    m("o1-preview") to spec(128_000, 32_768, supportsReasoning = true),
    m("o1-pro") to spec(200_000, 100_000, supportsReasoning = true),
    m("o1") to spec(200_000, 100_000, supportsVision = true, supportsReasoning = true),
    m("o3-mini") to spec(200_000, 100_000, supportsReasoning = true),
    m("o3-pro") to spec(200_000, 100_000, supportsVision = true, supportsReasoning = true),
    m("o3-deep-research") to spec(200_000, 100_000, supportsVision = true, supportsReasoning = true),
    m("o3") to spec(200_000, 100_000, supportsVision = true, supportsReasoning = true),
    m("o4-mini") to spec(200_000, 100_000, supportsVision = true, supportsReasoning = true),

    // ── OpenAI：GPT-5 系列（均带视觉；5.x 一律排在裸 gpt-5 之前）────────
    m("gpt-5-chat") to spec(128_000, 16_384, supportsVision = true, supportsReasoning = true),
    m("gpt-5-pro") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5-mini") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5-nano") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5-codex") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.1-chat") to spec(128_000, 16_384, supportsVision = true, supportsReasoning = true),
    m("gpt-5.1-codex-mini") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.1-codex-max") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.1-codex") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.1") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.2-chat") to spec(128_000, 16_384, supportsVision = true, supportsReasoning = true),
    m("gpt-5.2-codex") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.2-pro") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.2") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.3-codex") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.3-chat") to spec(128_000, 16_384, supportsVision = true, supportsReasoning = true),
    m("gpt-5.4-mini") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.4-nano") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.4-pro") to spec(1_050_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.4") to spec(1_050_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.5-pro") to spec(1_050_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.5") to spec(1_050_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.6-luna") to spec(1_050_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.6-terra") to spec(1_050_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-5.6-sol") to spec(1_050_000, 128_000, supportsVision = true, supportsReasoning = true),
    // 裸 gpt-5 必须排在上面所有 gpt-5.x 之后，否则会把 5.1 / 5.2 … 全吃掉。
    m("gpt-5") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-6.1-sol") to spec(1_050_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-6-astra") to spec(1_050_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-6-luna") to spec(1_050_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("gpt-6-sol") to spec(1_050_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("chat-latest") to spec(400_000, 128_000, supportsVision = true, supportsReasoning = true),

    // ── OpenAI：GPT-4.x / GPT-4o ────────────────────────────────────────
    m("chatgpt-4o-latest") to CW128K_16K_VISION,
    m("gpt-4o-mini") to CW128K_16K_VISION,
    m("gpt-4o") to CW128K_16K_VISION,
    m("gpt-4.1-nano") to spec(1_047_576, 32_768, supportsVision = true),
    m("gpt-4.1-mini") to spec(1_047_576, 32_768, supportsVision = true),
    m("gpt-4.1") to spec(1_047_576, 32_768, supportsVision = true),
    // gpt-4-turbo / gpt-4-32k 必须排在裸 gpt-4 之前。
    // 注意 gpt-4-turbo 是 128K 上下文但**只有 4K 输出**，与 gpt-4o 的 16K 不同。
    m("gpt-4-turbo") to spec(128_000, 4_096, supportsVision = true),
    m("gpt-4-32k") to spec(32_768, 8_192),
    m("gpt-4") to spec(8_192, 8_192),

    // ── Anthropic Claude 3 系（3.5 / 3.7 必须排在裸 claude-3 之前）──────
    m("claude-3-5-haiku") to CW200K_64K_VISION,
    m("claude-3-5-sonnet") to CW200K_64K_VISION,
    m("claude-3-7-sonnet") to CW200K_64K_VISION,
    m("claude-3-opus") to CW200K_64K_VISION,
    m("claude-3-haiku") to spec(200_000, 4_096, supportsVision = true),
    m("claude-3-sonnet") to spec(200_000, 4_096, supportsVision = true),

    // ── Anthropic Claude 4 系（4.5 / 4.6 必须排在裸 claude-*-4 之前）────
    m("claude-opus-4-6") to CW200K_64K_VISION,
    m("claude-opus-4-5") to CW200K_64K_VISION,
    m("claude-opus-4-1") to CW200K_64K_VISION,
    m("claude-opus-4") to CW200K_64K_VISION,
    m("claude-sonnet-4-6") to CW200K_64K_VISION,
    m("claude-sonnet-4-5") to CW200K_64K_VISION,
    m("claude-sonnet-4") to CW200K_64K_VISION,
    m("claude-haiku-4-5") to CW200K_64K_VISION,
    m("claude-haiku-4") to CW200K_64K_VISION,

    // ── Anthropic Claude 5 系（当前旗舰：1M 上下文 / 128K 输出）─────────
    m("claude-opus-5") to spec(1_000_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("claude-sonnet-5") to spec(1_000_000, 128_000, supportsVision = true, supportsReasoning = true),
    m("claude-fable-5") to spec(1_000_000, 128_000, supportsVision = true, supportsReasoning = true),

    // ── Google Gemini（2.5 必须排在 2.0 / 1.5 之前；全线支持图片）───────
    m("gemini-2.5-pro") to CW1M_65K_VISION,
    m("gemini-2.5-flash-lite") to CW1M_65K_VISION,
    m("gemini-2.5-flash") to CW1M_65K_VISION,
    m("gemini-2.0-flash") to spec(1_048_576, 8_192, supportsVision = true),
    m("gemini-1.5-pro") to spec(2_097_152, 8_192, supportsVision = true),
    m("gemini-1.5-flash") to spec(1_048_576, 8_192, supportsVision = true),

    // ── DeepSeek（v4* / v3.2 刻意不收录，见文件头）──────────────────────
    m("deepseek-reasoner") to spec(128_000, 65_536, supportsReasoning = true),
    m("deepseek-chat") to CW128K_8K,

    // ── 阿里通义千问 ───────────────────────────────────────────────────
    m("qwen-max") to CW128K_8K_VISION,
    m("qwen-plus") to CW128K_8K_VISION,
    m("qwen-turbo") to spec(131_072, 8_192),
    m("qwen2.5-vl") to spec(131_072, 8_192, supportsVision = true),
    m("qwen2.5-coder") to spec(131_072, 8_192),
    m("qwen2.5-math") to spec(4_096, 4_096),
    m("qwen2.5") to spec(131_072, 8_192),
    m("qwen-vl-max") to spec(131_072, 8_192, supportsVision = true),
    m("qwen-vl-plus") to spec(131_072, 8_192, supportsVision = true),
    // qwen3* 等新代际未核实，返回 null。

    // ── 智谱 GLM（glm-5.x 刻意不收录，见文件头）────────────────────────
    m("glm-4.6") to spec(200_000, 128_000, supportsReasoning = true),
    m("glm-4.5") to spec(131_072, 98_304, supportsReasoning = true),
    m("glm-4-plus") to spec(131_072, 4_096, supportsVision = true),
    m("glm-4-air") to spec(131_072, 4_096),
    m("glm-4-flash") to spec(131_072, 4_096),
    m("glm-4v") to spec(8_192, 1_024, supportsVision = true),

    // ── Moonshot Kimi ──────────────────────────────────────────────────
    m("moonshot-v1-128k") to spec(131_072, 4_096),
    m("moonshot-v1-32k") to spec(32_768, 4_096),
    m("moonshot-v1-8k") to spec(8_192, 4_096),
    // 右侧的 `(?![\d.])` 会挡住 kimi-k2.5 / kimi-k2.6 / kimi-k2.7，只留裸 kimi-k2。
    m("kimi-k2") to spec(131_072, 16_384),

    // ── Meta Llama ─────────────────────────────────────────────────────
    m("llama-3.3-70b") to spec(131_072, 8_192),
    m("llama-4-maverick") to spec(1_048_576, 8_192, supportsVision = true),
    m("llama-3.1-405b") to spec(131_072, 4_096),
    m("llama-3.1-70b") to spec(131_072, 4_096),
    m("llama-3.1-8b") to spec(131_072, 4_096),

    // ── Mistral（退役频繁，只留这几个有据可查的）───────────────────────
    m("mistral-large") to CW128K_8K,
    m("mistral-medium-3") to CW128K_8K_VISION,
    m("pixtral") to CW128K_8K_VISION,
    m("codestral") to spec(262_144, 4_096)
)
