package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 切换预设后开场白管理的回归。
 *
 * 这个决策原先内联在 `Screens.kt` 的 `onSelect` 里，**零测试**，
 * 而且紧挨着一段什么都不做的死代码（一个 `if` 体只有注释、局部变量只在那儿用），
 * 读起来像"这里有逻辑"其实没有。
 *
 * 重点钉住第三条分支：**只有 1 条 user 消息时保留不动**。
 * 用户已经开口提问，拿开场白覆盖他会直接吞掉这条消息——这是最贵的一个 bug，
 * 而它恰恰藏在"看起来只是在管理开场白"的代码里。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class OpeningLineTest {

    private fun assistant(content: String) = ChatMessage(role = "assistant", content = content)
    private fun user(content: String) = ChatMessage(role = "user", content = content)

    // ── 分支一：空会话 ──

    @Test
    fun emptySession_getsOpening() {
        val out = manageOpeningLine(emptyList(), "你好，我是助手")
        assertEquals(1, out.size)
        assertEquals("assistant", out[0].role)
        assertEquals("你好，我是助手", out[0].content)
    }

    @Test
    fun emptySession_noOpeningStaysEmpty() {
        assertSame("没有开场白就保持空", emptyList<ChatMessage>(), manageOpeningLine(emptyList(), null))
        assertSame(emptyList<ChatMessage>(), manageOpeningLine(emptyList(), ""))
    }

    // ── 分支二：只有一条 assistant → 替换 ──

    @Test
    fun loneAssistant_replacedWithNewOpening() {
        val out = manageOpeningLine(listOf(assistant("旧开场白")), "新开场白")
        assertEquals(1, out.size)
        assertEquals("新开场白", out[0].content)
    }

    @Test
    fun loneAssistant_noNewOpeningClears() {
        // 原实现是先 clear 再条件 add：没有新开场白时列表变空
        val out = manageOpeningLine(listOf(assistant("旧开场白")), null)
        assertTrue("没有新开场白时清空旧开场白", out.isEmpty())
    }

    // ── 分支三：只有一条 user → 保留（最贵的一条） ──

    @Test
    fun loneUserMessage_keptUntouched() {
        val msgs = listOf(user("我已经提问了"))
        val out = manageOpeningLine(msgs, "新开场白")
        assertSame("用户已开口，绝不能被开场白覆盖", msgs, out)
        assertEquals(1, out.size)
        assertEquals("user", out[0].role)
        assertEquals("我已经提问了", out[0].content)
    }

    // ── 分支四：2 条及以上 → 一律不动 ──

    @Test
    fun realConversation_untouched() {
        val msgs = listOf(assistant("开场白"), user("提问"))
        assertSame("两条即视为真实对话", msgs, manageOpeningLine(msgs, "新开场白"))
    }

    @Test
    fun longConversation_untouched() {
        val msgs = listOf(assistant("开场白"), user("问1"), assistant("答1"), user("问2"))
        assertSame(msgs, manageOpeningLine(msgs, "新开场白"))
    }

    @Test
    fun staleOpeningSurvivesRatherThanRiskDeletingUserMessage() {
        // 保守策略：宁可留着过期开场白，也不冒删用户消息的险
        val msgs = listOf(assistant("旧预设的开场白"), user("重要提问"))
        val out = manageOpeningLine(msgs, "新开场白")
        assertEquals("旧开场白原样保留", "旧预设的开场白", out[0].content)
        assertEquals("用户消息必须在", "重要提问", out[1].content)
    }

    // ── 不修改入参 ──

    @Test
    fun doesNotMutateInput() {
        val msgs = mutableListOf(assistant("旧开场白"))
        manageOpeningLine(msgs, "新开场白")
        assertEquals("入参不可变", "旧开场白", msgs.single().content)
    }

    @Test
    fun unchangedInputReturnsSameInstance() {
        // 调用方靠引用相同跳过写盘
        val msgs = listOf(user("提问"))
        assertSame(msgs, manageOpeningLine(msgs, "开场白"))
    }

    @Test
    fun changedInputReturnsNewInstance() {
        val out = manageOpeningLine(listOf(assistant("旧")), "新")
        assertTrue("有变动必须是新列表", out !== listOf(assistant("旧")))
    }
}
