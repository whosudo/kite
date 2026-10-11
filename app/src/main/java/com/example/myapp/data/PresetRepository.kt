package com.example.myapp.data

import android.content.SharedPreferences
import com.example.myapp.PresetTemplate
import com.example.myapp.builtInRolePresets
import com.example.myapp.gson
import com.google.gson.reflect.TypeToken

// ═══════════════════ 角色预设的持久化 ═══════════════════
//
// 预设的读写原先以顶层函数形式散在 `Models.kt`（一个 1660 行的"数据模型"文件）里，
// 于是 `ui/settings/RolePresetDialogs.kt` 不得不直接收一个 `SharedPreferences`
// 才能调它们——UI 层因此知道了 Android 的持久化 API。
//
// 这里立一条边界：**UI 只依赖 [PresetRepository] 接口，不依赖 SharedPreferences。**
// 接口存在的唯一理由就是这个边界，不是为了"以后可能换存储"。
// 对应的结构性不变量测试会扫描 `ui/` 源码，出现 SharedPreferences 即失败。
//
// 内置预设（`builtInRolePresets`，56 个）留在 `Models.kt`：那是**编译期常量表**，
// 不是持久化数据，没有理由搬进 data 层。

/**
 * 角色预设的读写。
 *
 * 实现方只需保证"读到的能和写进去的对上"，其余（缓存、失效、线程）不在契约内。
 * UI 层拿这个接口，因此它的 Compose 预览与测试可以塞一个纯内存假件。
 */
interface PresetRepository {

    /** 用户自定义预设（不含内置），最新在前。JSON 坏掉时返回空列表而不是抛异常。 */
    fun loadCustom(): List<PresetTemplate>

    /** 覆写自定义预设清单。 */
    fun saveCustom(presets: List<PresetTemplate>)

    /** 内置 + 自定义，内置在前。 */
    fun all(): List<PresetTemplate>

    /** 按 id 查（内置优先命中）。查不到返回 null——**不要**退回默认预设，那会让调用方以为找到了。 */
    fun byId(presetId: String): PresetTemplate?

    /** 把某个内置预设复制成一份可编辑的自定义预设；内置里没这个 id 时返回 null。 */
    fun copyBuiltInAsCustom(builtinId: String): PresetTemplate?

    /** 全局默认预设 id；没设过返回空串。 */
    fun defaultPresetId(): String

    fun setDefaultPresetId(presetId: String)
}

/** [PresetRepository] 的 SharedPreferences + Gson 实现。 */
class PrefsPresetRepository(private val prefs: SharedPreferences) : PresetRepository {

    override fun loadCustom(): List<PresetTemplate> {
        val json = prefs.getString(PrefsKeys.ROLE_PRESETS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<_LegacyPreset>>() {}.type
            val list: List<_LegacyPreset> = gson.fromJson(json, type)
            list.filter { !it.isBuiltIn }.map { it.toNew() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun saveCustom(presets: List<PresetTemplate>) {
        prefs.edit().putString(PrefsKeys.ROLE_PRESETS, gson.toJson(presets)).apply()
    }

    override fun all(): List<PresetTemplate> = builtInRolePresets + loadCustom()

    override fun byId(presetId: String): PresetTemplate? = all().find { it.id == presetId }

    override fun copyBuiltInAsCustom(builtinId: String): PresetTemplate? {
        val builtin = builtInRolePresets.find { it.id == builtinId } ?: return null
        val newPreset = builtin.copy(id = "custom_${System.currentTimeMillis()}", isBuiltIn = false)
        saveCustom(loadCustom() + newPreset)
        return newPreset
    }

    override fun defaultPresetId(): String =
        prefs.getString(PrefsKeys.DEFAULT_PRESET_ID, "") ?: ""

    override fun setDefaultPresetId(presetId: String) {
        prefs.edit().putString(PrefsKeys.DEFAULT_PRESET_ID, presetId).apply()
    }
}

// ─────────────── 旧版 JSON 形状（只在本文件内使用）───────────────
//
// 刻意声明为私有：它是"磁盘上曾经长什么样"的记录，不是领域模型。
// 修旧数据的迁移规则时只动这里，不会波及业务代码。

/** 旧版 PresetTemplate（兼容反序列化）。 */
private data class _LegacyPreset(
    val id: String = "",
    val name: String = "",
    val category: String = "",
    val isBuiltIn: Boolean = true,
    val roleDefinition: String = "",
    val impressionOfUser: String = "",
    val openingLine: String = "",
    val openingLines: List<String> = emptyList(),
    val outputConstraints: String = "",
    val prohibitedWords: String = "",
    val avatarPath: String = "",
    val backgroundImagePath: String = "",
    // 新版字段（可能不存在于旧 JSON）
    val description: String = "",
    val systemPrompt: String = "",
    val suggestedTemperature: Float? = null,
    val suggestedMaxTokens: Int? = null
)

/**
 * 旧版 → 新版。
 *
 * `systemPrompt` 为空时按老版的分栏字段拼：角色定义 / 对用户的印象 / 输出要求 / 禁止事项。
 * 这是**历史数据的解释规则**，不要按新版的字段含义去"简化"它。
 */
private fun _LegacyPreset.toNew(): PresetTemplate {
    val prompt = if (systemPrompt.isNotEmpty()) systemPrompt
    else {
        val parts = mutableListOf<String>()
        if (roleDefinition.isNotEmpty()) parts.add(roleDefinition)
        if (impressionOfUser.isNotEmpty()) parts.add("【你对用户的印象】\n$impressionOfUser")
        if (outputConstraints.isNotEmpty()) parts.add("【输出要求】\n$outputConstraints")
        if (prohibitedWords.isNotEmpty()) parts.add("【禁止事项】\n$prohibitedWords")
        parts.joinToString("\n\n")
    }
    val effectiveOpenings = openingLines.ifEmpty {
        if (openingLine.isNotEmpty()) listOf(openingLine) else emptyList()
    }
    return PresetTemplate(
        id = id, name = name, category = category, isBuiltIn = isBuiltIn,
        description = description.ifEmpty { roleDefinition.take(40) },
        systemPrompt = prompt, openingLine = openingLine, openingLines = effectiveOpenings,
        avatarPath = avatarPath, backgroundImagePath = backgroundImagePath,
        suggestedTemperature = suggestedTemperature, suggestedMaxTokens = suggestedMaxTokens
    )
}
