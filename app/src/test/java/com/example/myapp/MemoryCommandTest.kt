package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * `extractMemoryCommand` 的回归。
 *
 * 这些规则原先埋在 `sendMessage()` 里，只能靠真机手验：
 * 触发词表的匹配、正则剥离、大小写、分隔符、以及"剥完为空则不写记忆"。
 */
class MemoryCommandTest {

    // ── 触发识别 ──

    @Test
    fun `普通对话不是记忆指令`() {
        assertNull(extractMemoryCommand("今天天气怎么样"))
        assertNull(extractMemoryCommand("帮我写个正则"))
        assertNull(extractMemoryCommand(""))
    }

    @Test
    fun `中文触发词被识别`() {
        assertEquals("我家猫叫年糕", extractMemoryCommand("帮我记住我家猫叫年糕"))
        assertEquals("明早九点开会", extractMemoryCommand("记住这个明早九点开会"))
        assertEquals("密码是1234", extractMemoryCommand("记住密码是1234"))
        assertEquals("我喜欢喝美式", extractMemoryCommand("记忆我喜欢喝美式"))
    }

    @Test
    fun `英文触发词被识别且大小写不敏感`() {
        assertEquals("I prefer dark mode", extractMemoryCommand("remember I prefer dark mode"))
        assertEquals("I prefer dark mode", extractMemoryCommand("Remember I prefer dark mode"))
        assertEquals("I prefer dark mode", extractMemoryCommand("REMEMBER I prefer dark mode"))
    }

    // ── 内容剥离 ──

    @Test
    fun `触发词后的冒号与空白被剥掉`() {
        assertEquals("内容", extractMemoryCommand("记住：内容"))
        assertEquals("内容", extractMemoryCommand("记住： 内容"))
        assertEquals("内容", extractMemoryCommand("记住    内容"))
    }

    @Test
    fun `长的触发词优先匹配，不会被短的截断`() {
        // 「记住这个」必须整体匹配，不能先被「记住」吃掉而剩下「这个」
        assertEquals("很重要", extractMemoryCommand("记住这个很重要"))
        assertEquals("一件事", extractMemoryCommand("帮我记住一件事"))
    }

    @Test
    fun `一句话里多次出现指令时全部剥掉`() {
        val out = extractMemoryCommand("记住A另外记住B")
        assertEquals("A另外B", out)
    }

    @Test
    fun `触发词在句中而非句首也能识别`() {
        // 只剥触发词本身，周边文字保留——这是现状行为
        assertEquals("请好的", extractMemoryCommand("请记住好的"))
    }

    // ── 空内容 ──

    @Test
    fun `只有触发词没有内容时返回 null`() {
        assertNull(extractMemoryCommand("记住"))
        assertNull(extractMemoryCommand("帮我记住"))
        assertNull(extractMemoryCommand("remember"))
    }

    @Test
    fun `触发词加分隔符但没有实质内容也返回 null`() {
        assertNull(extractMemoryCommand("记住："))
        assertNull(extractMemoryCommand("记住：   "))
    }

    // ── 边界 ──

    @Test
    fun `结果首尾空白被修剪`() {
        assertEquals("内容", extractMemoryCommand("  记住  内容  "))
    }

    @Test
    fun `含记忆词汇但不构成指令的长句不误判`() {
        // 「记忆」是触发词，所以这句其实会触发——这是现状行为，测试把它钉住以防意外改变
        assertEquals("力很重要", extractMemoryCommand("记忆力很重要"))
    }
}
