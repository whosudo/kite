package com.example.myapp

import android.content.SharedPreferences

// ═══════════════════ 下标与顺序的语义 ═══════════════════
//
// 这一类逻辑的共同点：**正确的定义是"某个顺序"或"某个下标指向谁"**，
// 而不是"算出什么值"。因此它们几乎不产生可见的数字，错了也看不出来——
// 只会表现为"当前模型被静默换成别的"、"思考模式跳过了某一档"。
// 全部收口到这里，让顺序/下标的意图可被测试钉住。

/**
 * 模型列表被增删后，重映射「当前选中模型」的下标。
 *
 * 背景：`modelIndex` 是 `models` 里的**原始下标**，不是 id。用户在设置里删掉
 * 排在前面的模型时，下标会整体前移——若不重映射，当前选中的模型会被静默换成别的。
 *
 * 规则（按优先级）：
 * 1. 新列表为空 → 0（无从选中）；
 * 2. 能按 id 找到旧模型 → 用它的新下标（**首选**，最忠实于用户意图）；
 * 3. 旧下标已越界 → 夹到最后一个；
 * 4. 否则保持原下标。
 *
 * @param prevModelId 变更前选中的模型 id，null 表示无从得知（如原本就没选中）
 * @param oldIndex    变更前的下标
 * @param newModels   变更后的模型列表
 */
fun remapModelIndex(prevModelId: String?, oldIndex: Int, newModels: List<String>): Int {
    if (newModels.isEmpty()) return 0
    val byId = prevModelId?.let { newModels.indexOf(it) } ?: -1
    return when {
        byId >= 0 -> byId
        oldIndex > newModels.lastIndex -> newModels.lastIndex
        else -> oldIndex
    }
}

/** 循环切换到下一个思考模式。顺序即 `ThinkingMode.values()` 的声明序。
 *
 *  **给枚举加新值就会改变这里的循环顺序**——这是刻意为之（UI 上的
 *  「思考关闭」chip 点一下就走下一档），但意味着加枚举值前要确认顺序合理。
 *  测试钉住"最后一个之后回到第一个"这个循环语义。
 */
fun nextThinkingMode(current: ThinkingMode): ThinkingMode {
    val modes = ThinkingMode.values()
    val idx = modes.indexOf(current)
    // indexOf 理论上不会 -1（current 必是枚举值之一）；防御性取 0 而不是让 % 产出负数
    if (idx < 0) return modes.first()
    return modes[(idx + 1) % modes.size]
}

/** 开场白导航的判定结果。 */
data class OpeningNavState(
    /** 这条消息是否是开场白（值得显示「换一条」导航） */
    val isOpeningLine: Boolean,
    /** 预设的全部开场白（非开场白消息返回空列表） */
    val presetOpenings: List<String>,
    /** 当前显示的是第几条；`presetOpenings` 为空或未匹配到时为 0 */
    val currentIndex: Int
) {
    /** 是否值得显示导航（≥2 条才有"换一条"的意义） */
    val showNav: Boolean get() = isOpeningLine && presetOpenings.size > 1
}

/**
 * 判断某条消息是否是「开场白」，并算出导航状态。
 *
 * 判定条件（原样保留，看似可有可无实则都在防误判）：
 * - 必须是**第 0 条**消息：开场白只可能出现在新会话的最前面；
 * - 必须是 assistant：用户的发言再靠前也不是开场白；
 * - **第 1 条不能也是 assistant**：否则说明这是一场真正的对话（模型回复了两条），
 *   此时把第 0 条当开场白会让用户在第一句真实回复上看到"换一条"。
 *
 * @param messages   会话全部消息
 * @param msgIndex   待判定的消息下标
 * @param presetId   当前会话的预设 id（用于取开场白清单）
 * @param prefs      SharedPreferences
 */
fun resolveOpeningNav(
    messages: List<ChatMessage>,
    msgIndex: Int,
    presetId: String,
    prefs: SharedPreferences
): OpeningNavState {
    val msg = messages.getOrNull(msgIndex)
    val isOpening = msgIndex == 0 &&
        msg?.role == "assistant" &&
        messages.getOrNull(1)?.role != "assistant"
    if (!isOpening) return OpeningNavState(isOpeningLine = false, emptyList(), 0)

    val openings = findRolePresetById(prefs, presetId)?.effectiveOpeningLines() ?: emptyList()
    // indexOfFirst 找不到返回 -1，兜底成 0（第一条）而不是让 UI 显示 "0/3"
    val idx = openings.indexOfFirst { it == msg?.content }.coerceAtLeast(0)
    return OpeningNavState(isOpeningLine = true, openings, idx)
}
