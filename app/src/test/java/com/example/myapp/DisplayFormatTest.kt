package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * 人类可读紧凑标签的回归。
 *
 * 这些函数的产出直接出现在界面上，而"格式"本身就是产品决定。
 * 历史上同一串时间戳在侧边栏显示 "3天前"、在密钥页显示 "3 分钟前"，
 * 同一个 150 万的上下文窗口在一处显示 "1M"、另一处显示 "1.4M"。
 * 合并后把逐项取舍钉在这里，避免再各自演化。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class DisplayFormatTest {

    private val now = 1_700_000_000_000L

    // ── formatTimeAgo：合并时定下的取舍 ──

    @Test
    fun timeAgo_usesNoSpace() {
        // 取舍 1：不加空格（"3天前" 而非 "3 天前"）
        assertEquals("3分钟前", formatTimeAgo(now - 3 * 60_000, now))
        assertEquals("2小时前", formatTimeAgo(now - 2 * 3_600_000, now))
        assertEquals("5天前", formatTimeAgo(now - 5 * 86_400_000, now))
    }

    @Test
    fun timeAgo_underOneMinute_isJustNow() {
        assertEquals("刚刚", formatTimeAgo(now - 59_999, now))
        assertEquals("刚刚", formatTimeAgo(now, now))
    }

    @Test
    fun timeAgo_keepsWeekTier() {
        // 取舍 2：保留"周"档（比 "14天前" 更紧凑）
        assertEquals("1周前", formatTimeAgo(now - 7 * 86_400_000, now))
        assertEquals("3周前", formatTimeAgo(now - 21 * 86_400_000, now))
    }

    @Test
    fun timeAgo_boundaries_areExclusive() {
        // 每个档位的上界都属于下一档（原两份实现的边界一致，合并后不变）
        assertEquals("59分钟前", formatTimeAgo(now - 59 * 60_000, now))
        assertEquals("1小时前", formatTimeAgo(now - 60 * 60_000, now))
        assertEquals("23小时前", formatTimeAgo(now - 23 * 3_600_000, now))
        assertEquals("1天前", formatTimeAgo(now - 24 * 3_600_000, now))
        assertEquals("6天前", formatTimeAgo(now - 6 * 86_400_000, now))
        assertEquals("1周前", formatTimeAgo(now - 7 * 86_400_000, now))
    }

    @Test
    fun timeAgo_future_showsAhead() {
        // 取舍 3：保留未来分支——密钥冷却 "5分钟后" 依赖它
        assertEquals("稍后", formatTimeAgo(now + 30_000, now))
        assertEquals("5分钟后", formatTimeAgo(now + 5 * 60_000, now))
        assertEquals("2小时后", formatTimeAgo(now + 2 * 3_600_000, now))
    }

    @Test
    fun timeAgo_future_beyondHours_stillHours() {
        // 未来只有"稍后/分钟后/小时后"三档，没有天/周（原 relativeTime 的语义）
        assertEquals("30小时后", formatTimeAgo(now + 30 * 3_600_000, now))
    }

    @Test
    fun timeAgo_defaultsToSystemClock() {
        // 不传 now 时用系统时钟：刚创建的时间戳应显示"刚刚"
        val justNow = System.currentTimeMillis()
        assertEquals("刚刚", formatTimeAgo(justNow))
    }

    @Test
    fun timeAgo_isPure() {
        val ts = now - 90_000
        assertEquals(formatTimeAgo(ts, now), formatTimeAgo(ts, now))
    }

    // ── compactContextLabel：保留更精确的浮点舍入 ──

    @Test
    fun contextLabel_zero_isEmpty() {
        assertEquals("", compactContextLabel(0))
        assertEquals("", compactContextLabel(-1))
    }

    @Test
    fun contextLabel_exactKilo_showsNoDecimal() {
        assertEquals("125K", compactContextLabel(128_000))
        assertEquals("1K", compactContextLabel(1024))
        assertEquals("32K", compactContextLabel(32_768))
    }

    @Test
    fun contextLabel_inexactKilo_rounds() {
        // 130000/1024 = 126.95 → "127K"（四舍五入，而非截断成 126K）
        assertEquals("127K", compactContextLabel(130_000))
    }

    @Test
    fun contextLabel_exactMega_showsNoDecimal() {
        assertEquals("1M", compactContextLabel(1_048_576))
        assertEquals("2M", compactContextLabel(2_097_152))
    }

    @Test
    fun contextLabel_inexactMega_showsOneDecimal() {
        // 关键：150 万在旧整数除法实现里显示成 "1M"（截断丢信息），现在显示 "1.4M"
        assertEquals("1.4M", compactContextLabel(1_500_000))
        // 1.9M 不再被截断成 "1M"
        assertEquals("1.9M", compactContextLabel(1_990_000))
    }

    @Test
    fun contextLabel_smallValues() {
        // 不足 1K 时浮点除法四舍五入可能得 0K 或 1K；这里只要求不崩且非空
        val label = compactContextLabel(500)
        assertTrue("500 token 应产出非空标签", label.isNotEmpty())
    }

    @Test
    fun contextLabel_legacy125KStillHolds() {
        // ModelToolsTest 依赖 128000 → "125K"：两套实现在整除值时一致，合并不破坏它
        assertTrue(compactContextLabel(128_000).contains("125K"))
    }

    // ── formatAbsoluteTime：agent 会话列表用 ──

    @Test
    fun absoluteTime_matchesPattern() {
        // 用固定 locale 保证确定性（生产环境走 Locale.getDefault()）
        val s = formatAbsoluteTime(1_700_000_000_000L, Locale.US)
        assertTrue("应匹配 MM-dd HH:mm: $s", Regex("^\\d{2}-\\d{2} \\d{2}:\\d{2}$").matches(s))
    }

    @Test
    fun absoluteTime_isStableForSameInput() {
        val ts = 1_700_000_000_000L
        assertEquals(
            formatAbsoluteTime(ts, Locale.US),
            formatAbsoluteTime(ts, Locale.US)
        )
    }

    // ── ellipsizeLabel：顶栏胶囊按字符数收敛 ──

    @Test
    fun ellipsizeLabel_truncatesLongNameWithEllipsis() {
        // 用户提的例子：代码审查专家 → 代码审查…
        assertEquals("代码审查…", ellipsizeLabel("代码审查专家"))
        assertEquals("代码审查…", ellipsizeLabel("代码审查专家", maxChars = 4))
        // 恰好 4 字不截断（不该无缘故加省略号）
        assertEquals("代码审查", ellipsizeLabel("代码审查"))
        // 5 字才截
        assertEquals("代码审…", ellipsizeLabel("代码审查家", maxChars = 3))
    }

    @Test
    fun ellipsizeLabel_keepsShortNamesIntact() {
        assertEquals("角色", ellipsizeLabel("角色"))
        assertEquals("a", ellipsizeLabel("a"))
        assertEquals("", ellipsizeLabel(""))
        assertEquals("", ellipsizeLabel("   "))
        assertEquals("", ellipsizeLabel("代码", maxChars = 0))
        assertEquals("", ellipsizeLabel("代码", maxChars = -1))
    }

    @Test
    fun ellipsizeLabel_trimsWhitespaceFirst() {
        // 不 trim 的话「 长名字 」截完看着像多了一层空格
        assertEquals("代码审查…", ellipsizeLabel("  代码审查专家  "))
    }

    @Test
    fun ellipsizeLabel_countsCodePointsNotChars() {
        // emoji 是代理对：按 Char 截会切出半个字符（乱码）。按 code point 不会。
        val emoji = "😀😀😀😀😀"      // 5 个 emoji = 10 个 Char
        val out = ellipsizeLabel(emoji, maxChars = 4)
        assertEquals("4 个 emoji + 省略号", "😀😀😀😀…", out)
        assertEquals("保留的必须是完整 emoji", 4, out.removeSuffix("…").codePointCount(0, out.removeSuffix("…").length))
    }

    @Test
    fun ellipsizeLabel_englishAndMixedNames() {
        // 英文按字符数算，不按单词算：「Code Reviewer」前 4 个字符是 "Code"
        assertEquals("Code…", ellipsizeLabel("Code Reviewer"))
        assertEquals("Kotl…", ellipsizeLabel("Kotlin 助手"))
    }

    // ── presetNameForDisplay：档位语义（顶栏与侧边栏共用）──

    @Test
    fun presetName_hideReturnsEmpty() {
        // 0 = 不显示：调用方拿到空串就不渲染整个胶囊
        assertEquals("", presetNameForDisplay("代码审查专家", PRESET_NAME_HIDE))
        assertEquals("", presetNameForDisplay("", PRESET_NAME_HIDE))
    }

    @Test
    fun presetName_fullReturnsEverything() {
        // -1 = 全部：不截断
        val long = "一个非常非常长的角色预设名称用来测试全部显示"
        assertEquals(long, presetNameForDisplay(long, PRESET_NAME_FULL))
        assertEquals("短名", presetNameForDisplay("短名", PRESET_NAME_FULL))
        // 全部显示也要 trim（配置里留了空格不该带出来）
        assertEquals("代码审查专家", presetNameForDisplay("  代码审查专家  ", PRESET_NAME_FULL))
    }

    @Test
    fun presetName_truncatesToConfiguredLength() {
        assertEquals("代码审…", presetNameForDisplay("代码审查专家", 3))
        assertEquals("代码审查专…", presetNameForDisplay("代码审查专家", 5))
        assertEquals("代码审查专家", presetNameForDisplay("代码审查专家", 8))
        // 名字比限制短：不补省略号
        assertEquals("角色", presetNameForDisplay("角色", 5))
        // 默认档位 5 字：与 AppConfig 的默认值保持一致
        assertEquals("代码审查专…", presetNameForDisplay("代码审查专家", 5))
    }

    @Test
    fun presetName_emojiNotSplit() {
        // 按 code point 截，不会把 emoji 的代理对切成半个字符
        val out = presetNameForDisplay("😀😀😀😀😀😀", 3)
        assertEquals("😀😀😀…", out)
    }
}
