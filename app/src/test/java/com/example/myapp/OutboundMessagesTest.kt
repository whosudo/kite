package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `buildOutboundMessages` 的回归。
 *
 * 这些规则原先埋在 `sendMessage()` 里，只能靠真机手验：
 * 去掉 assistant 占位、滤掉 UI 辅助消息、替换用户消息内容、上下文上限语义、
 * 以及"模型未标注支持图片就剥附件"的能力阻断。
 */
class OutboundMessagesTest {

    private fun msg(
        role: String,
        content: String,
        attachments: List<MessageAttachment> = emptyList()
    ) = ChatMessage(role = role, content = content, attachments = attachments)

    private fun image(name: String = "a.png", isImage: Boolean = true) =
        MessageAttachment(name = name, type = "png", isImage = isImage, base64Data = "AAAA")

    /** 视觉能力已知且支持 */
    private val visionOk = ModelMeta(contextWindow = 8000, supportsVision = true)
    /** 已知但不支持视觉 */
    private val visionNo = ModelMeta(contextWindow = 8000, supportsVision = false)
    /** 未登记任何规格 */
    private val unknown = ModelMeta()

    /** 构造 [.., 历史…, user(原始), assistant(占位)] */
    private fun conversation(
        history: List<ChatMessage>,
        userRaw: String = "原始问题",
        userAttachments: List<MessageAttachment> = emptyList()
    ) = history + listOf(
        msg("user", userRaw, userAttachments),
        msg("assistant", "")
    )

    // ── assistant 占位消息必须去掉 ──

    @Test
    fun `末尾的 assistant 占位消息被去掉`() {
        val out = buildOutboundMessages(
            allMessages = conversation(listOf(msg("user", "上一轮"))),
            userContent = "新问题", contextLimit = 0, modelMeta = visionOk
        )
        assertFalse("末尾占位消息不该发给模型", out.messages.any { it.role == "assistant" })
    }

    @Test
    fun `真实 assistant 回复保留`() {
        val out = buildOutboundMessages(
            allMessages = conversation(listOf(msg("user", "问"), msg("assistant", "答"))),
            userContent = "新问题", contextLimit = 0, modelMeta = visionOk
        )
        assertTrue(out.messages.any { it.role == "assistant" && it.content == "答" })
    }

    // ── 用户消息内容被替换 ──

    @Test
    fun `用户消息内容换成加工后的版本`() {
        val enriched = "原始问题\n\n【搜索结果】..."
        val out = buildOutboundMessages(
            allMessages = conversation(listOf(), userRaw = "原始问题"),
            userContent = enriched, contextLimit = 0, modelMeta = visionOk
        )
        val user = out.messages.single { it.role == "user" }
        assertEquals(enriched, user.content)
        assertFalse("不该再出现原始内容", user.content == "原始问题")
    }

    @Test
    fun `用户消息只出现一次`() {
        val out = buildOutboundMessages(
            allMessages = conversation(listOf()),
            userContent = "问题", contextLimit = 0, modelMeta = visionOk
        )
        assertEquals(1, out.messages.count { it.role == "user" })
    }

    @Test
    fun `用户消息的附件被保留`() {
        val out = buildOutboundMessages(
            allMessages = conversation(listOf(), userAttachments = listOf(image())),
            userContent = "看图", contextLimit = 0, modelMeta = visionOk
        )
        assertEquals(1, out.messages.single { it.role == "user" }.attachments.size)
    }

    // ── UI 辅助消息必须滤掉 ──

    @Test
    fun `status 与 agent_step 消息不发给你模型`() {
        val out = buildOutboundMessages(
            allMessages = conversation(
                listOf(
                    msg("user", "问"),
                    msg("status", "正在搜索…"),
                    msg("agent_step", "调用工具"),
                    msg("assistant", "答")
                )
            ),
            userContent = "新", contextLimit = 0, modelMeta = visionOk
        )
        assertFalse(out.messages.any { it.role == "status" })
        assertFalse(out.messages.any { it.role == "agent_step" })
        assertTrue(out.messages.any { it.role == "assistant" && it.content == "答" })
    }

    // ── contextLimit 语义 ──

