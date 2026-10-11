package com.example.myapp.data

import com.example.myapp.FakeSharedPreferences
import com.example.myapp.PresetTemplate
import com.example.myapp.builtInRolePresets
import com.example.myapp.gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `PresetRepository` 的契约回归。
 *
 * 这个接口是"ui/ 不碰 SharedPreferences"这条约定的落点——界面只依赖它，
 * 所以它必须能在 JVM 上被一个假件测透，否则那条约定了也白定。
 *
 * 重点钉三件事：
 *  1. 旧版 JSON（分栏字段）拼 `systemPrompt` 的规则——这是**历史数据的解释**，
 *     按新版的字段含义去"简化"它就会让老用户的预设内容静默丢失；
 *  2. `byId` 查不到时返回 null 而不是默认预设——调用方要能区分"没找到"；
 *  3. 内置与自定义的边界：内置不可改，`loadCustom` 必须把内置滤掉。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class PresetRepositoryTest {

    private fun repo(): PrefsPresetRepository =
        PrefsPresetRepository(FakeSharedPreferences())

    private fun custom(id: String, name: String = "n", prompt: String = "s") =
        PresetTemplate(id = id, name = name, category = "c", isBuiltIn = false, systemPrompt = prompt)

    // ── 基本往返 ──

    @Test
    fun loadCustom_emptyByDefault() {
        assertTrue(repo().loadCustom().isEmpty())
    }

    @Test
    fun saveAndLoadCustom_roundTrip() {
        val r = repo()
        r.saveCustom(listOf(custom("c1", "我的预设")))

        val loaded = r.loadCustom()
        assertEquals(1, loaded.size)
        assertEquals("c1", loaded[0].id)
        assertEquals("我的预设", loaded[0].name)
        assertFalse("自定义预设必须标记为非内置", loaded[0].isBuiltIn)
    }

    @Test
    fun loadCustom_filtersOutBuiltIns() {
        // 老版本会把内置预设一起存进去；不滤掉列表里就出现重复角色
        val p = FakeSharedPreferences()
        p.edit().putString(
            PrefsKeys.ROLE_PRESETS,
            gson.toJson(listOf(builtInRolePresets.first(), custom("mine")))
        ).apply()

        val loaded = PrefsPresetRepository(p).loadCustom()
        assertEquals(1, loaded.size)
        assertEquals("mine", loaded[0].id)
    }

    @Test
    fun loadCustom_corruptJsonGivesEmpty() {
        val p = FakeSharedPreferences()
        p.edit().putString(PrefsKeys.ROLE_PRESETS, "not json at all").apply()
        assertTrue("坏 JSON 必须降级成空列表，而不是抛异常", PrefsPresetRepository(p).loadCustom().isEmpty())
    }

    // ── all / byId ──

    @Test
    fun all_isBuiltinsPlusCustom() {
        val r = repo()
        r.saveCustom(listOf(custom("c9")))

        val all = r.all()
        assertEquals(builtInRolePresets.size + 1, all.size)
        assertEquals("c9", all.last().id)
    }

    @Test
    fun byId_findsBothBuiltinAndCustom() {
        val r = repo()
        r.saveCustom(listOf(custom("c8")))
        assertNotNull(r.byId(builtInRolePresets.first().id))   // 内置
        assertNotNull(r.byId("c8"))                           // 自定义
    }

    @Test
    fun byId_missingReturnsNullNotDefault() {
        // 契约重点：调用方要能区分"没这个预设"和"用默认预设"
        val r = repo()
        r.saveCustom(listOf(custom("c1")))
        assertNull(r.byId("不存在"))
        assertNotNull(r.byId("c1"))
    }

    // ── 默认预设 id ──

    @Test
    fun defaultPresetId_emptyUntilSet() {
        assertEquals("", repo().defaultPresetId())
    }

    @Test
    fun defaultPresetId_roundTrip() {
        val r = repo()
        r.setDefaultPresetId("abc")
        assertEquals("abc", r.defaultPresetId())
    }

    // ── 复制内置为自定义 ──

    @Test
    fun copyBuiltInAsCustom_createsEditableClone() {
        val r = repo()
        val builtin = builtInRolePresets.first()

        val clone = r.copyBuiltInAsCustom(builtin.id)

        assertNotNull(clone)
        val c = clone!!
        assertFalse("副本必须可编辑", c.isBuiltIn)
        assertTrue(c.id.startsWith("custom_"))
        assertTrue(c.id != builtin.id)
        assertEquals(builtin.systemPrompt, c.systemPrompt)
        assertEquals(builtin.name, c.name)
        assertEquals("必须真的落盘，否则刷新后就没了", 1, r.loadCustom().size)
    }

    @Test
    fun copyBuiltInAsCustom_unknownIdReturnsNull() {
        val r = repo()
        assertNull(r.copyBuiltInAsCustom("nope"))
        assertTrue("失败时不该留下半条数据", r.loadCustom().isEmpty())
    }

    // ── 旧版 JSON 的 systemPrompt 拼装规则 ──

    /** 把若干"旧版预设"（分栏字段形态）按磁盘上的真实形状写进假 prefs。
     *
     * 注意必须是 **JSON 数组**：`loadCustom` 按 `List<_LegacyPreset>` 反序列化。
     * 存成单个对象会让 Gson 抛"Expected BEGIN_ARRAY"，被 catch 吞成空列表
     * ——那正是"预设莫名全丢了"在磁盘上的样子。
     */
    private fun rawPutLegacy(vararg legacy: Map<String, Any>): PrefsPresetRepository {
        val p = FakeSharedPreferences()
        p.edit().putString(PrefsKeys.ROLE_PRESETS, gson.toJson(legacy.toList())).apply()
        return PrefsPresetRepository(p)
    }

    @Test
    fun legacyFields_assembleSystemPrompt() {
        // 老数据里 systemPrompt 为空，靠分栏字段拼出来
        val r = rawPutLegacy(
            mapOf(
                "id" to "old1", "name" to "老预设", "category" to "旧", "isBuiltIn" to false,
                "roleDefinition" to "你是翻译官",
                "impressionOfUser" to "用户是初学者",
                "outputConstraints" to "只输出译文",
                "prohibitedWords" to "不要解释",
                "openingLine" to "你好"
            )
        )

        val loaded = r.loadCustom().single()
        val prompt = loaded.systemPrompt
        assertTrue("角色定义必须进 prompt", prompt.contains("你是翻译官"))
        assertTrue("对用户的印象必须带标题", prompt.contains("【你对用户的印象】\n用户是初学者"))
        assertTrue("输出要求必须带标题", prompt.contains("【输出要求】\n只输出译文"))
        assertTrue("禁止事项必须带标题", prompt.contains("【禁止事项】\n不要解释"))
        assertEquals("老数据的单条 openingLine 要变成 openingLines", listOf("你好"), loaded.openingLines)
    }

    @Test
    fun legacyFields_newSystemPromptWins() {
        // 新字段有值时不应被旧字段拼装覆盖
        val r = rawPutLegacy(
            mapOf(
                "id" to "x", "name" to "n", "category" to "c", "isBuiltIn" to false,
                "systemPrompt" to "新的", "roleDefinition" to "旧的"
            )
        )

        assertEquals("新的", r.loadCustom().single().systemPrompt)
    }

    @Test
    fun legacyFields_openingLinesTakesPrecedenceOverOpeningLine() {
        val r = rawPutLegacy(
            mapOf(
                "id" to "x", "name" to "n", "category" to "c", "isBuiltIn" to false,
                "openingLine" to "单条", "openingLines" to listOf("A", "B")
            )
        )

        assertEquals(listOf("A", "B"), r.loadCustom().single().openingLines)
    }

    /**
     * 反过来的守卫：存成**单个对象**而不是数组时，必须降级成空列表。
     *
     * 这不是"允许坏数据"，而是钉住 catch 分支真的在工作——否则哪天有人把
     * try/catch 去掉，用户的一个坏 JSON 就会让整个预设列表崩掉。
     */
    @Test
    fun nonArrayJson_degradesToEmptyList() {
        val p = FakeSharedPreferences()
        p.edit().putString(PrefsKeys.ROLE_PRESETS, gson.toJson(mapOf("id" to "x", "isBuiltIn" to false))).apply()

        assertTrue(
            "形状不对的 JSON 必须降级为空，而不是抛异常",
            PrefsPresetRepository(p).loadCustom().isEmpty()
        )
    }
}
