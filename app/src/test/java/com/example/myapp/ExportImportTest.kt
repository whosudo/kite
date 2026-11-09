package com.example.myapp

import com.example.myapp.data.PrefsKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 导出/导入往返的 JVM 单元测试。
 *
 * 锁的是两个历史问题：
 * 1. 白名单漏 key → 导出再导入后数据静默消失（曾经漏掉记忆库与默认会话参数）；
 * 2. 导入时 `clear()` 把本机运行时状态一起抹掉。
 */
class ExportImportTest {

    private fun prefsWith(vararg pairs: Pair<String, Any?>): FakeSharedPreferences =
        FakeSharedPreferences(linkedMapOf(*pairs))

    @Test
    fun prefsKeys_exportableAndMachineLocalAreDisjointAndComplete() {
        // 结构性不变量：这两份名单是"全部 key"的划分，交集必须为空、且必须覆盖所有常量。
        // 曾经正是因为白名单漏项，用户换机恢复后长期记忆与默认会话参数全部消失。
        val exportable = PrefsKeys.EXPORTABLE
        val machineLocal = PrefsKeys.MACHINE_LOCAL

        assertTrue("白名单为空", exportable.isNotEmpty())
        assertEquals("两份名单不应有交集", 0, exportable.intersect(machineLocal.toSet()).size)
        assertEquals("key 不应重复", exportable.size, exportable.distinct().size)

        // 用反射枚举 PrefsKeys 的**全部** const val，不再手抄子集。
        // 曾经这里手抄了 16 个常量，漏掉了后来新增的 AGENT_MODE_ENABLED 与 LEGACY_MESSAGES——
        // 于是「每个 key 都必须被名单覆盖」这条结构性不变量实际只校验那 16 个，
        // 新增 key 忘记归类时测试照样全绿（CI 放行），正是它立项要防的事故形态。
        val legacy = setOf(PrefsKeys.LEGACY_MESSAGES)   // 历史遗留：读取时迁移进 sessions 后删除
        val declared = PrefsKeys::class.java.declaredFields
            .filter { java.lang.reflect.Modifier.isStatic(it.modifiers) }
            .filter { it.type == String::class.java }
            .mapNotNull { runCatching { it.get(null) as? String }.getOrNull() }
            .toSet() - legacy

        val unclassified = declared - exportable.toSet() - machineLocal.toSet()
        assertTrue("这些 key 没被任何名单覆盖（新增 key 时必须归类）: $unclassified", unclassified.isEmpty())

        // 反向：名单里不允许出现 PrefsKeys 中不存在的 key（防止手抄时打错字符）
        val unknown = (exportable.toSet() + machineLocal.toSet()) - declared - legacy
        assertTrue("名单里出现了 PrefsKeys 中不存在的 key: $unknown", unknown.isEmpty())
    }

    @Test
    fun export_includesEveryUserVisibleKey() {
        val p = prefsWith(
            "app_config" to """{"themeId":"ocean"}""",
            "providers" to "[]",
            "sessions" to "[]",
            "role_presets" to "[]",
            "search_config" to "{}",
            "web_fetch_config" to "{}",
            "default_session_settings" to "{}",
            "default_preset_id" to "deep_thinker",
            "memory_store" to "[]",
            "selected_provider" to 1,
            "selected_model" to 2,
            "active_session" to "s1",
            "auto_scroll" to true
        )

        val json = exportAllToJson(p)

        // 每一个面向用户的 key 都必须出现在导出里，漏一个就是一次静默数据丢失
        listOf(
            "app_config", "providers", "sessions", "role_presets",
            "search_config", "web_fetch_config",
            "default_session_settings", "default_preset_id", "memory_store",
            "selected_provider", "selected_model", "active_session", "auto_scroll"
        ).forEach { key ->
            assertTrue("导出缺少 $key", json.contains("\"$key\""))
        }
    }

    @Test
    fun export_excludesMachineLocalState() {
        val p = prefsWith(
            "app_config" to "{}",
            "api_key_stats" to """{"k1":{"status":"INVALID"}}""",
            "app_logs" to "[]",
            "memory_migrated" to true
        )

        val json = exportAllToJson(p)

        assertTrue(json.contains("app_config"))
        assertFalse("密钥状态不应导出", json.contains("api_key_stats"))
        assertFalse("日志不应导出", json.contains("app_logs"))
        assertFalse("迁移哨兵不应导出", json.contains("memory_migrated"))
    }

