package com.example.myapp.agent

import com.example.myapp.AppConfig
import com.example.myapp.FakeChatCoreStore
import com.example.myapp.FakeSharedPreferences
import com.example.myapp.SearchConfig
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * `AppControlTools` 的主题外观类（4 个工具）JVM 回归。
 *
 * 这 4 个工具只经 `ctx.getAppConfig()` / `ctx.applyAppConfig()` 两个 lambda 碰配置，
 * 不碰网络、不碰 SharedPreferences，因此可以用可变 `AppConfig` 完整驱动。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppControlToolsTest {

    /** 可变的 AppConfig 持有者，模拟 MainActivity 的状态。 */
    private class ConfigHolder {
        var current: AppConfig = AppConfig()
        var applyCount: Int = 0
            private set

        fun apply(cfg: AppConfig) {
            current = cfg
            applyCount++
        }
    }

    private lateinit var holder: ConfigHolder

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        holder = ConfigHolder()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun ctx() = ToolContext(
        prefs = FakeSharedPreferences(),
        store = FakeChatCoreStore(),
        sessionId = "s1",
        searchConfig = SearchConfig(),
        getAppConfig = { holder.current },
        applyAppConfig = { holder.apply(it) }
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

    // ── list_themes ──

    @Test
    fun listThemes_listsAllPresetsAndCurrentState() = runTest {
        val r = ListThemesTool().execute(args(), ctx())
        assertTrue(r.success)
        // 6 套内置主题都要列出
        for (id in listOf("purple", "ocean", "emerald", "amber", "twilight", "charcoal")) {
            assertTrue("应包含主题 $id: ${r.content}", r.content.contains("id=$id"))
        }
        assertTrue("应报告当前主题: ${r.content}", r.content.contains("当前主题 id=purple"))
    }

    @Test
    fun listThemes_reportsDarkModeState() = runTest {
        holder.current = holder.current.copy(isDarkMode = true)
        val r = ListThemesTool().execute(args(), ctx())
        assertTrue("深色模式应被报告: ${r.content}", r.content.contains("深色"))
    }

    @Test
    fun listThemes_reportsFollowSystem() = runTest {
        holder.current = holder.current.copy(followSystemTheme = true)
        val r = ListThemesTool().execute(args(), ctx())
        assertTrue("跟随系统应被报告: ${r.content}", r.content.contains("跟随系统"))
    }

    // ── set_theme ──

    @Test
    fun setTheme_byId_switchesAndDisablesDynamicColor() = runTest {
        // 预设备 dynamic color 开着，切主题必须关掉它，否则主色被系统取色覆盖
        holder.current = holder.current.copy(useDynamicColor = true)
        val r = SetThemeTool().execute(args("theme_id" to "ocean"), ctx())
        assertTrue(r.success)
        assertEquals("ocean", holder.current.themeId)
        assertFalse("切内置主题应关闭动态取色", holder.current.useDynamicColor)
        assertEquals(1, holder.applyCount)
    }

    @Test
    fun setTheme_byName_switches() = runTest {
        val r = SetThemeTool().execute(args("theme_id" to "经典紫"), ctx())
        assertTrue(r.success)
        assertEquals("purple", holder.current.themeId)
    }

    @Test
    fun setTheme_unknownId_failsWithoutApplying() = runTest {
        val before = holder.current
        val r = SetThemeTool().execute(args("theme_id" to "nope"), ctx())
        assertFalse(r.success)
        assertTrue("应列出可用主题: ${r.content}", r.content.contains("可用"))
        assertEquals("失败不该改配置", before, holder.current)
        assertEquals(0, holder.applyCount)
    }

    @Test
    fun setTheme_missingParam_fails() = runTest {
        val r = SetThemeTool().execute(args(), ctx())
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 theme_id"))
    }

    // ── set_dark_mode ──

    @Test
    fun setDarkMode_dark_setsFlags() = runTest {
        holder.current = holder.current.copy(useDynamicColor = true)
        val r = SetDarkModeTool().execute(args("mode" to "dark"), ctx())
        assertTrue(r.success)
        assertTrue(holder.current.isDarkMode)
        assertFalse("切明暗应关闭跟随系统", holder.current.followSystemTheme)
        assertFalse("切明暗应关闭动态取色", holder.current.useDynamicColor)
        assertTrue(r.content.contains("深色"))
    }

    @Test
    fun setDarkMode_light_clearsDark() = runTest {
        holder.current = holder.current.copy(isDarkMode = true)
        SetDarkModeTool().execute(args("mode" to "light"), ctx())
        assertFalse(holder.current.isDarkMode)
        assertFalse(holder.current.followSystemTheme)
    }

    @Test
    fun setDarkMode_system_setsFollowSystem() = runTest {
        val r = SetDarkModeTool().execute(args("mode" to "system"), ctx())
        assertTrue(r.success)
        assertTrue(holder.current.followSystemTheme)
        assertTrue(r.content.contains("跟随系统"))
    }

    @Test
    fun setDarkMode_isCaseInsensitive() = runTest {
        SetDarkModeTool().execute(args("mode" to "DARK"), ctx())
        assertTrue("mode 应大小写不敏感", holder.current.isDarkMode)
    }

    @Test
    fun setDarkMode_unknownMode_fallsBackToSystem() = runTest {
        // 文档只声明 dark/light/system；未声明值走 else 分支（跟随系统）而非报错
        val r = SetDarkModeTool().execute(args("mode" to "bogus"), ctx())
        assertTrue("未声明值不该报错: ${r.content}", r.success)
        assertTrue(holder.current.followSystemTheme)
    }

    @Test
    fun setDarkMode_missingParam_fails() = runTest {
        val r = SetDarkModeTool().execute(args(), ctx())
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 mode"))
    }

    // ── set_accent_color ──

    @Test
    fun setAccentColor_validHex_setsCustomTheme() = runTest {
        val r = SetAccentColorTool().execute(args("color" to "#7C4DFF"), ctx())
        assertTrue(r.success)
        assertEquals("custom", holder.current.themeId)
        assertEquals("#7C4DFF", holder.current.customPrimary)
        assertFalse("自定义主色应关闭动态取色", holder.current.useDynamicColor)
    }

    @Test
    fun setAccentColor_withoutHash_isAccepted() = runTest {
        val r = SetAccentColorTool().execute(args("color" to "7C4DFF"), ctx())
        assertTrue(r.success)
        assertEquals("#7C4DFF", holder.current.customPrimary)
    }

    @Test
    fun setAccentColor_lowercaseHex_isUpperCased() = runTest {
        SetAccentColorTool().execute(args("color" to "#abcdef"), ctx())
        assertEquals("#ABCDEF", holder.current.customPrimary)
    }

    @Test
    fun setAccentColor_malformed_failsWithoutApplying() = runTest {
        val before = holder.current
        for (bad in listOf("xyz", "#12345", "#1234567", "#GGGGGG", "")) {
            val r = SetAccentColorTool().execute(args("color" to bad), ctx())
            assertFalse("「$bad」应被判为无效: ${r.content}", r.success)
            assertEquals("失败不该改配置", before, holder.current)
        }
        assertEquals(0, holder.applyCount)
    }

    @Test
    fun setAccentColor_missingParam_fails() = runTest {
        val r = SetAccentColorTool().execute(args(), ctx())
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 color"))
    }

    // ── 风险等级（驱动审批门）──

    @Test
    fun riskLevels_driveApprovalGate() {
        // list_themes 是只读；三个写操作是 LOW（可逆）
        assertEquals("list_themes 应为只读", RiskLevel.READ, ListThemesTool().risk)
        for (t in listOf(SetThemeTool(), SetDarkModeTool(), SetAccentColorTool())) {
            assertEquals("${t.name} 应为 LOW", RiskLevel.LOW, t.risk)
        }
        // 只读在两种确认策略下都不该被拦
        assertFalse("只读不该被 CONFIRM_ALL 拦",
            ApprovalPolicy.CONFIRM_ALL.requiresConfirmation(ListThemesTool().risk))
        // LOW 可逆：默认策略放行，全确认策略才拦
        assertFalse("可逆操作不该被默认策略拦",
            ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(SetThemeTool().risk))
        assertTrue("可逆操作在 CONFIRM_ALL 下应被拦",
            ApprovalPolicy.CONFIRM_ALL.requiresConfirmation(SetThemeTool().risk))

        for (t in listOf(ListThemesTool(), SetThemeTool(), SetDarkModeTool(), SetAccentColorTool())) {
            assertEquals("${t.name} 分组应为 THEME", ToolGroup.THEME, t.group)
            assertNotNull(t.toDefinition().function.name)
        }
    }
}
