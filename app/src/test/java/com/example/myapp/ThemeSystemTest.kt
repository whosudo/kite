package com.example.myapp

import com.example.myapp.util.hexLuminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Calm Paper 重设计的「可纯 JVM 验证」部分：
 * 十六进制亮度（驱动自定义气泡文字深浅）、主题清单不变量、代码块默认配色。
 *
 * 不测 `calmToneColors` / `CalmSwitchRow` 等 Composable——它们需要 Compose 运行时，
 * 属于 instrumented 范畴。这里只钉住那些「改错了不会报错、只会静默变丑」的纯数据契约。
 */
class ThemeSystemTest {

    // ── hexLuminance：自定义气泡色 → 文字深浅 ──

    @Test
    fun hexLuminance_blackAndWhite() {
        assertEquals(0f, hexLuminance("#000000")!!, 0.001f)
        assertEquals(1f, hexLuminance("#FFFFFF")!!, 0.001f)
    }

    @Test
    fun hexLuminance_hashOptional() {
        assertEquals(hexLuminance("#FF0000"), hexLuminance("FF0000"))
    }

    @Test
    fun hexLuminance_shortFormExpands() {
        assertEquals(hexLuminance("#FFFFFF"), hexLuminance("#fff"))
        assertEquals(hexLuminance("#000000"), hexLuminance("#000"))
    }

    @Test
    fun hexLuminance_argbIgnoresAlpha() {
        // #AARRGGBB：只取后 6 位，alpha 不影响亮度判定
        assertEquals(hexLuminance("#FFFFFF"), hexLuminance("#80FFFFFF"))
        assertEquals(hexLuminance("#000000"), hexLuminance("#00000000"))
    }

    @Test
    fun hexLuminance_paleIndigoIsLight() {
        // calm 主题的用户气泡底色，必须判为「浅」→ 文字用深色
        val lum = hexLuminance("#EDEDFC")
        assertNotNull(lum)
        assertTrue("浅色气泡应判为 luminance>0.5，实际=$lum", lum!! > 0.5f)
    }

    @Test
    fun hexLuminance_darkNavyIsDark() {
        val lum = hexLuminance("#1B1C20")
        assertNotNull(lum)
        assertTrue("深色气泡应判为 luminance<=0.5，实际=$lum", lum!! <= 0.5f)
    }

    @Test
    fun hexLuminance_invalidReturnsNull() {
        for (bad in listOf("", "xyz", "#12345", "#GGGGGG", "12", "#12")) {
            assertNull("「$bad」应判为无法解析", hexLuminance(bad))
        }
    }

    @Test
    fun hexLuminance_monotonic() {
        // 越亮的灰阶亮度越大，保证阈值 0.5 判定不会乱跳
        val grays = listOf("#000000", "#404040", "#808080", "#C0C0C0", "#FFFFFF")
        val lums = grays.map { hexLuminance(it)!! }
        lums.zipWithNext().forEach { (a, b) ->
            assertTrue("亮度应单调递增: $a -> $b", b > a)
        }
    }

    // ── 主题清单不变量 ──

    @Test
    fun themePresets_containCalmAndAllOriginals() {
        val ids = themePresets.map { it.id }
        for (id in listOf("calm", "purple", "ocean", "emerald", "amber", "twilight", "charcoal")) {
            assertTrue("主题清单应包含 $id，实际=$ids", id in ids)
        }
    }

    @Test
    fun themePresets_idsAreUnique() {
        val ids = themePresets.map { it.id }
        assertEquals("主题 id 不能重复：$ids", ids.size, ids.distinct().size)
    }

    @Test
    fun themePresets_everyPresetHasNameAndPrimary() {
        for (p in themePresets) {
            assertTrue("主题 ${p.id} 缺少名称", p.name.isNotBlank())
            assertTrue("主题 ${p.id} 缺少浅色主色", p.lightPrimary.isNotBlank())
            assertTrue("主题 ${p.id} 缺少深色主色", p.darkPrimary.isNotBlank())
        }
    }

    @Test
    fun appConfig_defaultsToCalmWithoutDynamicColor() {
        // 重设计后全新安装的默认值：calm + 关闭动态取色（否则主色被系统取色覆盖）
        val cfg = AppConfig()
        assertEquals("calm", cfg.themeId)
        assertEquals(false, cfg.useDynamicColor)
    }

    // ── 代码块默认配色 ──

    @Test
    fun codeBlockDarkPreset_isNeutralNotNavy() {
        // 重设计把默认深色代码块从 navy(#1A1A2E) 改为中性炭黑，避免在纸白底上过重、色相打架
        val dark = codeBlockPresets["dark"]
        assertNotNull(dark)
        assertEquals("#1B1C20", dark!!.bg)
        assertTrue("深色代码块文字应足够亮", hexLuminance(dark.text)!! > 0.7f)
    }

    @Test
    fun resolveCodeBlockColors_usesCustomWhenPresetIsCustom() {
        val cfg = AppConfig().copy(
            codeBlockPreset = "custom",
            codeBlockBgColor = "#123456",
            codeBlockHeaderColor = "#654321",
            codeBlockTextColor = "#ABCDEF"
        )
        val colors = resolveCodeBlockColors(cfg)
        assertEquals("#123456", colors.bg)
        assertEquals("#654321", colors.header)
        assertEquals("#ABCDEF", colors.text)
    }

    @Test
    fun resolveCodeBlockColors_usesPresetWhenKnown() {
        val colors = resolveCodeBlockColors(AppConfig().copy(codeBlockPreset = "monokai"))
        assertEquals(codeBlockPresets["monokai"]!!.bg, colors.bg)
    }
}
