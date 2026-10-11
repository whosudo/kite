package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 流式块追加的回归。
 *
 * 这段逻辑原先在 `Screens.kt` 里重复 3 遍（Agent `Delta`、普通 `onChunk`、
 * 重新生成 `onChunk`），每遍 4 行一模一样。收口后在这里把语义钉住：
 * 正文与思考**各自累加、互不影响**——这是最容易被"顺手简化"改坏的地方。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class StreamAppendTest {

    private fun assistant(
        content: String = "",
        reasoning: String = ""
    ) = ChatMessage(role = "assistant", content = content, reasoningContent = reasoning)

    // ── appendStreamChunk：两个字段各自累加 ──

    @Test
    fun append_contentOnlyAccumulatesContent() {
        val m = assistant().appendStreamChunk("你好", "")
        assertEquals("你好", m.content)
        assertEquals("思考不被内容污染", "", m.reasoningContent)
    }

    @Test
    fun append_reasoningOnlyAccumulatesReasoning() {
        val m = assistant().appendStreamChunk("", "想")
        assertEquals("正文不被思考污染", "", m.content)
        assertEquals("想", m.reasoningContent)
    }

    @Test
    fun append_bothFieldsIndependent() {
        // 关键不变量：两个字段互不串味。早期版本曾混在一起累加，
        // 表现是思考内容串进正文、Markdown 渲染出破碎段落。
        var m = assistant()
        m = m.appendStreamChunk("正", "思")
        m = m.appendStreamChunk("文", "考")
        assertEquals("正文", m.content)
        assertEquals("思考", m.reasoningContent)
    }

    @Test
    fun append_emptyChunkIsNoOp() {
        val m = assistant(content = "已有", reasoning = "已想")
        val after = m.appendStreamChunk("", "")
        assertEquals("已有", after.content)
        assertEquals("已想", after.reasoningContent)
    }

    @Test
    fun append_doesNotMutateOriginal() {
        val m = assistant(content = "原")
        m.appendStreamChunk("新", "思")
        assertEquals("原消息不可变（data class 语义）", "原", m.content)
    }

    @Test
    fun append_preservesOtherFields() {
        val m = assistant(content = "a").copy(
            id = "msg-1",
            alternativeContents = listOf("旧版"),
            currentAltIndex = 0,
            promptTokens = 10
        )
        val after = m.appendStreamChunk("b", "")
        assertEquals("id 不变", "msg-1", after.id)
        assertEquals("备选数组不被流式内容污染", listOf("旧版"), after.alternativeContents)
        assertEquals("token 统计不被覆盖", 10, after.promptTokens)
    }

    @Test
    fun append_realisticStreamSequence() {
        // 模拟一次真实流式：先思考、再正文、思考与正文交替
        var m = assistant()
        m = m.appendStreamChunk("", "让我")
        m = m.appendStreamChunk("", "想想")
        m = m.appendStreamChunk("答案", "")
        m = m.appendStreamChunk("是这样", "再想")
        assertEquals("答案是这样", m.content)
        assertEquals("让我想想再想", m.reasoningContent)
    }

    // ── shouldAppendStreamChunk：只认 assistant 气泡 ──

    @Test
    fun appendGuard_assistantAlwaysAppendable() {
        // 空正文正是流式刚开始的状态，此时恰恰要追加
        assertTrue(shouldAppendStreamChunk(assistant()))
        assertTrue(shouldAppendStreamChunk(assistant(content = "已有内容")))
    }

    @Test
    fun appendGuard_nonAssistantRolesRejected() {
        assertFalse(shouldAppendStreamChunk(ChatMessage(role = "user", content = "提问")))
        assertFalse(shouldAppendStreamChunk(ChatMessage(role = "status", content = "搜索中")))
        assertFalse(shouldAppendStreamChunk(ChatMessage(role = "agent_step", content = "{}")))
        assertFalse(shouldAppendStreamChunk(ChatMessage(role = "search", content = "结果")))
        assertFalse(shouldAppendStreamChunk(ChatMessage(role = "link", content = "网页")))
    }

    @Test
    fun appendGuard_nullMessage() {
        assertFalse(shouldAppendStreamChunk(null))
    }

    @Test
    fun appendGuard_oppositeOfPushAlternative() {
        // 两个守卫方向相反：一个"准备写"（不看正文），一个"写完了"（要求非空）。
        // 这条测试钉住差异，防止后来者把两者"统一"。
        val empty = assistant(content = "")
        assertTrue("准备写：空正文也要能追加", shouldAppendStreamChunk(empty))
        assertFalse("写完了：空回复不入备选", shouldPushAlternative(empty))

        val filled = assistant(content = "回答")
        assertTrue(shouldAppendStreamChunk(filled))
        assertTrue(shouldPushAlternative(filled))
    }

    // ── shouldStartThinkingTimer：只启动一次 ──

    @Test
    fun thinkingTimer_startsOnFirstReasoning() {
        assertTrue(shouldStartThinkingTimer(thinkingStartTime = 0L, reasoning = "想"))
    }

    @Test
    fun thinkingTimer_emptyReasoningDoesNotStart() {
        assertFalse(shouldStartThinkingTimer(thinkingStartTime = 0L, reasoning = ""))
    }

    @Test
    fun thinkingTimer_alreadyStartedDoesNotRestart() {
        // 重复赋值会让计时器停在最新时刻，界面上的"思考中 N 秒"永远不走
        assertFalse(shouldStartThinkingTimer(thinkingStartTime = 12345L, reasoning = "想"))
        assertFalse(shouldStartThinkingTimer(thinkingStartTime = 1L, reasoning = "想"))
    }

    @Test
    fun thinkingTimer_realisticSequence() {
        // 思考开始时启动，后续 chunk 不再重启
        assertTrue("首个思考 chunk 启动计时器", shouldStartThinkingTimer(0L, "让"))
        val started = 1000L
        assertFalse("第二个思考 chunk 不重启", shouldStartThinkingTimer(started, "我想"))
        // 纯正文 chunk 的 reasoning 是空串——不要误把正文传进来
        assertFalse("纯正文 chunk 不启动", shouldStartThinkingTimer(0L, ""))
    }
}
