package com.example.myapp

import com.example.myapp.data.PrefsKeys
import com.example.myapp.data.PrefsPresetRepository
import com.example.myapp.data.PresetRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 下标与顺序语义的回归。
 *
 * 这一类函数的返回值是"指向谁"而不是"算出什么"，错了往往不报错、
 * 只表现为静默的错位（当前模型被换掉、思考模式跳过一档）。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class IndexSemanticsTest {

    // ── remapModelIndex：模型列表增删后的下标重映射 ──

    @Test
    fun remap_emptyList_yieldsZero() {
        assertEquals(0, remapModelIndex("m2", 3, emptyList()))
    }

    @Test
    fun remap_prefersIdLookup() {
        // 删掉了排在前面的模型，下标整体前移；按 id 找到正确的新位置
        val newModels = listOf("m2", "m3", "m4")
        assertEquals("按 id 定位最忠实于用户意图", 1, remapModelIndex("m3", 0, newModels))
    }

    @Test
    fun remap_idGone_clampsToLast() {
        val newModels = listOf("m2", "m3")
        assertEquals("旧下标越界时夹到最后一个", 1, remapModelIndex("已删除", 5, newModels))
    }

    @Test
    fun remap_idGone_keepsValidIndex() {
        val newModels = listOf("m2", "m3", "m4")
        assertEquals("下标仍合法时保持不动", 1, remapModelIndex("已删除", 1, newModels))
    }

    @Test
    fun remap_nullPrevId_skipsIdLookup() {
        // 原本就没选中模型（prevModelId 为 null）时不能靠 id，只做越界夹紧
        val newModels = listOf("m2", "m3")
        assertEquals("下标合法时保持", 1, remapModelIndex(null, 1, newModels))
        assertEquals("越界则夹到 lastIndex=1", 1, remapModelIndex(null, 9, newModels))
    }

    @Test
    fun remap_noChange_keepsIndex() {
        val models = listOf("m1", "m2", "m3")
        assertEquals(1, remapModelIndex("m2", 1, models))
    }

    @Test
    fun remap_deletingEarlierModel_movesBack() {
        // 关键场景：models = [a,b,c]，选中 c(下标2)；设置里删掉 a
        val newModels = listOf("b", "c")
        assertEquals("删掉前一个模型，选中项应从 2 变成 1", 1, remapModelIndex("c", 2, newModels))
    }

    @Test
    fun remap_deletingLaterModel_keepsIndex() {
        val newModels = listOf("a", "b")   // 从 [a,b,c] 删掉 c
        assertEquals(0, remapModelIndex("a", 0, newModels))
    }

    // ── nextThinkingMode：循环切换 ──

    @Test
    fun nextMode_cyclesThroughAll() {
        // 声明序 OFF → LOW → MEDIUM → HIGH → MAX → OFF
        assertEquals(ThinkingMode.LOW, nextThinkingMode(ThinkingMode.OFF))
        assertEquals(ThinkingMode.MEDIUM, nextThinkingMode(ThinkingMode.LOW))
        assertEquals(ThinkingMode.HIGH, nextThinkingMode(ThinkingMode.MEDIUM))
        assertEquals(ThinkingMode.MAX, nextThinkingMode(ThinkingMode.HIGH))
    }

    @Test
    fun nextMode_wrapsAround() {
        assertEquals("最后一个之后回到第一个", ThinkingMode.OFF, nextThinkingMode(ThinkingMode.MAX))
    }

    @Test
    fun thinkingMode_hasFiveLevelsInRisingOrder() {
        // UI 上的文案：思考关闭 / 思考低 / 思考中 / 思考高 / 思考最高
        assertEquals(
            listOf("关闭", "低", "中", "高", "最高"),
            ThinkingMode.values().map { it.label }
        )
        // 预算与 effort 必须随档位单调不降（否则「最高」反而比「高」省）
        val budgets = ThinkingMode.values().map { thinkingBudget(it) }
        assertEquals("预算应随档位单调不降", budgets.sorted(), budgets)
        assertEquals("最高档必须严格大于高档", true, thinkingBudget(ThinkingMode.MAX) > thinkingBudget(ThinkingMode.HIGH))
        val efforts = ThinkingMode.values().map { thinkingEffort(it) }
        assertEquals(listOf("none", "low", "medium", "high", "high"), efforts)
    }

    @Test
    fun nextMode_fullCycleReturnsToStart() {
        var m = ThinkingMode.OFF
        repeat(ThinkingMode.values().size) { m = nextThinkingMode(m) }
        assertEquals("走完一圈应回到起点", ThinkingMode.OFF, m)
    }

    @Test
    fun nextMode_visitsEveryValue() {
        // 循环必须不漏项：从任一起点走 size-1 步应走完所有值
        val seen = mutableSetOf<ThinkingMode>()
        var m = ThinkingMode.OFF
        repeat(ThinkingMode.values().size) {
            seen.add(m)
            m = nextThinkingMode(m)
        }
        assertEquals("每一档都要被轮到", ThinkingMode.values().toSet(), seen)
    }

    @Test
    fun nextMode_isPure() {
        // 同一输入两次调用结果一致（纯函数）
        assertEquals(nextThinkingMode(ThinkingMode.LOW), nextThinkingMode(ThinkingMode.LOW))
    }

    // ── resolveOpeningNav：开场白导航判定 ──

    private fun assistant(content: String) = ChatMessage(role = "assistant", content = content)
    private fun user(content: String) = ChatMessage(role = "user", content = content)

    /** 把假 prefs 包成预设仓库（resolveOpeningNav 只依赖接口，不依赖 Android 存储）。 */
    private fun repo(p: FakeSharedPreferences): PresetRepository = PrefsPresetRepository(p)

    /** 造一个带多条开场白的自定义预设，返回其 id。 */
    private fun prefsWithOpeningPreset(lines: List<String>): Pair<FakeSharedPreferences, String> {
        val preset = PresetTemplate(
            id = "p_multi", name = "多开场白", category = "测试", isBuiltIn = false,
            systemPrompt = "sp", openingLines = lines
        )
        val prefs = FakeSharedPreferences(mapOf(PrefsKeys.ROLE_PRESETS to gson.toJson(listOf(preset))))
        return prefs to preset.id
    }

    @Test
    fun opening_firstAssistantWithNonAssistantAfter_isOpening() {
        val (prefs, pid) = prefsWithOpeningPreset(listOf("甲", "乙"))
        val msgs = listOf(assistant("甲"), user("你好"))
        val st = resolveOpeningNav(msgs, 0, pid, repo(prefs))
        assertTrue(st.isOpeningLine)
        assertTrue(st.showNav)
        assertEquals(0, st.currentIndex)
    }

    @Test
    fun opening_secondAssistantIsNotOpening() {
        // 第 1 条也是 assistant → 这是真对话，不是开场白
        val (prefs, pid) = prefsWithOpeningPreset(listOf("甲", "乙"))
        val msgs = listOf(assistant("甲"), assistant("乙"))
        val st = resolveOpeningNav(msgs, 0, pid, repo(prefs))
        assertFalse("两条 assistant 说明对话已开始", st.isOpeningLine)
        assertFalse(st.showNav)
    }

    @Test
    fun opening_userFirst_isNotOpening() {
        val (prefs, pid) = prefsWithOpeningPreset(listOf("甲"))
        val msgs = listOf(user("我自己先说"))
        val st = resolveOpeningNav(msgs, 0, pid, repo(prefs))
        assertFalse(st.isOpeningLine)
    }

    @Test
    fun opening_nonZeroIndex_isNotOpening() {
        // 开场白只可能是第 0 条
        val (prefs, pid) = prefsWithOpeningPreset(listOf("甲", "乙"))
        val msgs = listOf(assistant("甲"), user("问"), assistant("答"))
        assertFalse(resolveOpeningNav(msgs, 2, pid, repo(prefs)).isOpeningLine)
        assertFalse(resolveOpeningNav(msgs, 1, pid, repo(prefs)).isOpeningLine)
    }

    @Test
    fun opening_singleLine_hidesNav() {
        // 只有一条开场白时没必要显示"换一条"
        val (prefs, pid) = prefsWithOpeningPreset(listOf("唯一"))
        val st = resolveOpeningNav(listOf(assistant("唯一")), 0, pid, repo(prefs))
        assertTrue(st.isOpeningLine)
        assertFalse("只有一条，不该显示导航", st.showNav)
    }

    @Test
    fun opening_noPreset_hidesNav() {
        val st = resolveOpeningNav(listOf(assistant("甲")), 0, "不存在的预设", repo(FakeSharedPreferences()))
        assertTrue("没有预设也要认出这是开场白结构", st.isOpeningLine)
        assertFalse(st.showNav)
    }

    @Test
    fun opening_indexOutOfBounds_isNotOpening() {
        val (prefs, pid) = prefsWithOpeningPreset(listOf("甲"))
        assertFalse(resolveOpeningNav(listOf(assistant("甲")), 7, pid, repo(prefs)).isOpeningLine)
    }

    @Test
    fun opening_emptyMessages_isNotOpening() {
        val (prefs, pid) = prefsWithOpeningPreset(listOf("甲"))
        val st = resolveOpeningNav(emptyList(), 0, pid, repo(prefs))
        assertFalse(st.isOpeningLine)
        assertTrue(st.presetOpenings.isEmpty())
    }

    @Test
    fun opening_currentIndexTracksContent() {
        val (prefs, pid) = prefsWithOpeningPreset(listOf("甲", "乙", "丙"))
        // 当前显示的是第二条
        val st = resolveOpeningNav(listOf(assistant("乙")), 0, pid, repo(prefs))
        assertEquals("导航应指向当前显示的那条", 1, st.currentIndex)
    }

    @Test
    fun opening_contentNotInList_fallsBackToZero() {
        // 用户编辑过开场白，内容不在清单里 → 兜底第 0 条，不能显示 "0/3" 之外的东西
        val (prefs, pid) = prefsWithOpeningPreset(listOf("甲", "乙"))
        val st = resolveOpeningNav(listOf(assistant("被我改过的")), 0, pid, repo(prefs))
        assertEquals("匹配不到时兜底 0", 0, st.currentIndex)
    }

    @Test
    fun opening_fallsBackToLegacyOpeningLine() {
        // 老数据只有 openingLine（无 openingLines）时应回退成单元素清单
        val preset = PresetTemplate(
            id = "p_legacy", name = "老预设", category = "测试", isBuiltIn = false,
            systemPrompt = "sp", openingLine = "旧开场白"
        )
        val prefs = FakeSharedPreferences(mapOf(PrefsKeys.ROLE_PRESETS to gson.toJson(listOf(preset))))
        val st = resolveOpeningNav(listOf(assistant("旧开场白")), 0, "p_legacy", repo(prefs))
        assertTrue(st.isOpeningLine)
        assertEquals(listOf("旧开场白"), st.presetOpenings)
        assertFalse("只有一条，不显示导航", st.showNav)
    }

    @Test
    fun opening_builtInPresetAlsoWorks() {
        // 内置预设同样能取到开场白（不依赖自定义清单）
        val withLines = builtInRolePresets.firstOrNull { it.effectiveOpeningLines().isNotEmpty() } ?: return
        val line = withLines.effectiveOpeningLines().first()
        val st = resolveOpeningNav(listOf(assistant(line)), 0, withLines.id, repo(FakeSharedPreferences()))
        assertTrue(st.isOpeningLine)
        assertTrue(st.presetOpenings.isNotEmpty())
    }
}
