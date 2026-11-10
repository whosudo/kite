package com.example.myapp

import com.example.myapp.data.PrefsPresetRepository
import com.example.myapp.data.PresetRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * DTO 往返与预设加载/迁移的 JVM 单元测试。
 *
 * 锁的是两类问题：
 * 1. `ChatSession` 改字段要同步 5 处（构造参数 → Compose 委托 → DTO 字段 → toDto → toSession），
 *    漏一处的症状是"某个设置重启后就丢了"——只在真机上点得出来；
 * 2. 旧版预设（`roleDefinition` 等分栏字段）拼装成 `systemPrompt` 的规则，
 *    以及 `loadCustomPresets` 必须过滤掉内置预设。
 */
class PresetAndSessionDtoTest {

    /** 预设读写现在走接口；假 prefs 包一层即可（仓储只依赖 SharedPreferences）。 */
    private fun repo(p: FakeSharedPreferences): PresetRepository = PrefsPresetRepository(p)

    // ── ChatSession DTO 往返 ──────────────────────────

    @Test
    fun chatSession_roundTrip_preservesEveryField() {
        val original = ChatSession(
            id = "s1",
            title = "测试会话",
            messages = listOf(ChatMessage(role = "user", content = "你好")),
            temperature = 0.42f,
            thinkingMode = ThinkingMode.HIGH,
            maxTokens = 8192,
            followupQuestions = true,
            pinned = true,
            includeSystemTime = false,
            presetId = "deep_thinker",
            sessionSettings = SessionSettings(temperature = 0.1f, agentModeEnabled = false)
        )

        val dto = original.toDto()
        val restored = dto.toSession()

        assertEquals(original.id, restored.id)
        assertEquals(original.title, restored.title)
        assertEquals(original.temperature, restored.temperature, 1e-6f)
        assertEquals(original.thinkingMode, restored.thinkingMode)
        assertEquals(original.maxTokens, restored.maxTokens)
        assertEquals(original.followupQuestions, restored.followupQuestions)
        assertEquals(original.pinned, restored.pinned)
        assertEquals(original.includeSystemTime, restored.includeSystemTime)
        assertEquals(original.presetId, restored.presetId)
        assertEquals(original.sessionSettings, restored.sessionSettings)
        assertEquals(1, restored.messages.size)
        assertEquals("你好", restored.messages[0].content)
    }

    @Test
    fun chatSession_roundTrip_throughGson_preservesEveryField() {
        // 真正落盘的路径是 toDto → Gson → toSession，不是直接对象搬运
        val original = ChatSession(
            id = "s2", title = "落盘",
            messages = listOf(ChatMessage(role = "assistant", content = "回复")),
            thinkingMode = ThinkingMode.MEDIUM,
            presetId = "coder",
            sessionSettings = SessionSettings(agentApprovalPolicy = "all", maxTokens = 4096)
        )

        val json = gson.toJson(original.toDto())
        val restored: ChatSession =
            gson.fromJson(json, ChatSessionDto::class.java).toSession()

        assertEquals("s2", restored.id)
        assertEquals("落盘", restored.title)
        assertEquals(ThinkingMode.MEDIUM, restored.thinkingMode)
        assertEquals("coder", restored.presetId)
        assertEquals("all", restored.sessionSettings.agentApprovalPolicy)
        assertEquals(4096, restored.sessionSettings.maxTokens)
        assertEquals(1, restored.messages.size)
    }

    @Test
    fun chatSession_unknownThinkingMode_fallsBackToOff() {
        // 旧数据里可能是已删除的枚举名，不能因此让整个会话加载失败
        val json = """{"id":"s3","title":"t","thinkingMode":"NONEXISTENT"}"""
        val restored = gson.fromJson(json, ChatSessionDto::class.java).toSession()
        assertEquals(ThinkingMode.OFF, restored.thinkingMode)
    }

    @Test
    fun chatSession_defaults_whenJsonIsEmpty() {
        // Gson 会为缺失字段填 null（它不认 Kotlin 的非空断言）。
        // 早期版本在这里抛 NPE，被 loadSessions 的 try/catch 吞掉后全部会话静默消失。
        val restored = gson.fromJson("{}", ChatSessionDto::class.java).toSession()
        assertTrue("id 必须兜底成非空", restored.id.isNotBlank())
        assertEquals("新对话", restored.title)
        assertEquals(ThinkingMode.OFF, restored.thinkingMode)
        assertTrue(restored.messages.isEmpty())
        assertEquals(defaultSessionSettings, restored.sessionSettings)
    }