    @Test
    fun `contextLimit 为正时只取尾部 N 条`() {
        val history = (1..6).map { msg("user", "m$it") }
        val out = buildOutboundMessages(
            allMessages = conversation(history),
            userContent = "新", contextLimit = 2, modelMeta = visionOk
        )
        // 取尾部 2 条 + 重新追加的用户消息
        assertEquals(listOf("m5", "m6", "新"), out.messages.map { it.content })
    }

    @Test
    fun `contextLimit 为 0 表示不限制`() {
        val history = (1..6).map { msg("user", "m$it") }
        val out = buildOutboundMessages(
            allMessages = conversation(history),
            userContent = "新", contextLimit = 0, modelMeta = visionOk
        )
        assertEquals(7, out.messages.size)
    }

    @Test
    fun `contextLimit 为负也表示不限制而不是取 0 条`() {
        val history = (1..3).map { msg("user", "m$it") }
        val out = buildOutboundMessages(
            allMessages = conversation(history),
            userContent = "新", contextLimit = -1, modelMeta = visionOk
        )
        assertEquals(4, out.messages.size)
    }

    @Test
    fun `contextLimit 大于历史长度时全部保留`() {
        val out = buildOutboundMessages(
            allMessages = conversation(listOf(msg("user", "a"), msg("assistant", "b"))),
            userContent = "新", contextLimit = 99, modelMeta = visionOk
        )
        assertEquals(listOf("a", "b", "新"), out.messages.map { it.content })
    }

    // ── 视觉能力阻断 ──

    @Test
    fun `已知不支持视觉时剥掉所有图片附件`() {
        val out = buildOutboundMessages(
            allMessages = conversation(
                listOf(msg("user", "看这个", listOf(image("old.png")))),
                userRaw = "再看", userAttachments = listOf(image("new.png"))
            ),
            userContent = "对比", contextLimit = 0, modelMeta = visionNo
        )
        assertTrue("应标记已剥离", out.visionStripped)
        assertTrue("所有图片附件都该被剥掉", out.messages.all { m -> m.attachments.none { it.isImage } })
    }

    @Test
    fun `非图片附件在视觉阻断时保留`() {
        val out = buildOutboundMessages(
            allMessages = conversation(
                listOf(), userAttachments = listOf(image(), MessageAttachment(
                    name = "a.txt", type = "txt", isImage = false, base64Data = "", contentForApi = "文本"
                ))
            ),
            userContent = "q", contextLimit = 0, modelMeta = visionNo
        )
        assertTrue(out.visionStripped)
        assertEquals(1, out.messages.single { it.role == "user" }.attachments.size)
        assertFalse(out.messages.single { it.role == "user" }.attachments.single().isImage)
    }

    @Test
    fun `已知支持视觉时不剥离`() {
        val out = buildOutboundMessages(
            allMessages = conversation(listOf(), userAttachments = listOf(image())),
            userContent = "q", contextLimit = 0, modelMeta = visionOk
        )
        assertFalse(out.visionStripped)
        assertEquals(1, out.messages.single { it.role == "user" }.attachments.size)
    }

    @Test
    fun `能力未登记时一律放行图片（未知不等于不支持）`() {
        val out = buildOutboundMessages(
            allMessages = conversation(listOf(), userAttachments = listOf(image())),
            userContent = "q", contextLimit = 0, modelMeta = unknown
        )
        assertFalse("未登记不该被阻断", out.visionStripped)
        assertEquals(1, out.messages.single { it.role == "user" }.attachments.size)
    }

    @Test
    fun `没有图片附件时视觉阻断不触发`() {
        val out = buildOutboundMessages(
            allMessages = conversation(listOf()),
            userContent = "q", contextLimit = 0, modelMeta = visionNo
        )
        assertFalse(out.visionStripped)
    }

    // ── buildRegenerateMessages：重新生成路径 ──
    //
    // 与 buildOutboundMessages 的差异是**刻意的**，测试把这些差异钉住，
    // 防止后来者"统一"两条路径时把重新生成改坏。

    /** [.., 历史…, user, assistant(待重写)]，返回 assistant 的下标 */
    private fun regenConversation(
        history: List<ChatMessage>,
        userRaw: String = "原始问题"
    ): Pair<List<ChatMessage>, Int> {
        val list = history + listOf(msg("user", userRaw), msg("assistant", "上一轮的答案"))
        return list to (list.size - 1)
    }

