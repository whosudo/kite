package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * token 估算口径的回归。
 *
 * 服务端不返回 usage 时，界面上的 token 统计走这两条估算公式。
 * 它们原先内联在 `Screens.kt` 的发送完成回调里，**零测试**。
 *
 * 重点钉住的是**两侧口径刻意不同**：
 *   · 提示词侧不含 reasoningContent（思考不是"发给模型的输入"）；
 *   · 补全侧含 reasoningContent（正文 + 思考都是模型产出）。
 * 把任何一侧"顺手统一"都会让统计悄悄偏移，而这种偏移不报错、也几乎不会被注意到。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class TokenEstimateTest {

    private fun msg(role: String, content: String, reasoning: String = "") =
        ChatMessage(role = role, content = content, reasoningContent = reasoning)

    // ── estimatePromptTokens：systemPrompt + 各消息正文，不含思考 ──

    @Test
    fun prompt_systemPromptPlusContents() {
        val msgs = listOf(msg("user", "你好"), msg("assistant", "回答"))
        // "sys" = 3 other 字符 → ceil(3/4) = 1；"你好" = 2 CJK → ceil(3) = 3
        assertEquals(1 + 3 + 3, estimatePromptTokens("sys", msgs))
    }

    @Test
    fun prompt_reasoningContentExcluded() {
        // 关键口径：历史消息里的 reasoning **不**计入提示词。
        val withReasoning = listOf(msg("assistant", "答", reasoning = "很长很长的思考过程"))
        val withoutReasoning = listOf(msg("assistant", "答"))
        assertEquals(
            "思考内容不计入提示词 token",
            estimatePromptTokens("", withoutReasoning),
            estimatePromptTokens("", withReasoning)
        )
    }

    @Test
    fun prompt_emptyInputs() {
        assertEquals(0, estimatePromptTokens("", emptyList()))
        assertEquals(0, estimatePromptTokens("", listOf(msg("user", ""))))
    }

    @Test
    fun prompt_sumsEveryMessage() {
        val msgs = (1..5).map { msg("user", "一二") }   // 每条 2 CJK = 3 token
        assertEquals(15, estimatePromptTokens("", msgs))
    }

    // ── estimateCompletionTokens：正文 + 思考 ──

    @Test
    fun completion_contentPlusReasoning() {
        val last = msg("assistant", "答案", reasoning = "思考")
        // "答案" = 2 CJK = 3；"思考" = 2 CJK = 3
        assertEquals(6, estimateCompletionTokens(last))
    }

    @Test
    fun completion_reasoningIncluded() {
        // 与提示词侧相反：补全侧**含**思考。
        // 推理模型的思考往往比回答还长，少算会让"输出 token"明显偏小。
        val withReasoning = msg("assistant", "答", reasoning = "思考")
        val withoutReasoning = msg("assistant", "答")
        assertTrue(
            "含思考的估算必须更大",
            estimateCompletionTokens(withReasoning) > estimateCompletionTokens(withoutReasoning)
        )
    }

    @Test
    fun completion_emptyMessage() {
        assertEquals(0, estimateCompletionTokens(msg("assistant", "")))
    }

    // ── 两侧不对称：同一条消息在两侧的待遇不同 ──

    @Test
    fun asymmetry_sameMessageCountedDifferently() {
        val last = msg("assistant", "答", reasoning = "思考")
        val msgs = listOf(last)
        // 提示词侧只数正文，补全侧数正文+思考。
        // 用 estimateTokens 自证而不是写死数字——避免测试作者的算术错误
        // 把"口径正确"误判成"实现错了"（这个坑本轮真踩过一次）。
        assertEquals(
            "提示词侧 == 仅正文",
            estimateTokens("答"),
            estimatePromptTokens("", msgs)
        )
        assertEquals(
            "补全侧 == 正文 + 思考",
            estimateTokens("答") + estimateTokens("思考"),
            estimateCompletionTokens(last)
        )
        assertTrue(
            "同一条消息在补全侧算得更多",
            estimateCompletionTokens(last) > estimatePromptTokens("", msgs)
        )
    }
}