    @Test
    fun chatSession_partiallyMissingFields_degradeInsteadOfThrowing() {
        // 手工编辑过的备份 / 旧版本导出常见形态：只有 id 和 title
        val json = """{"id":"s-only","title":"只有标题"}"""
        val restored = gson.fromJson(json, ChatSessionDto::class.java).toSession()
        assertEquals("s-only", restored.id)
        assertEquals("只有标题", restored.title)
        assertTrue(restored.messages.isEmpty())
    }

    @Test
    fun sessionSettings_roundTrip() {
        val s = SessionSettings(
            contextMessageLimit = 12, temperature = 0.9f, topP = 0.5f, maxTokens = 1024,
            streamOutput = false, agentSearchEnabled = false, agentSearchMaxRounds = 3,
            agentModeEnabled = false, agentAppControlEnabled = false,
            agentApprovalPolicy = "auto", includeSystemTime = false
        )
        val restored = gson.fromJson(gson.toJson(s), SessionSettings::class.java)
        assertEquals(s, restored)
    }

    @Test
    fun loadDefaultSessionSettings_missingKeyGivesDefaults() {
        assertEquals(defaultSessionSettings, loadDefaultSessionSettings(FakeSharedPreferences()))
    }

    @Test
    fun loadDefaultSessionSettings_corruptJsonGivesDefaults() {
        val p = FakeSharedPreferences(mapOf("default_session_settings" to "{ broken"))
        assertEquals(defaultSessionSettings, loadDefaultSessionSettings(p))
    }

    @Test
    fun resetDefaultSessionSettings_removesKey() {
        val p = FakeSharedPreferences(mapOf("default_session_settings" to "{}"))
        resetDefaultSessionSettings(p)
        assertTrue(!p.contains("default_session_settings"))
    }

    // ── 预设：内置清单 ────────────────────────────────

    @Test
    fun builtInRolePresets_hasUniqueIdsAndPrompts() {
        assertEquals(56, builtInRolePresets.size)
        assertEquals(builtInRolePresets.size, builtInRolePresets.map { it.id }.distinct().size)
        assertTrue(builtInRolePresets.all { it.isBuiltIn })
        assertTrue("内置预设都必须有系统提示词", builtInRolePresets.all { it.systemPrompt.isNotBlank() })
    }

    // ── 预设：自定义预设的存取 ────────────────────────

    @Test
    fun customPresets_roundTrip() {
        val p = FakeSharedPreferences()
        val preset = PresetTemplate(
            id = "c1", name = "我的预设", category = "自定义", isBuiltIn = false,
            systemPrompt = "你是助手", suggestedTemperature = 0.3f, suggestedMaxTokens = 512
        )

        repo(p).saveCustom(listOf(preset))
        val loaded = repo(p).loadCustom()

        assertEquals(1, loaded.size)
        assertEquals("c1", loaded[0].id)
        assertEquals("我的预设", loaded[0].name)
        assertEquals("你是助手", loaded[0].systemPrompt)
        assertEquals(0.3f, loaded[0].suggestedTemperature!!, 1e-6f)
        assertEquals(512, loaded[0].suggestedMaxTokens!!)
    }

    @Test
    fun loadCustomPresets_filtersOutBuiltIns() {
        val p = FakeSharedPreferences()
        // 老版本会把内置预设一起存进去；加载时必须过滤，否则列表里出现重复角色
        repo(p).saveCustom(
            listOf(
                PresetTemplate(id = "default", name = "智能助手", category = "通用", isBuiltIn = true, systemPrompt = "x"),
                PresetTemplate(id = "mine", name = "我的", category = "自定义", isBuiltIn = false, systemPrompt = "y")
            )
        )
        val loaded = repo(p).loadCustom()
        assertEquals(1, loaded.size)
        assertEquals("mine", loaded[0].id)
    }

    @Test
    fun loadCustomPresets_corruptJsonGivesEmpty() {
        val p = FakeSharedPreferences(mapOf("role_presets" to "not json"))
        assertTrue(repo(p).loadCustom().isEmpty())
    }

