package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 备选回复（`alternativeContents` / `alternativeReasonings` 平行列表）的回归。
 *
 * 这组字段原先散在 `Screens.kt` 的三处，各自 `toMutableList()` 后手动 `add`，
 * 靠"两个列表长度始终一致"这个**口头约定**维持正确性。
 * 没有测试守着，任何人加一次 `add` 漏掉另一个列表，界面就会
 * 「翻到第 2 版时思考内容变成第 1 版的」——而这种事真机上极难复现。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class AlternativeRepliesTest {

    private fun msg(
        content: String = "答案",
        reasoning: String = "",
        alts: List<String> = emptyList(),
        reas: List<String> = emptyList(),
        currentAltIndex: Int = 0
    ) = ChatMessage(
        role = "assistant",
        content = content,
        reasoningContent = reasoning,
        alternativeContents = alts,
        alternativeReasonings = reas,
        currentAltIndex = currentAltIndex
    )

    // ── pushAlternative：追加进备选 ──

    @Test
    fun push_appendsBothListsInStep() {
        val out = msg(content = "第一版", reasoning = "想了下").pushAlternative(clearContent = false)
        assertEquals(listOf("第一版"), out.alternativeContents)
        assertEquals(listOf("想了下"), out.alternativeReasonings)
        assertEquals("两个列表长度必须一致", out.alternativeContents.size, out.alternativeReasonings.size)
    }

    @Test
    fun push_keepsContentWhenNotClearing() {
        // 重新生成「完成时」：新内容就是当前正文，不能清
        val out = msg(content = "新答案").pushAlternative(clearContent = false)
        assertEquals("新答案", out.content)
        assertEquals("", out.reasoningContent)
    }

    @Test
    fun push_clearsContentWhenAsked() {
        // 重新生成「开始时」：必须清空，否则新内容会拼在旧内容后面
        val out = msg(content = "旧答案", reasoning = "旧思考").pushAlternative(clearContent = true)
        assertEquals("", out.content)
        assertEquals("", out.reasoningContent)
        assertEquals(listOf("旧答案"), out.alternativeContents)
        assertEquals(listOf("旧思考"), out.alternativeReasonings)
    }

    @Test
    fun push_indexPointsToNewest() {
        val out = msg(content = "第三版", alts = listOf("第一版", "第二版"))
            .pushAlternative(clearContent = true)
        assertEquals(3, out.alternativeContents.size)
        assertEquals("currentAltIndex 应指向刚追加的那一版", 2, out.currentAltIndex)
    }

    @Test
    fun push_isCumulative() {
        // 按真实流程走：开始（清空）→ 生成完（保留）→ 再次开始（清空）
        var m = msg(content = "v1")
        m = m.pushAlternative(clearContent = true)
        m = m.copy(content = "v2").pushAlternative(clearContent = false)
        m = m.copy(content = "v3").pushAlternative(clearContent = true)
        assertEquals(listOf("v1", "v2", "v3"), m.alternativeContents)
        assertEquals(3, m.alternativeContents.size)
        assertEquals(2, m.currentAltIndex)
        assertEquals("最后一次是清空，正文应为空", "", m.content)
    }

    @Test
    fun push_doesNotMutateOriginal() {
        // ChatMessage 是 data class，纯函数必须返回新对象
        val original = msg(content = "a", alts = listOf("x"))
        val out = original.pushAlternative(clearContent = false)
        assertNotEquals(original, out)
        assertEquals(1, original.alternativeContents.size)
        assertEquals(2, out.alternativeContents.size)
    }

    @Test
    fun push_emptyContentStillPushed() {
        // 刻意不为空：两处调用点的空值语义不同（见 KDoc），函数不擅自判断
        val out = msg(content = "").pushAlternative(clearContent = false)
        assertEquals(listOf(""), out.alternativeContents)
    }

    @Test
    fun push_parallelListsStayInStepWhenReasoningMissing() {
        // 思考内容可为空字符串，但不允许"这一版没有对应条目"
        val out = msg(content = "无思考版", reasoning = "")
            .pushAlternative(clearContent = false)
        assertEquals(out.alternativeContents.size, out.alternativeReasonings.size)
        assertEquals(listOf(""), out.alternativeReasonings)
    }

    // ── switchAlternative：翻页 ──

    @Test
    fun switch_loadsContentAndReasoningFromSameIndex() {
        val m = msg(
            content = "当前", reasoning = "当前思考",
            alts = listOf("v1", "v2"), reas = listOf("r1", "r2"),
            currentAltIndex = 1
        )
        val out = m.switchAlternative(0)!!
        assertEquals("v1", out.content)
        assertEquals("r1", out.reasoningContent)
        assertEquals(0, out.currentAltIndex)
    }

    @Test
    fun switch_sameIndexReturnsNull() {
        val m = msg(alts = listOf("v1", "v2"), reas = listOf("r1", "r2"), currentAltIndex = 1)
        assertNull("已在目标版本，不该产生新对象", m.switchAlternative(1))
    }

    @Test
    fun switch_emptyAlternativesReturnsNull() {
        assertNull(msg(content = "唯一一版").switchAlternative(0))
    }

    @Test
    fun switch_clampsInsteadOfThrowing() {
        var m = msg(alts = listOf("v1", "v2", "v3"), reas = listOf("r1", "r2", "r3"), currentAltIndex = 0)
        // 翻页器是连续点击的，越界必须夹紧而不是抛异常
        m = m.switchAlternative(99)!!
        assertEquals("v3", m.content)
        assertEquals(2, m.currentAltIndex)
        m = m.switchAlternative(-5)!!
        assertEquals("v1", m.content)
        assertEquals(0, m.currentAltIndex)
    }

    @Test
    fun switch_survivesMismatchedListLengths() {
        // 平行列表长度不一致是坏数据；reasoningContent 要兜底成空串而不是崩
        val m = msg(
            alts = listOf("v1", "v2", "v3"), reas = listOf("r1"),
            currentAltIndex = 0
        )
        val out = m.switchAlternative(2)!!
        assertEquals("v3", out.content)
        assertEquals("", out.reasoningContent)
    }

    @Test
    fun switch_doesNotTouchAlternativeArrays() {
        val m = msg(alts = listOf("v1", "v2"), reas = listOf("r1", "r2"), currentAltIndex = 0)
        val out = m.switchAlternative(1)!!
        assertEquals("翻页只换当前正文，不动备选数组本身", listOf("v1", "v2"), out.alternativeContents)
        assertEquals(listOf("r1", "r2"), out.alternativeReasonings)
    }

    @Test
    fun switch_doesNotRevertAnEditedCurrentVersion() {
        // 用户编辑过当前正文后，点「当前版本」不该把编辑撤掉
        val m = msg(
            content = "我改过的", reasoning = "",
            alts = listOf("v1", "我改过的"), reas = listOf("r1", ""),
            currentAltIndex = 1
        )
        assertNull("same index 必须是 no-op", m.switchAlternative(1))
    }

    // ── 往返：翻过去再翻回来 ──

    @Test
    fun roundTrip_switchForthAndBack() {
        var m = msg(content = "v2", reasoning = "r2", alts = listOf("v1", "v2"), reas = listOf("r1", "r2"), currentAltIndex = 1)
        m = m.switchAlternative(0)!!
        assertEquals("v1", m.content)
        m = m.switchAlternative(1)!!
        assertEquals("v2", m.content)
        assertEquals("r2", m.reasoningContent)
    }

    @Test
    fun roundTrip_pushThenSwitchThroughAllVersions() {
        var m = msg(content = "v1")
        m = m.pushAlternative(clearContent = true)                          // 存 v1，清空
        m = m.copy(content = "v2").pushAlternative(clearContent = true)     // 存 v2
        m = m.copy(content = "v3").pushAlternative(clearContent = true)     // 存 v3
        assertEquals(listOf("v1", "v2", "v3"), m.alternativeContents)
        // 从最新往前翻。当前已在第 3 版，所以从 1 开始（2 会是 no-op 返回 null）
        for (i in 1 downTo 0) {
            m = m.switchAlternative(i)!!
            assertEquals(m.alternativeContents[i], m.content)
            assertEquals(m.alternativeReasonings[i], m.reasoningContent)
        }
    }

    @Test
    fun invariants_parallelListsAlwaysAligned() {
        // 随机序列的 push / switch 之后，两个列表长度必须始终一致
        var m = msg(content = "start")
        val ops = listOf(true, false, true, false, true)
        ops.forEach { clear ->
            m = m.pushAlternative(clearContent = clear)
            assertEquals("push 后长度不一致", m.alternativeContents.size, m.alternativeReasonings.size)
            if (m.alternativeContents.isNotEmpty()) {
                val idx = m.alternativeContents.size / 2
                m = m.switchAlternative(idx) ?: m
                assertEquals("switch 后长度不一致", m.alternativeContents.size, m.alternativeReasonings.size)
                assertTrue("下标必须落在合法范围", m.currentAltIndex in m.alternativeContents.indices)
            }
        }
        assertFalse(m.alternativeContents.isEmpty())
    }

    // ── shouldPushAlternative：pushAlternative 的调用方守卫 ──

    @Test
    fun pushGuard_normalAssistantWithContent() {
        assertTrue(shouldPushAlternative(msg(content = "回答")))
    }

    @Test
    fun pushGuard_reasoningOnlyTreatedAsEmpty() {
        // 只思考没回答同样视为空回复——用户要的是回答，翻到一个空白版没用
        assertFalse(shouldPushAlternative(msg(content = "", reasoning = "思考过程")))
    }

    @Test
    fun pushGuard_completelyEmpty() {
        assertFalse(shouldPushAlternative(msg(content = "")))
    }

    @Test
    fun pushGuard_nonAssistantRoles() {
        assertFalse(shouldPushAlternative(ChatMessage(role = "user", content = "提问")))
        assertFalse(shouldPushAlternative(ChatMessage(role = "status", content = "搜索中")))
        assertFalse(shouldPushAlternative(ChatMessage(role = "agent_step", content = "{}")))
        assertFalse(shouldPushAlternative(ChatMessage(role = "search", content = "结果")))
        assertFalse(shouldPushAlternative(ChatMessage(role = "link", content = "网页")))
    }

    @Test
    fun pushGuard_nullMessage() {
        assertFalse(shouldPushAlternative(null))
    }

    @Test
    fun pushGuard_whitespaceContentStillCounts() {
        // 与 autoTitleFor 的 ifEmpty 不同：这里只看 isNotEmpty，空白串算有内容。
        // 因为空白正文也是模型真实产出，不该由守卫替产品做决定。
        assertTrue(shouldPushAlternative(msg(content = "   ")))
    }

    @Test
    fun pushGuard_matchesPushAlternativeContract() {
        // 守卫通过的消息 push 后，备选数组多一格且 currentAltIndex 指向最新
        val m = msg(content = "回答")
        assertTrue(shouldPushAlternative(m))
        val pushed = m.pushAlternative(clearContent = false)
        assertEquals(1, pushed.alternativeContents.size)
        assertEquals(0, pushed.currentAltIndex)
        // 守卫不通过的消息若强行 push，会多出一个空白版本——这正是守卫存在的原因
        val empty = msg(content = "")
        assertFalse(shouldPushAlternative(empty))
        val badPush = empty.pushAlternative(clearContent = false)
        assertEquals("空回复会被存成空白版本", "", badPush.alternativeContents.single())
    }
}