    @Test
    fun roundTrip_preservesMemoryAndDefaultSessionSettings() {
        val src = prefsWith(
            "app_config" to """{"themeId":"amber","memoryEnabled":true}""",
            "providers" to """[{"name":"DeepSeek","baseUrl":"https://api.deepseek.com","apiKey":"","models":[]}]""",
            "sessions" to "[]",
            "default_session_settings" to """{"temperature":0.3,"maxTokens":2048}""",
            "default_preset_id" to "coder",
            "memory_store" to """[{"id":"mem_1","content":"用户是 Android 开发者","category":"身份"}]""",
            "selected_provider" to 3,
            "selected_model" to 4,
            "active_session" to "s-9",
            "auto_scroll" to false
        )

        val json = exportAllToJson(src)
        val dst = FakeSharedPreferences()
        assertTrue(importAllFromJson(dst, json))

        assertEquals("""{"temperature":0.3,"maxTokens":2048}""", dst.getString("default_session_settings", null))
        assertEquals("coder", dst.getString("default_preset_id", null))
        assertEquals(
            """[{"id":"mem_1","content":"用户是 Android 开发者","category":"身份"}]""",
            dst.getString("memory_store", null)
        )
        assertEquals(3, dst.getInt("selected_provider", 0))
        assertEquals(4, dst.getInt("selected_model", 0))
        assertEquals("s-9", dst.getString("active_session", null))
        assertEquals(false, dst.getBoolean("auto_scroll", true))
    }

    @Test
    fun import_keepsMachineLocalStateInsteadOfWipingIt() {
        val src = prefsWith("app_config" to "{}", "providers" to "[]")
        val json = exportAllToJson(src)

        val dst = prefsWith(
            "api_key_stats" to """{"k1":{"status":"COOLING"}}""",
            "app_logs" to """[{"tag":"streamChat"}]""",
            "memory_migrated" to true
        )

        assertTrue(importAllFromJson(dst, json))

        // 导入不该把本机的密钥冷却状态和日志冲掉——那会让用户莫名其妙重试
        assertEquals("""{"k1":{"status":"COOLING"}}""", dst.getString("api_key_stats", null))
        assertEquals("""[{"tag":"streamChat"}]""", dst.getString("app_logs", null))
        assertEquals(true, dst.getBoolean("memory_migrated", false))
    }

    @Test
    fun import_rejectsGarbageAndLeavesPrefsUntouched() {
        val p = prefsWith("app_config" to """{"themeId":"ocean"}""")

        assertFalse(importAllFromJson(p, "not json at all"))
        assertFalse(importAllFromJson(p, """{"version":0,"data":{}}"""))
        assertFalse(importAllFromJson(p, """{"version":1}"""))

        // 失败必须是原子的：原有数据不能被半覆盖
        assertEquals("""{"themeId":"ocean"}""", p.getString("app_config", null))
    }

    @Test
    fun import_ignoresKeysOutsideWhitelist() {
        val json = """
            {"version":1,"data":{
              "app_config":"{\"themeId\":\"emerald\"}",
              "evil_key":"payload",
              "sessions":"[]"
            }}
        """.trimIndent()

        val dst = FakeSharedPreferences()
        assertTrue(importAllFromJson(dst, json))

        assertEquals("""{"themeId":"emerald"}""", dst.getString("app_config", null))
        assertNull("白名单外的 key 不得写入", dst.getString("evil_key", null))
    }

    @Test
    fun loadSessions_migratesLegacyFlatMessages() {
        val p = prefsWith(
            "messages" to """[{"role":"user","content":"旧数据"}]"""
        )

        val sessions = loadSessions(p)

        assertEquals(1, sessions.size)
        assertEquals("对话 1", sessions[0].title)
        assertEquals(1, sessions[0].messages.size)
        assertEquals("user", sessions[0].messages[0].role)
        assertEquals("旧数据", sessions[0].messages[0].content)
        // 迁移后旧 key 必须被清掉，否则下次启动还会再迁一次
        assertFalse(p.contains("messages"))
    }

    @Test
    fun loadSessions_firstRunCreatesBlankSession() {
        val sessions = loadSessions(FakeSharedPreferences())
        assertEquals(1, sessions.size)
        assertEquals("新对话", sessions[0].title)
        assertNotNull(sessions[0].id)
    }

    @Test
    fun loadProviders_firstRunGivesEmptyDeepSeekSkeleton() {
        val providers = loadProviders(FakeSharedPreferences())
        assertEquals(1, providers.size)
        assertEquals("DeepSeek", providers[0].name)
        assertTrue("模型列表刻意留空，由用户自行导入", providers[0].models.isEmpty())
    }

    @Test
    fun loadProviders_corruptJsonFallsBackInsteadOfCrashing() {
        val p = prefsWith("providers" to "{ this is not json")
        val providers = loadProviders(p)
        assertEquals(1, providers.size)
        assertEquals("DeepSeek", providers[0].name)
    }
}
