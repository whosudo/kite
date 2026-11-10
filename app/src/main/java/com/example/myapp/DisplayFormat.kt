package com.example.myapp

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ═══════════════════ 人类可读的紧凑标签 ═══════════════════
//
// 这一类函数的产出直接出现在界面上，而"格式"本身就是产品决定：
// 同一串时间戳在侧边栏显示 "3天前"、在密钥页显示 "3 分钟前"，
// 同一个上下文窗口在一处显示 "1M"、在另一处显示 "1.4M"——
// 用户看到的就是不一致。收口到一处，让这些选择变成显式的、可测的。

/**
 * 相对时间："刚刚 / N分钟前 / N小时前 / N天前 / N周前"。
 *
 * 历史上项目里有**两份**相对时间实现，且互不一致：
 * - `ui/chat/SessionSidebar.kt` 的 `formatTimeAgo`：无空格、有"周"档、**无未来处理**
 * - `ui/settings/ProviderSettings.kt` 的 `relativeTime`：**有空格**、无"周"档、有未来处理
 *
 * 合并时逐项定了取舍（都是显式决定，不再各自演化）：
 * 1. **不加空格**（"3天前" 而非 "3 天前"）——中文排版惯例，且与侧边栏一致；
 * 2. **保留"周"档**——超过 7 天显示 "2周前" 比 "14天前" 更紧凑，取信息量更大的那份；
 * 3. **保留未来分支**——时钟偏移/服务端时间略快时，2 小时后的时间戳应显示 "稍后"
 *    而不是落入 "刚刚"（旧 `formatTimeAgo` 在 `diff < 0` 时会走到 "刚刚"，属偶然行为）。
 *
 * @param ts  时间戳（毫秒）
 * @param now 当前时间（毫秒），可注入以便测试
 */
fun formatTimeAgo(ts: Long, now: Long = System.currentTimeMillis()): String {
    val diff = now - ts
    if (diff < 0) {
        val ahead = -diff
        return when {
            ahead < 60_000 -> "稍后"
            ahead < 3_600_000 -> "${ahead / 60_000}分钟后"
            else -> "${ahead / 3_600_000}小时后"
        }
    }
    return when {
        diff < 60_000 -> "刚刚"
        diff < 3_600_000 -> "${diff / 60_000}分钟前"
        diff < 86_400_000 -> "${diff / 3_600_000}小时前"
        diff < 604_800_000 -> "${diff / 86_400_000}天前"
        else -> "${diff / 604_800_000}周前"
    }
}

/**
 * 绝对时间："MM-dd HH:mm"（ agent 工具的会话列表用）。
 *
 * 从 `agent/SessionTools.kt` 的私有 `fmtTime` 原样搬来，行为不变；
 * 只是把它和相对时间放到一处，避免"时间格式散在各处各自演化"。
 *
 * @param locale 显式传入以便测试确定性（生产环境用默认值）
 */
fun formatAbsoluteTime(ts: Long, locale: Locale = Locale.getDefault()): String =
    SimpleDateFormat("MM-dd HH:mm", locale).format(Date(ts))

/**
 * 上下文窗口的紧凑标签：1024 进制，>=1M 显示 "1.4M"，否则显示 "125K"；0 表示未知返回空串。
 *
 * 历史上项目里有**两份**，且**舍入不同**：
 * - `Models.kt` 的 `compactContextLabel`：整数除法（截断）——150 万显示成 "1M"
 * - `ProviderSettings.kt` 的 `formatContextWindow`：浮点除法——150 万显示成 "1.4M"
 *
 * 同一个数字在两处显示不同，且截断会丢信息（1.9M → "1M"）。
 * 合并时**保留更精确的那套**（浮点 + 四舍五入），整数除法的实现删除。
 *
 * 兼容性：128000 / 1024 = 125.0 整除，两套实现都给 "125K"，
 * 因此 `ModelToolsTest` 里既有的 "125K" 断言不受影响。
 */
fun compactContextLabel(tokens: Int): String {
    if (tokens <= 0) return ""
    val oneM = 1024 * 1024
    // locale 显式传 ROOT：这是单位标签（"1.4M" / "125K"），小数点不该随地区变成逗号。
    // 原 ProviderSettings 里的实现用隐式默认 locale，被 detekt 的 ImplicitDefaultLocale
    // 记在 baseline 里；搬到本文件后失去 baseline 覆盖，于是就地修正而非刷新 baseline。
    return if (tokens >= oneM) {
        val m = tokens.toDouble() / oneM
        if (m % 1.0 == 0.0) "${m.toInt()}M" else String.format(Locale.ROOT, "%.1fM", m)
    } else {
        val k = tokens.toDouble() / 1024
        if (k % 1.0 == 0.0) "${k.toInt()}K" else String.format(Locale.ROOT, "%.0fK", k)
    }
}

/**
 * 预设名显示档位：[presetNameMaxChars] 的取值语义。
 *
 * 用单个 Int 表达三种状态（不显示 / 截断 N 字 / 全部），
 * 而不是「开关 + 字数」两个字段——后者会弄出「开关关了但字数还是 3」这种不一致组合。
 */
const val PRESET_NAME_HIDE = 0

/** 显示全部，不截断。 */
const val PRESET_NAME_FULL = -1

/**
 * 按配置渲染预设名。
 *
 * @param maxChars [PRESET_NAME_HIDE] 返回空串（调用方据此不渲染）；
 *                 [PRESET_NAME_FULL] 或大于等于名字长度时原样返回；
 *                 其余按字符数截断并补省略号
 * @return 空串表示「不显示」
 */
fun presetNameForDisplay(name: String, maxChars: Int): String = when {
    maxChars == PRESET_NAME_HIDE -> ""
    maxChars == PRESET_NAME_FULL -> name.trim()
    else -> ellipsizeLabel(name, maxChars)
}

/**
 * 把任意标签截到最多 [maxChars] 个字符，超出补省略号。
 *
 * 专门给顶栏的预设名称胶囊用：名字一长（如「代码审查专家」6 字、
 * 「资深后端架构评审」8 字）就会把同一 `FlowRow` 里的「思考X」「模型名」
 * 整体挤到下一行或直接溢出。固定宽度比固定字数更不可控——不同字符宽度不一，
 * 中英文混排时视觉长度差很大，所以按**字符数**收敛，结果可预测、可单测。
 *
 * 按 code point 而非 `Char` 计数，避免把 emoji（代理对）截成半个字符。
 * 空白会先 trim，否则「 长名字 」截完看着像多了省略号。
 *
 * @param maxChars 最多保留的字符数；`<= 0` 时直接返回空串
 */
fun ellipsizeLabel(text: String, maxChars: Int = 4): String {
    if (maxChars <= 0) return ""
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return ""
    // 逐 code point 计数：emoji / 生僻字是代理对，按 Char 数会把它们切成乱码
    val end = trimmed.offsetByCodePoints(0, minOf(maxChars, trimmed.codePointCount(0, trimmed.length)))
    return if (end >= trimmed.length) trimmed else trimmed.substring(0, end) + "…"
}
