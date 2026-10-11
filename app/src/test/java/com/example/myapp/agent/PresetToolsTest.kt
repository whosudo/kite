package com.example.myapp.agent

import com.example.myapp.AppConfig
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
 * `AppControlTools` 的预设类（5 个工具）JVM 回归。
 *
 * 这 5 个工具经 `loadCustomPresets` / `saveCustomPresets`（prefs）+ `ctx.store.sessions`
 * 操作，不碰网络，因此可用 `FakeSharedPreferences` + `FakeChatCoreStore` 完整驱动。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PresetToolsTest {

    private lateinit var prefs: FakeSharedPreferences

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        prefs = FakeSharedPreferences()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun store(
        sessions: List<ChatSession> = emptyList(),
        activeSessionId: String = sessions.firstOrNull()?.id ?: ""
    ) = FakeChatCoreStore(sessions = sessions, activeSessionId = activeSessionId)

    private fun ctx(s: FakeChatCoreStore, p: SharedPreferences = prefs, sessionId: String = "s1") =
        ToolContext(
            prefs = p,
            store = s,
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

    private fun session(id: String, presetId: String = "") =
        ChatSession(id = id, title = "会话$id", presetId = presetId)

    /**
     * 从 create_preset 的回执里抠出新预设 id。
     * 回执形如「已创建自定义预设「翻译官」(id=custom_1791651652428)。」——
     * 必须只取到右括号前，否则会把中文句号「。」一起吞进来（\S 不把它当空白）。
     */
    private fun createdId(result: com.example.myapp.agent.ToolResult): String =
        Regex("id=(\\S+?)\\)").find(result.content)!!.groupValues[1]

    // ── list_presets ──

    @Test
    fun listPresets_marksCurrentSessionPreset() = runTest {
        val s = store(listOf(session("s1", presetId = "")), activeSessionId = "s1")
        val r = ListPresetsTool().execute(args(), ctx(s))
        assertTrue(r.success)
        assertTrue("应报告当前会话预设: ${r.content}", r.content.contains("当前会话预设"))
        assertTrue("应含内置预设: ${r.content}", r.content.contains("内置"))
        // 56 个内置预设 + 0 自定义
        assertTrue("应报告总数: ${r.content}", r.content.contains("全部预设（56）"))
    }

    // ── create_preset ──

    @Test
    fun createPreset_missingName_fails() = runTest {
        val r = CreatePresetTool().execute(args("system_prompt" to "你是助手"), ctx(store()))
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 name"))
    }

    @Test
    fun createPreset_missingSystemPrompt_fails() = runTest {
        val r = CreatePresetTool().execute(args("name" to "测试"), ctx(store()))
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 system_prompt"))
    }

    @Test
    fun createPreset_new_isListedAfterwards() = runTest {
        val s = store()
        val r = CreatePresetTool().execute(
            args(
                "name" to "翻译官",
                "system_prompt" to "你是专业翻译",
                "category" to "工具",
                "description" to "中英互译",
                "opening_line" to "请发送要翻译的内容"
            ), ctx(s)
        )
        assertTrue(r.success)
        assertTrue(r.content.contains("翻译官"))

        // 应能列出来，且标记为自定义
        val list = ListPresetsTool().execute(args(), ctx(s)).content
        assertTrue("新建后应能列出: $list", list.contains("翻译官"))
        assertTrue("应标记为自定义: $list", list.contains("[自定义]"))
        assertTrue("分类应生效: $list", list.contains("工具"))
    }

    @Test
    fun createPreset_defaultsCategoryToCustom() = runTest {
        val s = store()
        CreatePresetTool().execute(args("name" to "无分类", "system_prompt" to "x"), ctx(s))
        val list = ListPresetsTool().execute(args(), ctx(s)).content
        assertTrue("未填分类应有默认值: $list", list.contains("🎭 自定义"))
    }

    // ── update_preset ──

    @Test
    fun updatePreset_missingId_fails() = runTest {
        val r = UpdatePresetTool().execute(args("name" to "x"), ctx(store()))
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 id"))
    }

    @Test
    fun updatePreset_unknownId_fails() = runTest {
        val r = UpdatePresetTool().execute(args("id" to "nope", "name" to "x"), ctx(store()))
        assertFalse(r.success)
        assertTrue("应说明内置预设不可改: ${r.content}", r.content.contains("内置预设不可修改"))
    }

    @Test
    fun updatePreset_builtinId_fails() = runTest {
        // 内置预设 id 存在于内置清单但不在自定义清单里，必须拒绝
        val builtinId = ListPresetsTool().execute(args(), ctx(store())).content
            .lineSequence().first { it.contains("内置") }
            .substringAfter("id=").substringBefore(" ")
        val r = UpdatePresetTool().execute(args("id" to builtinId, "name" to "篡改"), ctx(store()))
        assertFalse("内置预设不可被模型修改", r.success)
    }

    @Test
    fun updatePreset_partialUpdate_keepsOtherFields() = runTest {
        val s = store()
        // 注意：list_presets 只输出 description 不输出 systemPrompt，
        // 所以这里用可观察的 description / category 验证"未提供的字段不被清空"。
        val created = CreatePresetTool().execute(
            args(
                "name" to "唯一名",
                "system_prompt" to "唯一提示",
                "category" to "唯一分类",
                "description" to "唯一简介"
            ),
            ctx(s)
        )
        val targetId = createdId(created)
        val r = UpdatePresetTool().execute(args("id" to targetId, "name" to "新名"), ctx(s))
        assertTrue(r.success)
        val list = ListPresetsTool().execute(args(), ctx(s)).content
        assertTrue("名称应更新: $list", list.contains("新名"))
        assertTrue("未提供的简介应保留: $list", list.contains("唯一简介"))
        assertTrue("未提供的分类应保留: $list", list.contains("唯一分类"))
    }

    // ── delete_preset ──

    @Test
    fun deletePreset_missingId_fails() = runTest {
        val r = DeletePresetTool().execute(args(), ctx(store()))
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 id"))
    }

    @Test
    fun deletePreset_unknownId_fails() = runTest {
        val r = DeletePresetTool().execute(args("id" to "nope"), ctx(store()))
        assertFalse(r.success)
        assertTrue(r.content.contains("未找到"))
    }

    @Test
    fun deletePreset_removesFromList() = runTest {
        val s = store()
        val id = createdId(CreatePresetTool().execute(args("name" to "待删除", "system_prompt" to "x"), ctx(s)))
        val r = DeletePresetTool().execute(args("id" to id), ctx(s))
        assertTrue(r.success)
        assertTrue("应回传被删名称: ${r.content}", r.content.contains("待删除"))
        assertFalse("删除后不该再列出", ListPresetsTool().execute(args(), ctx(s)).content.contains("待删除"))
    }

    @Test
    fun deletePreset_clearsReferenceOnCurrentSession() = runTest {
        val s = store(listOf(session("s1", presetId = "")), activeSessionId = "s1")
        val id = createdId(CreatePresetTool().execute(args("name" to "被引用", "system_prompt" to "x"), ctx(s, sessionId = "s1")))
        // 先把会话指到该预设
        ApplyPresetTool().execute(args("id" to id), ctx(s, sessionId = "s1"))
        assertEquals(id, s.sessions.first().presetId)

        DeletePresetTool().execute(args("id" to id), ctx(s, sessionId = "s1"))
        assertEquals("删除预设应清空会话引用，否则残留悬空 id", "", s.sessions.first().presetId)
        assertTrue("清引用必须落盘", s.saveAllCount > 0)
    }

    @Test
    fun deletePreset_leavesOtherSessionsUntouched() = runTest {
        val s = store(
            listOf(session("s1"), session("s2", presetId = "other_preset")),
            activeSessionId = "s1"
        )
        val id = createdId(CreatePresetTool().execute(args("name" to "只删这个", "system_prompt" to "x"), ctx(s, sessionId = "s1")))
        DeletePresetTool().execute(args("id" to id), ctx(s, sessionId = "s1"))
        assertEquals("别的会话预设不该被动", "other_preset", s.sessions.last().presetId)
    }

    // ── apply_preset ──

    @Test
    fun applyPreset_missingId_fails() = runTest {
        val r = ApplyPresetTool().execute(args(), ctx(store()))
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 id"))
    }

    @Test
    fun applyPreset_byId_switchesCurrentSession() = runTest {
        val s = store(listOf(session("s1")), activeSessionId = "s1")
        val id = createdId(CreatePresetTool().execute(args("name" to "目标预设", "system_prompt" to "x"), ctx(s, sessionId = "s1")))
        val r = ApplyPresetTool().execute(args("id" to id), ctx(s, sessionId = "s1"))
        assertTrue(r.success)
        assertEquals(id, s.sessions.first().presetId)
        assertTrue("切换必须落盘", s.saveAllCount > 0)
        assertTrue("应说明下一条消息生效: ${r.content}", r.content.contains("下一条消息生效"))
    }

    @Test
    fun applyPreset_byName_switches() = runTest {
        val s = store(listOf(session("s1")), activeSessionId = "s1")
        CreatePresetTool().execute(args("name" to "按名字找", "system_prompt" to "x"), ctx(s, sessionId = "s1"))
        val r = ApplyPresetTool().execute(args("id" to "按名字找"), ctx(s, sessionId = "s1"))
        assertTrue("按名称也应能切换: ${r.content}", r.success)
        assertTrue(s.sessions.first().presetId.isNotEmpty())
    }

    @Test
    fun applyPreset_builtinId_switches() = runTest {
        val s = store(listOf(session("s1")), activeSessionId = "s1")
        val builtinId = ListPresetsTool().execute(args(), ctx(s)).content
            .lineSequence().first { it.contains("内置") }
            .substringAfter("id=").substringBefore(" ")
        val r = ApplyPresetTool().execute(args("id" to builtinId), ctx(s, sessionId = "s1"))
        assertTrue("内置预设应能应用: ${r.content}", r.success)
        assertEquals(builtinId, s.sessions.first().presetId)
    }

    @Test
    fun applyPreset_unknown_fails() = runTest {
        val s = store(listOf(session("s1")), activeSessionId = "s1")
        val r = ApplyPresetTool().execute(args("id" to "不存在的预设"), ctx(s, sessionId = "s1"))
        assertFalse(r.success)
        assertTrue(r.content.contains("未找到"))
        assertEquals("失败不该改会话", "", s.sessions.first().presetId)
    }

    // ── 风险等级（驱动审批门）──

    @Test
    fun riskLevels_driveApprovalGate() {
        assertEquals("list_presets 应为只读", RiskLevel.READ, ListPresetsTool().risk)
        assertEquals("apply_preset 是可逆切换，应为 LOW", RiskLevel.LOW, ApplyPresetTool().risk)
        assertEquals("create_preset 是写操作", RiskLevel.WRITE, CreatePresetTool().risk)
        assertEquals("update_preset 是写操作", RiskLevel.WRITE, UpdatePresetTool().risk)
        assertEquals("delete_preset 不可逆", RiskLevel.DESTRUCTIVE, DeletePresetTool().risk)

        for (t in listOf(
            ListPresetsTool(), CreatePresetTool(), UpdatePresetTool(),
            DeletePresetTool(), ApplyPresetTool()
        )) {
            assertEquals("${t.name} 分组应为 PRESET", ToolGroup.PRESET, t.group)
        }

        assertFalse("只读不该被拦", ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(ListPresetsTool().risk))
        assertFalse("可逆切换不该被默认策略拦", ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(ApplyPresetTool().risk))
        assertTrue("创建应被默认策略拦", ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(CreatePresetTool().risk))
        assertTrue("删除应被默认策略拦", ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(DeletePresetTool().risk))
    }
}