    @Test
    fun getAllRolePresets_isBuiltinsPlusCustom() {
        val p = FakeSharedPreferences()
        repo(p).saveCustom(listOf(PresetTemplate(id = "c9", name = "n", category = "c", isBuiltIn = false, systemPrompt = "s")))

        val all = repo(p).all()

        assertEquals(builtInRolePresets.size + 1, all.size)
        assertEquals("c9", all.last().id)
    }

    @Test
    fun findRolePresetById_findsBothBuiltinAndCustom() {
        val p = FakeSharedPreferences()
        repo(p).saveCustom(listOf(PresetTemplate(id = "c8", name = "n", category = "c", isBuiltIn = false, systemPrompt = "s")))

        assertNotNull(repo(p).byId("default"))     // 内置
        assertNotNull(repo(p).byId("c8"))          // 自定义
        assertNull(repo(p).byId("no_such_preset"))
    }

    @Test
    fun copyBuiltInAsCustom_createsEditableClone() {
        val p = FakeSharedPreferences()
        val builtin = builtInRolePresets.first()

        val clone = repo(p).copyBuiltInAsCustom(builtin.id)

        assertNotNull(clone)
        val c = clone!!
        assertEquals(false, c.isBuiltIn)
        assertTrue(c.id.startsWith("custom_"))
        assertTrue(c.id != builtin.id)
        assertEquals(builtin.systemPrompt, c.systemPrompt)
        assertEquals(builtin.name, c.name)
        // 必须真的落盘，否则刷新后就没了
        assertEquals(1, repo(p).loadCustom().size)
    }

    @Test
    fun copyBuiltInAsCustom_unknownIdReturnsNull() {
        assertNull(repo(FakeSharedPreferences()).copyBuiltInAsCustom("nope"))
    }

    // ── 预设：旧版分栏字段迁移 ────────────────────────

    @Test
    fun legacyPreset_assemblesSystemPromptFromSections() {
        val p = FakeSharedPreferences(
            mapOf(
                "role_presets" to """
                [{"id":"old1","name":"旧预设","category":"旧分类","isBuiltIn":false,
                  "roleDefinition":"你是一位翻译官",
                  "impressionOfUser":"用户在学英语",
                  "outputConstraints":"只输出译文",
                  "prohibitedWords":"不要解释",
                  "openingLine":"请给我要翻译的句子"}]
                """.trimIndent()
            )
        )

        val loaded = repo(p).loadCustom()
        assertEquals(1, loaded.size)
        val prompt = loaded[0].systemPrompt

        assertTrue("角色定义要进 prompt", prompt.contains("你是一位翻译官"))
        assertTrue("对用户的印象要带小标题", prompt.contains("【你对用户的印象】"))
        assertTrue(prompt.contains("用户在学英语"))
        assertTrue("输出要求要带小标题", prompt.contains("【输出要求】"))
        assertTrue(prompt.contains("只输出译文"))
        assertTrue("禁止事项要带小标题", prompt.contains("【禁止事项】"))
        assertTrue(prompt.contains("不要解释"))
        // description 留空时从 roleDefinition 截取
        assertTrue(loaded[0].description.isNotBlank())
    }

    @Test
    fun legacyPreset_newSystemPromptWinsOverSections() {
        val p = FakeSharedPreferences(
            mapOf(
                "role_presets" to """
                [{"id":"old2","name":"n","category":"c","isBuiltIn":false,
                  "roleDefinition":"旧的角色定义",
                  "systemPrompt":"新的完整提示词"}]
                """.trimIndent()
            )
        )
        val loaded = repo(p).loadCustom()
        assertEquals("新的完整提示词", loaded[0].systemPrompt)
    }

    @Test
    fun legacyPreset_openingLinesFallBackToOpeningLine() {
        val p = FakeSharedPreferences(
            mapOf(
                "role_presets" to """
                [{"id":"old3","name":"n","category":"c","isBuiltIn":false,"openingLine":"单条开场白"}]
                """.trimIndent()
            )
        )
        val loaded = repo(p).loadCustom()
        assertEquals(listOf("单条开场白"), loaded[0].effectiveOpeningLines())
        assertEquals("单条开场白", loaded[0].openingLine)
    }

