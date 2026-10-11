package com.example.myapp

import com.example.myapp.data.PrefsKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 新建会话的字段来源回归。
 *
 * 项目里有四个"新建对话"入口（清空所有对话 / 侧边栏 / 顶栏 / agent 的 create_session），
 * 过去每个入口各写一遍十几个字段的兜底。三处 UI 入口的规则相同，
 * agent 那处**刻意不同**——这类"看起来一样其实不一样"的逻辑最容易被
 * 后来者顺手统一，然后把 agent 的行为改坏，所以用测试把差异钉住。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class NewSessionFactoryTest {

    /** 取一个内置预设当夹具（内置预设不依赖 prefs，稳定）。 */
    private val preset = builtInRolePresets.first()

    private fun prefsWithDefaultPreset(id: String) =
        FakeSharedPreferences(mapOf(PrefsKeys.DEFAULT_PRESET_ID to id))

    private fun prefsWithDefaultSettings(s: SessionSettings) =
        FakeSharedPreferences(mapOf(PrefsKeys.DEFAULT_SESSION_SETTINGS to gson.toJson(s)))

    // ── buildNewSession：三处 UI 入口共用的规则 ──

    @Test
    fun build_prefersGlobalDefaultPreset() {
        val prefs = prefsWithDefaultPreset(preset.id)
        val active = ChatSession(id = "a", presetId = "另一个预设")
        val s = buildNewSession(prefs, active)
        assertEquals("全局默认预设优先于当前会话预设", preset.id, s.presetId)
    }

    @Test
    fun build_fallsBackToActivePresetWhenNoGlobalDefault() {
        val prefs = FakeSharedPreferences()
        val active = ChatSession(id = "a", presetId = preset.id)
        val s = buildNewSession(prefs, active)
        assertEquals("无全局默认时回退到当前会话预设", preset.id, s.presetId)
    }

    @Test
    fun build_emptyPresetWhenNeitherAvailable() {
        val s = buildNewSession(FakeSharedPreferences(), null)
        assertEquals("两者都没有时预设为空", "", s.presetId)
    }

    @Test
    fun build_inheritsParamsFromActiveSession() {
        val active = ChatSession(
            id = "a",
            temperature = 1.3f,
            maxTokens = 4096,
            followupQuestions = true,
            includeSystemTime = false
        )
        val s = buildNewSession(FakeSharedPreferences(), active)
        assertEquals(1.3f, s.temperature, 0.001f)
        assertEquals(4096, s.maxTokens)
        assertTrue("应继承追问开关", s.followupQuestions)
        assertFalse("应继承系统时间开关", s.includeSystemTime)
    }

    @Test
    fun build_fallsBackToDefaultSettingsWhenNoActive() {
        val ds = SessionSettings(temperature = 0.9f, maxTokens = 8192, includeSystemTime = false)
        val s = buildNewSession(prefsWithDefaultSettings(ds), null)
        assertEquals(0.9f, s.temperature, 0.001f)
        assertEquals(8192, s.maxTokens)
        assertFalse("应取默认设置里的系统时间开关", s.includeSystemTime)
        assertEquals("sessionSettings 应整份取默认设置", ds, s.sessionSettings)
    }

    @Test
    fun build_thinkingModeInheritedButDefaultsToOff() {
        // 默认设置里没有 thinkingMode 这一项，所以无当前会话时只能是 OFF
        val active = ChatSession(id = "a", thinkingMode = ThinkingMode.HIGH)
        assertEquals(ThinkingMode.HIGH, buildNewSession(FakeSharedPreferences(), active).thinkingMode)
        assertEquals(
            "无当前会话时 thinkingMode 只能是 OFF",
            ThinkingMode.OFF,
            buildNewSession(FakeSharedPreferences(), null).thinkingMode
        )
    }

    @Test
    fun build_followupDefaultsFalseNotFromSettings() {
        // SessionSettings 里没有 followupQuestions 字段，所以兜底是 false 而非默认设置里的值
        val ds = SessionSettings()
        val s = buildNewSession(prefsWithDefaultSettings(ds), null)
        assertFalse(s.followupQuestions)
    }

    @Test
    fun build_eachCallGetsFreshId() {
        val prefs = FakeSharedPreferences()
        val a = buildNewSession(prefs, null)
        val b = buildNewSession(prefs, null)
        assertFalse("每次新建必须是不同 id", a.id == b.id)
    }

    @Test
    fun build_customTitle() {
        val s = buildNewSession(FakeSharedPreferences(), null, title = "我的会话")
        assertEquals("我的会话", s.title)
    }

    // ── buildAgentNewSession：刻意不同的规则 ──

    @Test
    fun agent_doesNotInheritFromActiveSession() {
        // agent 看不到"当前会话参数"，继承会让模型无法预测新会话的样子。
        // 注意这个函数**没有 activeSession 参数**——编译期就杜绝了继承的可能。
        val s = buildAgentNewSession(FakeSharedPreferences())
        assertEquals("agent 不该继承 temperature", 0.7f, s.temperature, 0.001f)
        assertEquals("agent 不该继承 maxTokens", 32768, s.maxTokens)
        assertFalse("agent 不该继承追问开关", s.followupQuestions)
    }

    @Test
    fun agent_takesGlobalDefaultSettings() {
        val ds = SessionSettings(temperature = 0.4f, maxTokens = 2048)
        val s = buildAgentNewSession(prefsWithDefaultSettings(ds), title = "x")
        assertEquals(0.4f, s.temperature, 0.001f)
        assertEquals(2048, s.maxTokens)
    }

    @Test
    fun agent_resolvesPresetById() {
        val prefs = prefsWithDefaultPreset(preset.id)
        val s = buildAgentNewSession(prefs, title = "x", presetArg = preset.id)
        assertEquals(preset.id, s.presetId)
    }

    @Test
    fun agent_resolvesPresetByName() {
        val s = buildAgentNewSession(FakeSharedPreferences(), title = "x", presetArg = preset.name)
        assertEquals("按名称也能定位预设", preset.id, s.presetId)
    }

    @Test
    fun agent_unknownPresetFallsBackToGlobalDefault() {
        val prefs = prefsWithDefaultPreset(preset.id)
        val s = buildAgentNewSession(prefs, title = "x", presetArg = "不存在的预设")
        assertEquals("指定不到时回退到全局默认预设", preset.id, s.presetId)
    }

    @Test
    fun agent_noPresetArgUsesGlobalDefault() {
        val prefs = prefsWithDefaultPreset(preset.id)
        val s = buildAgentNewSession(prefs, title = "x", presetArg = null)
        assertEquals(preset.id, s.presetId)
    }

    @Test
    fun agent_thinkingModeAlwaysOff() {
        // agent 路径从不设置 thinkingMode，所以恒为默认值 OFF
        val s = buildAgentNewSession(FakeSharedPreferences())
        assertEquals(ThinkingMode.OFF, s.thinkingMode)
    }

    // ── openingLineForNewSession：开场白 ──

    @Test
    fun opening_returnsAssistantMessageWhenPresetHasLines() {
        // 找一个确实有开场语的内置预设；没有就跳过（内置预设数据可能变）
        val withLines = builtInRolePresets.firstOrNull { it.effectiveOpeningLines().isNotEmpty() }
        if (withLines == null) return
        val msg = openingLineForNewSession(FakeSharedPreferences(), withLines.id)
        assertNotNull("有开场语的预设应产出消息", msg)
        assertEquals("assistant", msg!!.role)
        assertTrue(msg.content.isNotEmpty())
        assertTrue(
            "开场白必须来自预设的清单",
            withLines.effectiveOpeningLines().contains(msg.content)
        )
    }

    @Test
    fun opening_nullWhenPresetNotFound() {
        assertNull("预设不存在时不该有开场白", openingLineForNewSession(FakeSharedPreferences(), "no_such_id"))
    }

    @Test
    fun opening_nullWhenPresetHasNoLines() {
        val noLines = builtInRolePresets.firstOrNull { it.effectiveOpeningLines().isEmpty() }
        if (noLines == null) return
        assertNull(openingLineForNewSession(FakeSharedPreferences(), noLines.id))
    }

    @Test
    fun opening_nullWhenPresetIdEmpty() {
        assertNull("空 presetId 不该崩", openingLineForNewSession(FakeSharedPreferences(), ""))
    }

    @Test
    fun opening_randomizesAcrossCalls() {
        // 每次新建都应重新随机，不能被缓存。用有多条开场语的预设验证
        val multi = builtInRolePresets.firstOrNull { it.effectiveOpeningLines().size > 1 } ?: return
        val seen = (1..60).mapNotNull { openingLineForNewSession(FakeSharedPreferences(), multi.id)?.content }
            .toSet()
        assertTrue("多条开场语应能随机到不同条（实测 ${seen.size} 种）", seen.size > 1)
    }

    // ── 四个入口的组合行为 ──

    @Test
    fun combined_newSessionWithOpeningIsConsistent() {
        val prefs = prefsWithDefaultPreset(preset.id)
        val s = buildNewSession(prefs, null)
        val opening = openingLineForNewSession(prefs, s.presetId)
        // 开场白的有无取决于预设本身，但**不允许出现"预设存在却没有开场白且 presetId 也对不上"**
        assertEquals("开场白必须按新会话的 presetId 取", preset.id, s.presetId)
        if (opening != null) {
            assertTrue(preset.effectiveOpeningLines().contains(opening.content))
        }
    }
}
