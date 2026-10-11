package com.example.myapp.agent

import com.example.myapp.AppConfig
import com.example.myapp.ChatCoreStore
import com.example.myapp.ChatMessage
import com.example.myapp.ChatSession
import com.example.myapp.FakeChatCoreStore
import com.example.myapp.FakeSharedPreferences
import com.example.myapp.SearchConfig
import android.content.SharedPreferences
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * `SessionTools`（10 个会话工具）的 JVM 回归。
 *
 * 这是第 14 轮抽出 `ChatCoreStore` 接口的**验收标准**——接口存在的唯一目的就是让 agent 层
 * 能在 JVM 上被直接测试。若这些测试写不出来，说明接口抽得不对。
 *
 * 假件：`FakeChatCoreStore`（纯内存状态）+ `FakeSharedPreferences`（内存 prefs）。
 * 工具内部的 `withContext(Dispatchers.Main)` 由 `Dispatchers.setMain` 接管。
 *
 * **测试方法名刻意用 ASCII**：该工具链下中文方法名 + 空格会让 Kotlin 生成的内类类名
 * 与磁盘文件名不一致（`NoClassDefFoundError: wrong name`），同文件内多个中文方法名会相互碰撞。
 * 中文说明放在断言消息与注释里。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionToolsTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun ctx(
        store: ChatCoreStore,
        prefs: SharedPreferences = FakeSharedPreferences(),
        sessionId: String = ""
    ) = ToolContext(
        prefs = prefs,
        store = store,
        sessionId = sessionId,
        searchConfig = SearchConfig(),
        getAppConfig = { AppConfig() },
        applyAppConfig = {}
    )

    private fun args(vararg kv: Pair<String, Any>): JsonObject {
        val o = JsonObject()
        for ((k, v) in kv) when (v) {
            is String -> o.addProperty(k, v)
            is Boolean -> o.addProperty(k, v)
            is Number -> o.addProperty(k, v as Int)
        }
        return o
    }

    private fun session(
        id: String,
        title: String = "会话$id",
        messages: List<ChatMessage> = emptyList(),
        pinned: Boolean = false
    ) = ChatSession(id = id, title = title, messages = messages, pinned = pinned)

    private fun user(content: String) = ChatMessage(role = "user", content = content)
    private fun ai(content: String) = ChatMessage(role = "assistant", content = content)

    // ── list_sessions：列出全部并标出当前会话 ──

    @Test
    fun listSessions_empty_hasReadableHint() = runTest {
        val store = FakeChatCoreStore()
        val r = ListSessionsTool().execute(args(), ctx(store))
        assertTrue(r.success)
        assertTrue("应提示没有会话: ${r.content}", r.content.contains("没有任何会话"))
    }

    @Test
    fun listSessions_marksCurrentAndPinned() = runTest {
        val store = FakeChatCoreStore(
            sessions = listOf(session("a"), session("b", pinned = true)),
            activeSessionId = "a"
        )
        val r = ListSessionsTool().execute(args(), ctx(store, sessionId = "a"))
        assertTrue(r.content.contains("id=a"))
        assertTrue(r.content.contains("id=b"))
        assertTrue("当前会话应有星标: ${r.content}", r.content.contains("★当前"))
        assertTrue("置顶会话应有图钉: ${r.content}", r.content.contains("📌"))
    }

    // ── read_session：读取消息内容 ──

    @Test
    fun readSession_byId_readsContent() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a", messages = listOf(user("你好"), ai("嗨")))))
        val r = ReadSessionTool().execute(args("id" to "a"), ctx(store))
        assertTrue(r.success)
        assertTrue(r.content.contains("你好"))
        assertTrue(r.content.contains("嗨"))
        assertTrue("应带序号: ${r.content}", r.content.contains("#0"))
    }

    @Test
    fun readSession_blankId_readsCurrent() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("cur", messages = listOf(user("当前内容")))))
        val r = ReadSessionTool().execute(args(), ctx(store, sessionId = "cur"))
        assertTrue(r.content.contains("当前内容"))
    }

    @Test
    fun readSession_notFound_fails() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a")))
        val r = ReadSessionTool().execute(args("id" to "nope"), ctx(store))
        assertFalse(r.success)
        assertTrue(r.content.contains("未找到"))
    }

    @Test
    fun readSession_empty_hasReadableHint() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a")))
        val r = ReadSessionTool().execute(args("id" to "a"), ctx(store))
        assertTrue(r.success)
        assertTrue(r.content.contains("没有消息"))
    }

    @Test
    fun readSession_maxMessages_limitsToTail() = runTest {
        val msgs = (1..10).map { user("m$it") }
        val store = FakeChatCoreStore(sessions = listOf(session("a", messages = msgs)))
        val r = ReadSessionTool().execute(args("id" to "a", "max_messages" to 3), ctx(store))
        // 只读最后 3 条：序号 7/8/9。用序号断言，避免 "m1" 撞上 "m10" 的子串误判
        assertTrue("应含最后一条: ${r.content}", r.content.contains("#9 [用户] m10"))
        assertTrue("应含第 8 条: ${r.content}", r.content.contains("#8 [用户] m9"))
        assertTrue("应含第 7 条: ${r.content}", r.content.contains("#7 [用户] m8"))
        assertFalse("不该出现更早的序号 #6: ${r.content}", r.content.contains("#6 "))
        assertFalse("不该出现更早的序号 #1: ${r.content}", r.content.contains("#1 "))
    }

    @Test
    fun readSession_longBody_truncatedTo300() = runTest {
        val long = "x".repeat(500)
        val store = FakeChatCoreStore(sessions = listOf(session("a", messages = listOf(user(long)))))
        val r = ReadSessionTool().execute(args("id" to "a"), ctx(store))
        assertTrue("应有省略号: 长度=${r.content.length}", r.content.contains("…"))
        assertTrue("500 字不该原样出现", r.content.length < 500)
    }

    // ── search_sessions：按关键词搜索 ──

    @Test
    fun searchSessions_matchesTitle() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a", title = "Kotlin 学习"), session("b", title = "做菜")))
        val r = SearchSessionsTool().execute(args("query" to "kotlin"), ctx(store))
        assertTrue(r.content.contains("id=a"))
        assertFalse(r.content.contains("id=b"))
    }

    @Test
    fun searchSessions_matchesMessageBody() = runTest {
        val store = FakeChatCoreStore(
            sessions = listOf(
                session("a", messages = listOf(user("今天学了 Compose"))),
                session("b", messages = listOf(user("今天下雨")))
            )
        )
        val r = SearchSessionsTool().execute(args("query" to "Compose"), ctx(store))
        assertTrue(r.content.contains("id=a"))
        assertFalse(r.content.contains("id=b"))
    }

    @Test
    fun searchSessions_noHit_succeedsWithZero() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a")))
        val r = SearchSessionsTool().execute(args("query" to "不存在的词"), ctx(store))
        assertTrue("无命中不算失败", r.success)
        assertTrue(r.content.contains("未找到"))
    }

    @Test
    fun searchSessions_missingQuery_paramError() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a")))
        val r = SearchSessionsTool().execute(args(), ctx(store))
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 query"))
    }

    // ── create_session：新建会话 ──

    @Test
    fun createSession_defaultTitle_doesNotSwitch() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a")))
        val r = CreateSessionTool().execute(args(), ctx(store, sessionId = "a"))
        assertTrue(r.success)
        assertEquals("应新增一个会话", 2, store.sessions.size)
        assertEquals("默认不该切换当前会话", "a", store.activeSessionIdState.value)
        assertTrue("新建必须落盘", store.saveAllCount > 0)
        assertTrue("应返回新 id: ${r.content}", r.content.contains("id="))
    }

    @Test
    fun createSession_customTitle() = runTest {
        val store = FakeChatCoreStore()
        val r = CreateSessionTool().execute(args("title" to "我的新会话"), ctx(store))
        assertEquals("我的新会话", store.sessions.first().title)
        assertTrue(r.content.contains("我的新会话"))
    }

    @Test
    fun createSession_activateTrue_switches() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a")))
        CreateSessionTool().execute(args("title" to "新", "activate" to true), ctx(store, sessionId = "a"))
        val newId = store.sessions.first().id
        assertEquals("应切到新会话", newId, store.activeSessionIdState.value)
    }

    @Test
    fun createSession_insertedAtFront() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("old")))
        CreateSessionTool().execute(args("title" to "新"), ctx(store, sessionId = "old"))
        assertEquals("新会话应在最前", "新", store.sessions.first().title)
    }

    // ── switch_session：切换当前会话 ──

    @Test
    fun switchSession_byId() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a"), session("b")))
        val r = SwitchSessionTool().execute(args("id" to "b"), ctx(store, sessionId = "a"))
        assertTrue(r.success)
        assertEquals("b", store.activeSessionIdState.value)
        assertTrue(store.saveAllCount > 0)
    }

    @Test
    fun switchSession_byFullTitle() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a"), session("b", title = "做菜笔记")))
        val r = SwitchSessionTool().execute(args("id" to "做菜笔记"), ctx(store, sessionId = "a"))
        assertTrue(r.success)
        assertEquals("b", store.activeSessionIdState.value)
    }

    @Test
    fun switchSession_byPartialTitle() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a"), session("b", title = "Kotlin 学习笔记")))
        val r = SwitchSessionTool().execute(args("id" to "kotlin"), ctx(store, sessionId = "a"))
        assertTrue(r.success)
        assertEquals("b", store.activeSessionIdState.value)
    }

    @Test
    fun switchSession_notFound_doesNotSwitch() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a")), activeSessionId = "a")
        val r = SwitchSessionTool().execute(args("id" to "不存在"), ctx(store, sessionId = "a"))
        assertFalse(r.success)
        assertEquals("不该切换", "a", store.activeSessionIdState.value)
    }

    @Test
    fun switchSession_missingId_paramError() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a")))
        val r = SwitchSessionTool().execute(args(), ctx(store, sessionId = "a"))
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 id"))
    }

    // ── rename_session：重命名 ──

    @Test
    fun renameSession_changesTitleAndSaves() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a", title = "旧标题")))
        val r = RenameSessionTool().execute(args("title" to "新标题"), ctx(store, sessionId = "a"))
        assertTrue(r.success)
        assertEquals("新标题", store.sessions.first().title)
        assertTrue(store.saveAllCount > 0)
    }

    @Test
    fun renameSession_notFound_fails() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a")))
        val r = RenameSessionTool().execute(args("title" to "x", "id" to "nope"), ctx(store))
        assertFalse(r.success)
    }

    // ── pin_session：置顶 / 取消置顶 ──

    @Test
    fun pinSession_blankPinned_toggles() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a", pinned = false)))
        val r = PinSessionTool().execute(args(), ctx(store, sessionId = "a"))
        assertTrue(r.success)
        assertTrue("应变为置顶", store.sessions.first().pinned)
        assertTrue(r.content.contains("置顶"))
    }

    @Test
    fun pinSession_explicitFalse_unpins() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a", pinned = true)))
        PinSessionTool().execute(args("pinned" to false), ctx(store, sessionId = "a"))
        assertFalse(store.sessions.first().pinned)
    }

    @Test
    fun pinSession_notFound_fails() = runTest {
        val store = FakeChatCoreStore(sessions = listOf(session("a")))
        val r = PinSessionTool().execute(args("id" to "nope"), ctx(store))
        assertFalse(r.success)
    }
}