    @Test
    fun legacyPreset_openingLinesPreferredOverOpeningLine() {
        val p = FakeSharedPreferences(
            mapOf(
                "role_presets" to """
                [{"id":"old4","name":"n","category":"c","isBuiltIn":false,
                  "openingLine":"旧的单条","openingLines":["新甲","新乙"]}]
                """.trimIndent()
            )
        )
        val loaded = repo(p).loadCustom()
        assertEquals(listOf("新甲", "新乙"), loaded[0].effectiveOpeningLines())
    }

    // ── 角色卡导入 ────────────────────────────────────

    @Test
    fun parseCharaCardV2_extractsAndReplacesMacros() {
        val json = """
            {"spec":"chara_card_v2","data":{
              "name":"小魔女",
              "description":"{{char}} 是一名见习魔女",
              "personality":"调皮",
              "scenario":"魔法学校",
              "system_prompt":"你是 {{char}}，与 {{user}} 对话",
              "first_mes":"你好呀，{{user}}！",
              "mes_example":"",
              "avatar":"file.png"
            }}
        """.trimIndent()

        val preset = parseCharaCardV2(json)

        assertNotNull(preset)
        val p = preset!!
        assertEquals("小魔女", p.name)
        assertEquals(false, p.isBuiltIn)
        assertEquals("🎭 角色扮演", p.category)
        assertTrue("{{char}} 应替换为角色名", p.systemPrompt.contains("你是 小魔女"))
        assertTrue("{{user}} 应替换为 用户", p.systemPrompt.contains("与 用户 对话"))
        assertTrue(p.description.contains("小魔女 是一名见习魔女"))
        assertTrue("开场白也要替换宏", p.openingLine.contains("你好呀，用户"))
        assertEquals(listOf(p.openingLine), p.effectiveOpeningLines())
        assertEquals("file.png", p.avatarPath)
    }

    @Test
    fun parseCharaCardV2_rejectsMalformed() {
        assertNull(parseCharaCardV2("not json"))
        assertNull(parseCharaCardV2("{}"))                                    // 没有 data
        assertNull(parseCharaCardV2("""{"data":{}}"""))                       // 没有 name
    }

    // ── updatedAt 缺失时的降级（侧边栏按它排序）──

    /**
     * 旧 JSON 缺 `updatedAt` 时，DTO 默认值是 **0**（哨兵），`toSession()` 回退到 `createdAt`。
     *
     * 曾经 DTO 的默认值写成 `System.currentTimeMillis()`：老数据缺字段时**所有**会话
     * 都拿到同一个「加载时刻」，于是侧边栏的 updatedAt 倒序退化成列表顺序，
     * 用户会觉得「刚聊过的会话怎么还在下面」。
     */
    @Test
    fun toSession_missingUpdatedAt_fallsBackToCreatedAt() {
        val dto = ChatSessionDto(id = "s1", title = "t", createdAt = 1_700_000_000_000L)
        val session = dto.toSession()
        assertEquals("缺 updatedAt 时应回退到 createdAt", 1_700_000_000_000L, session.updatedAt)
    }

    @Test
    fun toSession_missingBothTimestamps_fallsBackToNow() {
        val before = System.currentTimeMillis()
        val session = ChatSessionDto(id = "s1", title = "t").toSession()
        val after = System.currentTimeMillis()
        // 不能是 0（否则会显示成 1970 年）
        assertTrue("createdAt 不能是 0: ${session.createdAt}", session.createdAt >= before)
        assertTrue("createdAt 不能超过现在", session.createdAt <= after)
        assertEquals("updatedAt 应跟 createdAt 一致", session.createdAt, session.updatedAt)
    }

    @Test
    fun toSession_presentTimestampsPreserved() {
        val dto = ChatSessionDto(
            id = "s1", title = "t",
            createdAt = 1_600_000_000_000L, updatedAt = 1_700_000_000_000L
        )
        val session = dto.toSession()
        assertEquals(1_600_000_000_000L, session.createdAt)
        assertEquals(1_700_000_000_000L, session.updatedAt)
    }

    @Test
    fun dtoRoundTrip_preservesTimestamps() {
        val session = ChatSession(
            id = "s1", title = "t",
            createdAt = 1_600_000_000_000L, updatedAt = 1_700_000_000_000L
        )
        val back = session.toDto().toSession()
        assertEquals(session.createdAt, back.createdAt)
        assertEquals(session.updatedAt, back.updatedAt)
    }
}
