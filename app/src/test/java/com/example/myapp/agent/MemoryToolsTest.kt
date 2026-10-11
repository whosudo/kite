package com.example.myapp.agent

import com.example.myapp.AppConfig
import com.example.myapp.ChatCoreStore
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * `MemoryTools`（5 个记忆工具）的 JVM 回归 + `ToolRegistry` 组装不变量。
 *
 * 记忆的增删查改逻辑本身由 `MemoryStoreTest` 覆盖；这里钉的是**工具契约**——
 * 参数解析、回传给模型的文本、`success` 标志。契约坏了模型会收到看不懂的反馈，
 * 而这类问题只在真机上可见。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MemoryToolsTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun ctx(
        prefs: SharedPreferences = FakeSharedPreferences(),
        store: ChatCoreStore = FakeChatCoreStore()
    ) = ToolContext(
        prefs = prefs,
        store = store,
        sessionId = "s1",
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

    /** 从 list_memory 的输出里取出第一条记忆的 id（`- id=xxx [分类] 内容`）。 */
    private fun firstMemoryId(listOutput: String): String =
        listOutput.lines().first { it.startsWith("- id=") }
            .removePrefix("- id=")
            .substringBefore(" ")

    // ── save_memory ──

    @Test
    fun saveMemory_missingContent_paramError() = runTest {
        val r = SaveMemoryTool().execute(args(), ctx())
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 content"))
    }

    @Test
    fun saveMemory_new_returnsConfirmation() = runTest {
        val r = SaveMemoryTool().execute(args("content" to "我喜欢喝美式"), ctx())
        assertTrue(r.success)
        assertTrue("应回传已记住: ${r.content}", r.content.contains("已记住"))
        assertTrue(r.content.contains("我喜欢喝美式"))
    }

    @Test
    fun saveMemory_duplicate_succeedsWithAlreadyExists() = runTest {
        val c = ctx()
        SaveMemoryTool().execute(args("content" to "同一句话"), c)
        val r = SaveMemoryTool().execute(args("content" to "同一句话"), c)
        // 去重不是失败——模型不该因此重试或报错
        assertTrue("重复保存应算成功: ${r.content}", r.success)
        assertTrue(r.content.contains("已存在于记忆"))
    }

    @Test
    fun saveMemory_withCategory() = runTest {
        val c = ctx()
        SaveMemoryTool().execute(args("content" to "我在做安卓项目", "category" to "项目"), c)
        val r = ListMemoryTool().execute(args(), c)
        assertTrue("分类应出现在列表里: ${r.content}", r.content.contains("[项目]"))
    }

    // ── recall_memory ──

    @Test
    fun recallMemory_blankQuery_returnsAll() = runTest {
        val c = ctx()
        SaveMemoryTool().execute(args("content" to "第一条"), c)
        SaveMemoryTool().execute(args("content" to "第二条"), c)
        val r = RecallMemoryTool().execute(args(), c)
        assertTrue(r.success)
        assertTrue(r.content.contains("第一条"))
        assertTrue(r.content.contains("第二条"))
        assertTrue("应报告条数: ${r.content}", r.content.contains("2"))
    }

    @Test
    fun recallMemory_withQuery_filters() = runTest {
        val c = ctx()
        SaveMemoryTool().execute(args("content" to "我喜欢喝美式"), c)
        SaveMemoryTool().execute(args("content" to "我在做安卓项目"), c)
        val r = RecallMemoryTool().execute(args("query" to "美式"), c)
        assertTrue(r.content.contains("美式"))
        assertFalse("不该出现未命中的: ${r.content}", r.content.contains("安卓"))
    }

    @Test
    fun recallMemory_emptyStore_hasReadableHint() = runTest {
        val r = RecallMemoryTool().execute(args(), ctx())
        assertTrue(r.success)
        assertTrue(r.content.contains("记忆库为空"))
    }

    @Test
    fun recallMemory_noHit_distinguishesFromEmpty() = runTest {
        val c = ctx()
        SaveMemoryTool().execute(args("content" to "有内容"), c)
        val r = RecallMemoryTool().execute(args("query" to "不存在的词"), c)
        assertTrue("无命中不算失败", r.success)
        assertTrue("应说明是没检索到而非库为空: ${r.content}", r.content.contains("未检索到"))
    }

    // ── list_memory ──

    @Test
    fun listMemory_empty_hasReadableHint() = runTest {
        val r = ListMemoryTool().execute(args(), ctx())
        assertTrue(r.success)
        assertTrue(r.content.contains("记忆库为空"))
    }

    @Test
    fun listMemory_listsAllWithId() = runTest {
        val c = ctx()
        SaveMemoryTool().execute(args("content" to "甲"), c)
        SaveMemoryTool().execute(args("content" to "乙"), c)
        val r = ListMemoryTool().execute(args(), c)
        assertTrue("应带 id 供后续 update/forget 用: ${r.content}", r.content.contains("id="))
        assertTrue(r.content.contains("甲"))
        assertTrue(r.content.contains("乙"))
    }

    // ── update_memory ──

    @Test
    fun updateMemory_missingId_paramError() = runTest {
        val r = UpdateMemoryTool().execute(args("content" to "x"), ctx())
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 id"))
    }

    @Test
    fun updateMemory_notFound_fails() = runTest {
        val r = UpdateMemoryTool().execute(args("id" to "nope", "content" to "x"), ctx())
        assertFalse(r.success)
        assertTrue(r.content.contains("未找到"))
    }

    @Test
    fun updateMemory_changesContent() = runTest {
        val c = ctx()
        SaveMemoryTool().execute(args("content" to "旧内容"), c)
        val id = firstMemoryId(ListMemoryTool().execute(args(), c).content)
        val r = UpdateMemoryTool().execute(args("id" to id, "content" to "新内容"), c)
        assertTrue(r.success)
        assertTrue(ListMemoryTool().execute(args(), c).content.contains("新内容"))
        assertFalse(ListMemoryTool().execute(args(), c).content.contains("旧内容"))
    }

    @Test
    fun updateMemory_omittedFields_leaveUnchanged() = runTest {
        val c = ctx()
        SaveMemoryTool().execute(args("content" to "原文", "category" to "偏好"), c)
        val id = firstMemoryId(ListMemoryTool().execute(args(), c).content)
        // 只给 id，不给 content / category：不应把原内容清空
        val r = UpdateMemoryTool().execute(args("id" to id), c)
        assertTrue(r.success)
        val after = ListMemoryTool().execute(args(), c).content
        assertTrue("原内容应保留: $after", after.contains("原文"))
        assertTrue("原分类应保留: $after", after.contains("[偏好]"))
    }

    // ── forget_memory ──

    @Test
    fun forgetMemory_missingId_paramError() = runTest {
        val r = ForgetMemoryTool().execute(args(), ctx())
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 id"))
    }

    @Test
    fun forgetMemory_notFound_fails() = runTest {
        val r = ForgetMemoryTool().execute(args("id" to "nope"), ctx())
        assertFalse(r.success)
        assertTrue(r.content.contains("未找到"))
    }

    @Test
    fun forgetMemory_removesAndEchoesContent() = runTest {
        val c = ctx()
        SaveMemoryTool().execute(args("content" to "要被遗忘的事"), c)
        val id = firstMemoryId(ListMemoryTool().execute(args(), c).content)
        val r = ForgetMemoryTool().execute(args("id" to id), c)
        assertTrue(r.success)
        assertTrue("应回传被删内容供模型确认: ${r.content}", r.content.contains("要被遗忘的事"))
        assertFalse(ListMemoryTool().execute(args(), c).content.contains("要被遗忘的事"))
    }

    // ── 风险等级（驱动审批门）──

    @Test
    fun riskLevels_driveApprovalGate() {
        // 只读工具不该被拦；写/删必须能被 CONFIRM_DANGEROUS 拦住
        assertEquals(RiskLevel.READ, RecallMemoryTool().risk)
        assertEquals(RiskLevel.READ, ListMemoryTool().risk)
        assertEquals(RiskLevel.WRITE, SaveMemoryTool().risk)
        assertEquals(RiskLevel.WRITE, UpdateMemoryTool().risk)
        assertEquals(RiskLevel.DESTRUCTIVE, ForgetMemoryTool().risk)

        assertFalse("只读不该需要确认", ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(RecallMemoryTool().risk))
        assertTrue("保存写操作应需要确认", ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(SaveMemoryTool().risk))
        assertTrue("删除应需要确认", ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(ForgetMemoryTool().risk))
        assertFalse("全自动下连删除都不该拦", ApprovalPolicy.AUTO_ALL.requiresConfirmation(ForgetMemoryTool().risk))
    }

    // ── ToolRegistry 组装不变量 ──

    @Test
    fun toolRegistry_totalIs33_withUniqueNames() {
        val all = ToolRegistry.buildTools(appControlEnabled = true, memoryEnabled = true)
        assertEquals("工具总数应为 33", 33, all.size)
        val names = all.map { it.name }
        assertEquals("工具名必须唯一", names.size, names.toSet().size)
    }

    @Test
    fun toolRegistry_gating() {
        val base = ToolRegistry.buildTools(appControlEnabled = false, memoryEnabled = false)
        assertEquals("两者都关时只剩内置 4 个", 4, base.size)

        val withApp = ToolRegistry.buildTools(appControlEnabled = true, memoryEnabled = false)
        assertEquals("开 app 控制应为 4 + 24", 28, withApp.size)

        val withMem = ToolRegistry.buildTools(appControlEnabled = false, memoryEnabled = true)
        assertEquals("开记忆应为 4 + 5", 9, withMem.size)
        assertTrue(withMem.any { it.name == "save_memory" })
    }

    @Test
    fun toolRegistry_everyToolHasRequiredMetadata() {
        val all = ToolRegistry.buildTools(appControlEnabled = true, memoryEnabled = true)
        for (t in all) {
            assertTrue("${t.name} 缺少描述", t.description.isNotBlank())
            assertTrue("${t.name} 参数缺少 type=object", t.parameters["type"] == "object")
            assertTrue("${t.name} 缺少 properties", t.parameters.containsKey("properties"))
            // toDefinition 是发给模型的形状，字段丢了模型就不会调
            val def = t.toDefinition()
            assertEquals(t.name, def.function.name)
            assertEquals(t.description, def.function.description)
        }
    }

    @Test
    fun toolRegistry_memoryGroupIsMemory() {
        for (t in ToolRegistry.memoryTools()) {
            assertEquals("${t.name} 分组应为 MEMORY", ToolGroup.MEMORY, t.group)
        }
    }
}