    @Test
    fun `重新生成_只取该 AI 消息之前的历史`() {
        val (msgs, lastAi) = regenConversation(
            listOf(msg("user", "问1"), msg("assistant", "答1"), msg("user", "问2"))
        )
        val out = buildRegenerateMessages(msgs, lastAi)!!
        assertEquals(
            "应只保留 AI 消息之前的历史 + 用户消息",
            listOf("问1", "答1", "问2", "原始问题"),
            out.map { it.content }
        )
    }

    @Test
    fun `重新生成_agent_step 被折叠进 assistant 以真正发给模型`() {
        val (msgs, lastAi) = regenConversation(
            listOf(msg("user", "问"), msg("agent_step", "{\"tool\":\"web_search\"}"))
        )
        val out = buildRegenerateMessages(msgs, lastAi)!!
        // 原实现直接保留 role=agent_step，但三层协议的出站构造都会把该角色整条丢掉，
        // 于是「保留工具步骤」这个意图从未生效（2026-11-09 审核发现）。
        // 现在折叠进 assistant 消息：内容仍在，且能通过协议层过滤。
        assertFalse("agent_step 角色本身不该出现（协议层会过滤掉）", out.any { it.role == "agent_step" })
        assertTrue(
            "工具步骤的内容必须仍然发给模型（否则会重复发起同样的工具调用）",
            out.any { it.content.contains("web_search") }
        )
        // 并且它必须挂在协议层允许的角色上
        val carrier = out.first { it.content.contains("web_search") }
        assertTrue("承载工具步骤的角色必须是 user/assistant", carrier.role == "assistant" || carrier.role == "user")
    }

    @Test
    fun `重新生成_仍然滤掉 status`() {
        val (msgs, lastAi) = regenConversation(listOf(msg("status", "🔍 搜索中")))
        val out = buildRegenerateMessages(msgs, lastAi)!!
        assertFalse("status 是 UI 辅助消息，两条路径都不该发", out.any { it.role == "status" })
    }

    @Test
    fun `重新生成_不做上下文上限`() {
        val history = (1..20).map { msg("user", "q$it") }
        val (msgs, lastAi) = regenConversation(history)
        val out = buildRegenerateMessages(msgs, lastAi)!!
        // 发送路径会 takeLast(limit)；重新生成原样保留全部历史
        assertEquals(21, out.size)
    }

    @Test
    fun `重新生成_不替换用户消息内容`() {
        val (msgs, lastAi) = regenConversation(listOf(), userRaw = "原封不动的问题")
        val out = buildRegenerateMessages(msgs, lastAi)!!
        assertEquals("原封不动的问题", out.last().content)
    }

    @Test
    fun `重新生成_不剥图片附件`() {
        val (msgs, lastAi) = regenConversation(
            listOf(), userRaw = "看图"
        ).let { (m, i) ->
            // 把用户消息换成带图片附件的
            val withImg = m.toMutableList()
            withImg[i - 1] = withImg[i - 1].copy(attachments = listOf(image()))
            withImg to i
        }
        val out = buildRegenerateMessages(msgs, lastAi)!!
        assertEquals("重新生成路径不碰附件", 1, out.last().attachments.size)
    }

    @Test
    fun `重新生成_前一条不是 user 时返回 null`() {
        val list = listOf(msg("user", "问"), msg("assistant", "答1"), msg("assistant", "答2"))
        assertNull("AI 消息前一条也是 AI，无法确定重问什么", buildRegenerateMessages(list, 2))
    }

    @Test
    fun `重新生成_下标越界返回 null`() {
        val list = listOf(msg("user", "问"), msg("assistant", "答"))
        assertNull(buildRegenerateMessages(list, 0))
        assertNull(buildRegenerateMessages(list, 5))
        assertNull(buildRegenerateMessages(list, -1))
    }

    @Test
    fun `重新生成_空列表返回 null`() {
        assertNull(buildRegenerateMessages(emptyList(), 0))
    }

    @Test
    fun `重新生成_首条就是 user 加 assistant 时可用`() {
        val (msgs, lastAi) = regenConversation(listOf())
        val out = buildRegenerateMessages(msgs, lastAi)!!
        assertEquals(listOf("原始问题"), out.map { it.content })
    }
}
