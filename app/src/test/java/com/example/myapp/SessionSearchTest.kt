package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 侧边栏会话搜索的回归。
 *
 * 这些规则错了不会抛异常，只会静默显示错误结果（搜索看着"没反应"、
 * 命中正文却看不到上下文），靠真机肉眼验证成本极高，因此全部下沉为纯函数测试。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class SessionSearchTest {

    private fun session(
        id: String,
        title: String = "会话$id",
        messages: List<ChatMessage> = emptyList(),
        pinned: Boolean = false,
        updatedAt: Long = 0L
    ) = ChatSession(
        id = id,
        title = title,
        messages = messages,
        pinned = pinned,
        updatedAt = updatedAt
    )

    private fun user(content: String) = ChatMessage(role = "user", content = content)
    private fun ai(content: String) = ChatMessage(role = "assistant", content = content)

    // ── 空查询与排序 ──────────────────────────────

    @Test
    fun blankQuery_returnsAll_pinnedFirstThenUpdatedDesc() {
        val sessions = listOf(
            session("a", updatedAt = 300),
            session("b", updatedAt = 100, pinned = true),
            session("c", updatedAt = 200),
            session("d", updatedAt = 500, pinned = true)
        )

        val results = searchSessions(sessions, "")

        assertEquals(4, results.size)
        assertEquals(listOf("d", "b", "a", "c"), results.map { it.session.id })
        assertTrue(
            "空查询不算命中，不带片段也不标 titleMatched",
            results.all { it.snippet.isEmpty() && !it.titleMatched }
        )
    }

    @Test
    fun whitespaceQuery_treatedAsBlank() {
        val sessions = listOf(session("a"), session("b", pinned = true))

        assertEquals(listOf("b", "a"), searchSessions(sessions, "   \t\n").map { it.session.id })
    }

    @Test
    fun noMatch_returnsEmptyList() {
        val sessions = listOf(session("a", title = "旅行计划", messages = listOf(user("想去海边"))))

        assertTrue(searchSessions(sessions, "kotlin").isEmpty())
    }

    @Test
    fun matchedResults_areSortedPinnedFirst() {
        val sessions = listOf(
            session("a", title = "Kotlin 笔记", updatedAt = 100),
            session("b", title = "Kotlin 问题", updatedAt = 50, pinned = true),
            session("c", title = "无关", updatedAt = 900)
        )

        assertEquals(listOf("b", "a"), searchSessions(sessions, "kotlin").map { it.session.id })
    }

    // ── 标题命中 ──────────────────────────────────

    @Test
    fun titleMatch_isCaseInsensitive() {
        val sessions = listOf(session("a", title = "Kotlin Coroutines 笔记"))

        val results = searchSessions(sessions, "kotlin")

        assertEquals(1, results.size)
        assertTrue(results[0].titleMatched)
        assertEquals("标题命中不生成片段", "", results[0].snippet)
    }

    @Test
    fun titleMatch_takesPrecedenceOverBodyMatch() {
        val sessions = listOf(
            session("a", title = "Kotlin 入门", messages = listOf(user("这里也提到 kotlin")))
        )

        val results = searchSessions(sessions, "Kotlin")

        assertEquals(1, results.size)
        assertTrue(results[0].titleMatched)
        assertEquals("标题命中时不该再给正文片段", "", results[0].snippet)
    }

    // ── 正文命中 ──────────────────────────────────

    @Test
    fun bodyMatch_userMessage() {
        val sessions = listOf(
            session("a", title = "随便的标题", messages = listOf(user("想学 Kotlin 协程"), ai("好的"))),
            session("b", title = "另一个", messages = listOf(user("今天天气不错")))
        )

        val results = searchSessions(sessions, "kotlin")

        assertEquals(1, results.size)
        assertEquals("a", results[0].session.id)
        assertFalse(results[0].titleMatched)
        assertTrue(results[0].snippet.contains("Kotlin"))
    }

    @Test
    fun bodyMatch_assistantMessage() {
        val sessions = listOf(
            session("a", title = "无关标题", messages = listOf(user("你好"), ai("推荐你学 Kotlin")))
        )

        val results = searchSessions(sessions, "KOTLIN")

        assertEquals(1, results.size)
        assertFalse(results[0].titleMatched)
        assertTrue(results[0].snippet.contains("Kotlin"))
    }

    @Test
    fun bodyMatch_usesFirstMatchingMessage() {
        val sessions = listOf(
            session(
                "a",
                title = "无关标题",
                messages = listOf(ai("第一条含 Kotlin"), user("第二条也含 Kotlin"))
            )
        )

        val snippet = searchSessions(sessions, "Kotlin").single().snippet

        assertTrue("应取第一条命中的消息", snippet.contains("第一条"))
        assertFalse("不该把后面的命中拼进来", snippet.contains("第二条"))
    }

    @Test
    fun bodyMatch_ignoresNonConversationRoles() {
        val sessions = listOf(
            session(
                "a",
                title = "无关标题",
                messages = listOf(
                    ChatMessage(role = "agent_step", content = "调用 kotlin 工具"),
                    ChatMessage(role = "search", content = "kotlin 搜索结果"),
                    ChatMessage(role = "system", content = "kotlin system prompt")
                )
            )
        )

        assertTrue(
            "只搜 user/assistant，辅助消息不算对话内容",
            searchSessions(sessions, "kotlin").isEmpty()
        )
    }

    // ── 片段 ──────────────────────────────────────

    @Test
    fun snippet_flattensNewlines() {
        val sessions = listOf(
            session("a", title = "无关标题", messages = listOf(user("第一行\n第二行 Kotlin\n第三行")))
        )

        val snippet = searchSessions(sessions, "Kotlin").single().snippet

        assertFalse("换行应被压成空格", snippet.contains("\n"))
        assertFalse(snippet.contains("\r"))
        assertTrue(snippet.contains("Kotlin"))
    }

    @Test
    fun snippet_keepsContextAroundKeyword() {
        val content = "A".repeat(50) + "关键词" + "B".repeat(50)
        val sessions = listOf(session("a", title = "无关标题", messages = listOf(user(content))))

        val snippet = searchSessions(sessions, "关键词").single().snippet

        assertEquals(
            "两侧各留 30 字符并补省略号",
            "\u2026" + "A".repeat(30) + "关键词" + "B".repeat(30) + "\u2026",
            snippet
        )
    }

    @Test
    fun snippet_hasEllipsisWhenTruncated() {
        val content = "开头" + "啊".repeat(60) + "Kotlin" + "啊".repeat(60) + "结尾"
        val sessions = listOf(session("a", title = "无关标题", messages = listOf(user(content))))

        val snippet = searchSessions(sessions, "Kotlin").single().snippet

        assertTrue(snippet.startsWith("\u2026"))
        assertTrue(snippet.endsWith("\u2026"))
        assertTrue(snippet.contains("Kotlin"))
    }

    // ── excerptAround 边界 ────────────────────────

    @Test
    fun excerpt_keywordAtStart_hasNoLeadingEllipsis() {
        val text = "Kotlin" + "x".repeat(50)

        val excerpt = excerptAround(text, "Kotlin", radius = 5)

        assertFalse("开头没有可省略的内容", excerpt.startsWith("\u2026"))
        assertTrue(excerpt.endsWith("\u2026"))
        assertTrue(excerpt.startsWith("Kotlin"))
    }

    @Test
    fun excerpt_keywordAtEnd_hasNoTrailingEllipsis() {
        val text = "x".repeat(50) + "Kotlin"

        val excerpt = excerptAround(text, "Kotlin", radius = 5)

        assertTrue(excerpt.startsWith("\u2026"))
        assertFalse("结尾没有可省略的内容", excerpt.endsWith("\u2026"))
        assertTrue(excerpt.endsWith("Kotlin"))
    }

    @Test
    fun excerpt_keywordNotFound_returnsHead() {
        assertEquals("0123456789", excerptAround("0123456789abcdef", "zzz", radius = 5))
    }

    @Test
    fun excerpt_radiusZero_returnsKeywordOnly() {
        assertEquals("\u2026keyword\u2026", excerptAround("prefix keyword suffix", "keyword", radius = 0))
    }

    @Test
    fun excerpt_isCaseInsensitive() {
        assertEquals("Hello World", excerptAround("Hello World", "world"))
    }

    @Test
    fun excerpt_blankQuery_returnsHead() {
        assertEquals("0123456789", excerptAround("0123456789abcdef", "  ", radius = 5))
    }

    // ── 不修改入参 ────────────────────────────────

    @Test
    fun search_doesNotMutateInputs() {
        val messages = listOf(user("Kotlin 协程"), ai("好的"))
        val sessions = listOf(
            session("a", title = "标题", messages = messages),
            session("b", title = "Kotlin")
        )
        val before = sessions.map { s -> s.id to s.messages.map { it.role to it.content } }

        searchSessions(sessions, "Kotlin")

        assertEquals("会话顺序与内容不应被改动", before, sessions.map { s -> s.id to s.messages.map { it.role to it.content } })
        assertEquals(listOf("a", "b"), sessions.map { it.id })
        assertEquals(2, sessions[0].messages.size)
    }
}
