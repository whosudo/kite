package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * `assembleSystemPrompt` 的回归。
 *
 * 这些规则原先在 `sendMessage()` 与 `regenerateLastResponse()` 里各抄了一遍，
 * 只能靠真机手验；现在抽成纯函数后可以在 JVM 上钉住拼接顺序与空值行为。
 */
class SystemPromptAssemblerTest {

    // 固定时间戳，保证断言确定（2024-01-06 是星期六）
    private val fixedNow = 1704499200000L
    private val zh = Locale.CHINESE

    private fun assemble(
        preset: String = "",
        time: Boolean = false,
        memory: String = ""
    ) = assembleSystemPrompt(
        presetPrompt = preset,
        includeSystemTime = time,
        memoryBlock = memory,
        nowMillis = fixedNow,
        timeLocale = zh,
        dayLocale = zh
    )

    // ── 空值行为 ──

    @Test
    fun `三段全空得到空串`() {
        assertEquals("", assemble())
    }

    @Test
    fun `只有预设时原样返回`() {
        assertEquals("你是助手", assemble(preset = "你是助手"))
    }

    @Test
    fun `只有记忆时原样返回且不加空前缀`() {
        assertEquals("记忆内容", assemble(memory = "记忆内容"))
    }

    // ── 时间块 ──

    @Test
    fun `只有时间时不含多余分隔`() {
        val out = assemble(time = true)
        assertTrue("应含『当前时间』: $out", out.startsWith("当前时间："))
        assertFalse("不该以换行开头", out.startsWith("\n"))
        assertTrue("应含星期: $out", out.contains("星期六"))
    }

    @Test
    fun `预设加时间用空行分隔`() {
        val out = assemble(preset = "你是助手", time = true)
        assertTrue("应以预设开头: $out", out.startsWith("你是助手"))
        assertTrue("应用空行分隔: $out", out.contains("你是助手\n\n当前时间："))
    }

    // ── 记忆块 ──

    @Test
    fun `记忆块拼在预设之前`() {
        val out = assemble(preset = "你是助手", memory = "记忆内容")
        assertEquals("记忆内容\n\n你是助手", out)
    }

    @Test
    fun `三段俱全时顺序为记忆-预设-时间`() {
        val out = assemble(preset = "你是助手", time = true, memory = "记忆内容")
        val iMem = out.indexOf("记忆内容")
        val iPre = out.indexOf("你是助手")
        val iTime = out.indexOf("当前时间：")
        assertTrue("记忆应最靠前", iMem in 0 until iPre)
        assertTrue("预设在时间之前", iPre in 0 until iTime)
        // 记忆与预设之间是空行分隔
        assertTrue(out.contains("记忆内容\n\n你是助手"))
    }

    @Test
    fun `空记忆块不产生额外空行`() {
        val withEmpty = assemble(preset = "你是助手", memory = "")
        val without = assemble(preset = "你是助手")
        assertEquals(without, withEmpty)
    }

    // ── 时间格式 ──

    @Test
    fun `时间使用中文年月日时分秒格式`() {
        val out = assemble(time = true)
        // 1704499200000 = 2024-01-06 15:20:00 (UTC+8 附近，按本地时区)
        assertTrue("应含『年』: $out", out.contains("年"))
        assertTrue("应含『月』: $out", out.contains("月"))
        assertTrue("应含『日』: $out", out.contains("日"))
        assertTrue("应含冒号时间: $out", out.contains(":"))
    }

    @Test
    fun `星期用中文而非英文`() {
        val out = assemble(time = true)
        assertFalse("不该出现英文星期: $out", out.contains("Saturday"))
        assertFalse("不该出现英文星期: $out", out.contains("Saturday"))
        assertTrue("应出现中文星期: $out", out.matches(Regex(".*星期.*", RegexOption.DOT_MATCHES_ALL)))
    }

    @Test
    fun `相同输入得到相同输出（可重复）`() {
        val a = assemble(preset = "P", time = true, memory = "M")
        val b = assemble(preset = "P", time = true, memory = "M")
        assertEquals(a, b)
    }
}
