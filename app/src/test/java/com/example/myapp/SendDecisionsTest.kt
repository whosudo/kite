package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `sendMessage` 判定的回归。
 *
 * 这些判定原本内联在 `Screens.kt` 的 435 行 `sendMessage` 里，**零测试**。
 * 它们的共同特征是错了不抛异常、只是行为静默偏掉（该自动命名时没命名、
 * 该剔图片时没剔、流式失败后留一个空气泡）。
 *
 * 两条刻意不同的条件（[shouldRemoveTrailingEmptyAssistant] vs [shouldFillFailedBubble]）
 * 是重点——把它们"统一"是会引入 bug 的典型改动。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class SendDecisionsTest {

    private fun provider(
        key: String = "sk-x",
        models: List<String> = listOf("m1", "m2")
    ) = ApiProvider(name = "P", baseUrl = "https://api.example.com/v1", apiKey = key, models = models)

    // ── resolveSendTarget：兜底链 ──

    @Test
    fun target_normalIndex() {
        val t = resolveSendTarget(listOf(provider()), 0, 1)
        assertEquals("m2", t.model)
        assertEquals("P", t.provider.name)
    }

    @Test
    fun target_providerIndexOutOfRange_fallsBackToFirst() {
        val t = resolveSendTarget(listOf(provider(models = listOf("a")), provider(models = listOf("b"))), 7, 0)
        assertEquals("越界的供应商下标退到第一条", "a", t.model)
    }

    @Test
    fun target_emptyProviders_placeholder() {
        val t = resolveSendTarget(emptyList(), 0, 0)
        assertEquals("列表为空时用占位供应商", "未配置", t.provider.name)
        assertEquals("占位供应商没有模型", "", t.model)
    }

    @Test
    fun target_modelIndexOutOfRange_blankModel() {
        val t = resolveSendTarget(listOf(provider()), 0, 9)
        assertEquals("模型下标越界得空串（由校验层提示）", "", t.model)
    }

    @Test
    fun target_negativeIndices_takeDefaultBranch() {
        // getOrElse 对负下标同样走默认分支：供应商退到第一条，模型得空串（由校验层提示）
        val t = resolveSendTarget(listOf(provider()), -1, -1)
        assertEquals("P", t.provider.name)
        assertEquals("", t.model)
    }

    // ── validateSendTarget：顺序有含义 ──

    @Test
    fun validate_ok() {
        assertNull(validateSendTarget(provider(), "m1"))
    }

    @Test
    fun validate_noKey() {
        assertEquals("请先在设置中配置 API Key", validateSendTarget(provider(key = ""), "m1"))
    }

    @Test
    fun validate_blankModel() {
        assertEquals("请先在设置中配置模型", validateSendTarget(provider(), ""))
    }

    @Test
    fun validate_keyTakesPriorityOverModel() {
        // 两者都缺时提示密钥——配密钥是第一步
        assertEquals("请先在设置中配置 API Key", validateSendTarget(provider(key = ""), ""))
    }

    // ── shouldWarnVisionStripped：编码「未知 ≠ 不支持」 ──

    /** 明确登记不支持看图，且带一项正向元数据使其 isKnown() 为真。 */
    private val visionOff = ModelMeta(contextWindow = 128000, supportsVision = false)
    private val visionOn = ModelMeta(contextWindow = 128000, supportsVision = true)
    /** 完全未登记：isKnown() 为 false。 */
    private val unknown = ModelMeta()
    /** 只有 supportsVision=false、其余全空——isKnown() 仍为 false（见下方 gap 测试）。 */
    private val visionOffOnly = ModelMeta(supportsVision = false)

    private fun image() = AttachedFile(name = "a.png", content = "", uri = "", isImage = true)
    private fun doc() = AttachedFile(name = "a.txt", content = "", uri = "", isImage = false)

    @Test
    fun vision_explicitlyUnsupported_withImage_warns() {
        assertTrue(shouldWarnVisionStripped(listOf(image()), visionOff))
    }

    @Test
    fun vision_explicitlyUnsupported_withoutImage_silent() {
        // 没有图片时即使模型不支持看图也不该弹这条
        assertFalse(shouldWarnVisionStripped(listOf(doc()), visionOff))
        assertFalse(shouldWarnVisionStripped(emptyList(), visionOff))
    }

    @Test
    fun vision_unknownMeta_neverWarns() {
        // 核心约定：能力未登记时一律放行，不因"没收录"误伤用户的图
        assertFalse(shouldWarnVisionStripped(listOf(image()), unknown))
    }

    @Test
    fun vision_supported_neverWarns() {
        assertFalse(shouldWarnVisionStripped(listOf(image()), visionOn))
    }

    @Test
    fun vision_mixedFiles_anyImageTriggers() {
        assertTrue(shouldWarnVisionStripped(listOf(doc(), image()), visionOff))
    }

    @Test
    fun vision_gap_unsupportedAloneIsTreatedAsUnknown() {
        // 已知缺口（记录在 AGENTS.md）：用户只把「支持图片」取消、其余留空时，
        // 该元数据 isKnown() 为 false，于是预警与剔图都不生效——设置被静默忽略。
        // 这里把现状钉住，免得将来有人"顺手统一"时以为自己在修 bug。
        assertFalse(visionOffOnly.isKnown())
        assertFalse(shouldWarnVisionStripped(listOf(image()), visionOffOnly))
    }

    @Test
    fun vision_unsupportedWithAnyPositiveMeta_takesEffect() {
        // 只要还有一项正向元数据（上下文窗口 / 最大输出 / 推理），isKnown() 即为真，
        // 此时「不支持图片」才生效。这是当前设计的实际边界。
        assertTrue(ModelMeta(maxOutputTokens = 4096, supportsVision = false).isKnown())
        assertTrue(shouldWarnVisionStripped(listOf(image()), ModelMeta(maxOutputTokens = 4096, supportsVision = false)))
        assertTrue(shouldWarnVisionStripped(listOf(image()), ModelMeta(supportsReasoning = true, supportsVision = false)))
    }

    // ── autoTitleFor：首轮自动命名 ──

    @Test
    fun autoTitle_firstRound() {
        assertEquals("你好", autoTitleFor("你好", messageCount = 2, currentTitle = "新对话"))
    }

    @Test
    fun autoTitle_blankText_attachmentFallback() {
        // B1 后行为变更：空白串先被压成单空格再 trim，因此纯空白也走兜底。
        // （旧实现是 ifEmpty 只挡真空串，"   " 会原样成为标题——那个行为更不合理）
        assertEquals("📎 附件", autoTitleFor("", messageCount = 2, currentTitle = "新对话"))
        assertEquals("📎 附件", autoTitleFor("   ", messageCount = 2, currentTitle = "新对话"))
        assertEquals("📎 附件", autoTitleFor("\n\n", messageCount = 2, currentTitle = "新对话"))
    }

    @Test
    fun autoTitle_keepsFullText_noTwentyCharCut() {
        // B1：不再硬截 20 字。旧实现 take(20) 会切出「write a long detaile」这种
        // 半截词且不带省略号，看起来像 bug。现在存全量，显示层用 maxLines=1+Ellipsis。
        val long = "一二三四五六七八九十" + "abcdefghij"   // 20 字符
        assertEquals("刚好 20 字必须完整保留", long, autoTitleFor(long, 2, "新对话"))
        val longer = long + "END"
        assertEquals("超过 20 字也完整保留", longer, autoTitleFor(longer, 2, "新对话"))
        // 用户报的真实案例
        val real = "write a long detailed essay of about five hundred words about the sea"
        assertEquals("真实长句不被切", real, autoTitleFor(real, 2, "新对话"))
    }

    @Test
    fun autoTitle_flattensWhitespace() {
        // 标题在侧边栏是单行显示，多行文本会让 maxLines=1 的省略位置很难看
        assertEquals("第一行 第二行", autoTitleFor("第一行\n第二行", 2, "新对话"))
        assertEquals("a b c", autoTitleFor("a\n\nb\r\n\tc", 2, "新对话"))
    }

    @Test
    fun autoTitle_beyondFirstRound_keepsTitle() {
        // 超过 2 条说明用户已聊过，不能把标题改成最新一句
        assertNull(autoTitleFor("新内容", messageCount = 3, currentTitle = "新对话"))
        assertNull(autoTitleFor("新内容", messageCount = 99, currentTitle = "新对话"))
    }

    @Test
    fun autoTitle_alreadyRenamed_keepsTitle() {
        assertNull(autoTitleFor("内容", messageCount = 2, currentTitle = "我起的名字"))
    }

    @Test
    fun autoTitle_exactlyTwoIsFirstRound() {
        // 边界：2 条 = 用户一条 + AI 占位一条，正是第一轮
        assertEquals("首轮", autoTitleFor("首轮", 2, "新对话"))
    }

    // ── shouldGenerateFollowup：或关系 ──

    @Test
    fun followup_eitherFlagEnables() {
        assertTrue(shouldGenerateFollowup(followupQuestions = true, autoGenerateReplies = false))
        assertTrue(shouldGenerateFollowup(followupQuestions = false, autoGenerateReplies = true))
        assertTrue(shouldGenerateFollowup(followupQuestions = true, autoGenerateReplies = true))
    }

    @Test
    fun followup_bothOff() {
        assertFalse(shouldGenerateFollowup(followupQuestions = false, autoGenerateReplies = false))
    }

    // ── shouldAutoTitle：各恰好一条 ──

    @Test
    fun autoTitleTrigger_exactlyOneEach() {
        assertTrue(shouldAutoTitle(userMessageCount = 1, aiMessageCount = 1))
    }

    @Test
    fun autoTitleTrigger_otherCounts() {
        assertFalse("还没有 AI 回复", shouldAutoTitle(1, 0))
        assertFalse("用户已发第二条", shouldAutoTitle(2, 1))
        assertFalse("AI 已回第二条", shouldAutoTitle(1, 2))
        assertFalse(shouldAutoTitle(0, 0))
        assertFalse(shouldAutoTitle(3, 3))
    }

    // ── 两个"空气泡"判定：刻意不同 ──

    private fun assistant(content: String = "", reasoning: String = "") =
        ChatMessage(role = "assistant", content = content, reasoningContent = reasoning)

    @Test
    fun removeEmptyAssistant_bothEmpty() {
        assertTrue(shouldRemoveTrailingEmptyAssistant(assistant()))
    }

    @Test
    fun removeEmptyAssistant_hasContent_keeps() {
        assertFalse(shouldRemoveTrailingEmptyAssistant(assistant(content = "回答")))
    }

    @Test
    fun removeEmptyAssistant_hasReasoningOnly_keeps() {
        // 有思考过程就不是全空，删了会丢东西
        assertFalse(shouldRemoveTrailingEmptyAssistant(assistant(reasoning = "思考")))
    }

    @Test
    fun removeEmptyAssistant_notAssistant_keeps() {
        assertFalse(shouldRemoveTrailingEmptyAssistant(ChatMessage(role = "user", content = "")))
    }

    @Test
    fun removeEmptyAssistant_null_keeps() {
        assertFalse(shouldRemoveTrailingEmptyAssistant(null))
    }

    @Test
    fun fillFailedBubble_onlyChecksContent() {
        // 与 removeEmptyAssistant 的刻意差异：只看 content
        assertTrue(shouldFillFailedBubble(assistant(content = "", reasoning = "思考")))
    }

    @Test
    fun fillFailedBubble_hasContent_noFill() {
        assertFalse(shouldFillFailedBubble(assistant(content = "已有回答")))
    }

    @Test
    fun fillFailedBubble_notAssistant() {
        assertFalse(shouldFillFailedBubble(ChatMessage(role = "user", content = "")))
        assertFalse(shouldFillFailedBubble(null))
    }

    @Test
    fun twoEmptyBubblePredicates_differOnReasoningOnly() {
        // 钉住差异本身：统一这两个条件会引入 bug
        val reasoningOnly = assistant(content = "", reasoning = "思考")
        assertFalse("删除要求两者皆空", shouldRemoveTrailingEmptyAssistant(reasoningOnly))
        assertTrue("填错误只要求 content 空", shouldFillFailedBubble(reasoningOnly))
    }

    // ── shouldCaptureMemory ──

    @Test
    fun captureMemory_allConditionsMet() {
        assertTrue(shouldCaptureMemory(true, true, "问", "答"))
    }

    @Test
    fun captureMemory_masterSwitchOff() {
        assertFalse(shouldCaptureMemory(false, true, "问", "答"))
    }

    @Test
    fun captureMemory_autoCaptureOff() {
        assertFalse(shouldCaptureMemory(true, false, "问", "答"))
    }

    @Test
    fun captureMemory_blankContent() {
        assertFalse(shouldCaptureMemory(true, true, "", "答"))
        assertFalse(shouldCaptureMemory(true, true, "问", ""))
        assertFalse(shouldCaptureMemory(true, true, "  ", "答"))
    }

    // ── shouldClearBodyOnNewRound ──

    @Test
    fun clearBody_roundAboveOneWithContent() {
        assertTrue(shouldClearBodyOnNewRound(round = 2, last = assistant(content = "前言")))
        assertTrue(shouldClearBodyOnNewRound(round = 5, last = assistant(content = "前言")))
    }

    @Test
    fun clearBody_firstRoundNever() {
        assertFalse(shouldClearBodyOnNewRound(round = 1, last = assistant(content = "前言")))
    }

    @Test
    fun clearBody_emptyBodyNothingToClear() {
        assertFalse(shouldClearBodyOnNewRound(round = 2, last = assistant(content = "")))
    }

    @Test
    fun clearBody_reasoningOnly_notCleared() {
        // 只按 content 判断：reasoning 不是"正文前言"
        assertFalse(shouldClearBodyOnNewRound(round = 2, last = assistant(reasoning = "思考")))
    }

    @Test
    fun clearBody_notAssistantOrNull() {
        assertFalse(shouldClearBodyOnNewRound(2, ChatMessage(role = "user", content = "x")))
        assertFalse(shouldClearBodyOnNewRound(2, null))
    }

    // ── shouldUseAgent ──

    @Test
    fun useAgent_agentOnAndSearchOff() {
        assertTrue(shouldUseAgent(agentModeEnabled = true, searchEnabled = false))
    }

    @Test
    fun useAgent_searchOnTakesPrecedence() {
        // 手动联网搜索开着就不走 Agent（两者互斥）
        assertFalse(shouldUseAgent(agentModeEnabled = true, searchEnabled = true))
    }

    @Test
    fun useAgent_agentOff() {
        assertFalse(shouldUseAgent(agentModeEnabled = false, searchEnabled = false))
    }
}
