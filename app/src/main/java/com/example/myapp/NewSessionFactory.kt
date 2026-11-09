package com.example.myapp

import android.content.SharedPreferences
import com.example.myapp.data.PrefsPresetRepository

// ═══════════════════ 新建会话的字段来源 ═══════════════════
//
// "新建对话"在项目里有 **四个入口**（清空所有对话 / 侧边栏 / 顶栏 / agent 的
// create_session 工具），每个都要决定新会话的十几个字段从哪来。
// 这四处的规则并不相同，抽出来是为了把差异钉在测试里——
// 历史上这类"看起来一样其实不一样"的逻辑最容易在统一时被改坏。
//
// 三处 UI 入口共用 [buildNewSession]；agent 工具用 [buildAgentNewSession]，
// 因为它的规则刻意不同（见各自 KDoc）。

/**
 * 新建一个会话，字段按 UI 入口的规则取值。
 *
 * 规则（三处 UI 入口一致）：
 * - `presetId`：优先**全局默认预设**（`default_preset_id`），为空时回退到当前会话的预设；
 * - `temperature` / `maxTokens` / `followupQuestions` / `includeSystemTime`：
 *   优先**继承当前会话**（用户刚调好的参数不该丢），为空时回退到全局默认会话设置；
 * - `thinkingMode`：同样继承当前会话，但默认值是 `ThinkingMode.OFF` 而非默认设置里的值
 *   （默认设置里没有这一项，见 `SessionSettings`）；
 * - `sessionSettings`：整份取全局默认会话设置。
 *
 * @param prefs           SharedPreferences（读默认预设 id 与默认会话设置）
 * @param activeSession   当前会话，可为 null（无会话时全部走默认值）
 * @param title           标题，默认「新对话」
 */
fun buildNewSession(
    prefs: SharedPreferences,
    activeSession: ChatSession?,
    title: String = "新对话"
): ChatSession {
    val presets = PrefsPresetRepository(prefs)
    val defPid = presets.defaultPresetId()
    val pid = if (defPid.isNotEmpty()) defPid else (activeSession?.presetId ?: "")
    val defaultSettings = loadDefaultSessionSettings(prefs)
    // Agent 模式是「用户偏好」而不是「会话内容」：新会话要沿用上次的选择，
    // 否则用户关掉 Agent 后一新建对话又变回开启（历史 bug）。
    val agentMode = loadAgentModeEnabled(prefs, defaultSettings.agentModeEnabled)
    return ChatSession(
        id = generateId(),
        title = title,
        temperature = activeSession?.temperature ?: defaultSettings.temperature,
        thinkingMode = activeSession?.thinkingMode ?: ThinkingMode.OFF,
        maxTokens = activeSession?.maxTokens ?: defaultSettings.maxTokens,
        followupQuestions = activeSession?.followupQuestions ?: false,
        includeSystemTime = activeSession?.includeSystemTime ?: defaultSettings.includeSystemTime,
        presetId = pid,
        sessionSettings = defaultSettings.copy(agentModeEnabled = agentMode)
    )
}

/**
 * agent 的 `create_session` 工具用的新建规则。
 *
 * 与 [buildNewSession] 的**两处刻意差异**：
 * 1. **不从当前会话继承任何字段**——工具调用方（模型）看不到"当前会话的参数"，
 *    继承会让它无法预测新会话长什么样，所以全部取全局默认值；
 * 2. 不读 `default_preset_id` 作为兜底之外的逻辑，但**支持按 id 或名称指定预设**，
 *    指定不到时才回退到全局默认预设 id。
 *
 * @param prefs     SharedPreferences
 * @param title     标题
 * @param presetArg 模型指定的预设（id 或名称），null 表示未指定
 */
fun buildAgentNewSession(
    prefs: SharedPreferences,
    title: String = "新对话",
    presetArg: String? = null
): ChatSession {
    val ds = loadDefaultSessionSettings(prefs)
    val presets = PrefsPresetRepository(prefs)
    val pid = if (presetArg != null) {
        val all = presets.all()
        all.firstOrNull { it.id == presetArg }?.id
            ?: all.firstOrNull { it.name == presetArg }?.id
            ?: presets.defaultPresetId()
    } else presets.defaultPresetId()
    return ChatSession(
        id = generateId(),
        title = title,
        temperature = ds.temperature,
        maxTokens = ds.maxTokens,
        includeSystemTime = ds.includeSystemTime,
        presetId = pid,
        sessionSettings = ds.copy(agentModeEnabled = loadAgentModeEnabled(prefs, ds.agentModeEnabled))
    )
}

/**
 * 新会话的开场白：按预设取一句随机开场语，没有则返回 null。
 *
 * 抽出来是因为四个入口都要做这件事，且 `randomOrNull()` 的结果不该被缓存——
 * 每次新建都该重新随机，所以这是个每次调用都不同的纯查询。
 */
fun openingLineForNewSession(prefs: SharedPreferences, presetId: String): ChatMessage? {
    val opening = PrefsPresetRepository(prefs).byId(presetId)?.effectiveOpeningLines()?.randomOrNull()
    return if (!opening.isNullOrEmpty()) ChatMessage(role = "assistant", content = opening) else null
}
