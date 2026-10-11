package com.example.myapp

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ═══════════════════════ systemPrompt 组装 ═══════════════════════
//
// 从 `Screens.kt` 的 `sendMessage()` 与 `regenerateLastResponse()` 里抽出——
// 这两处原本各自抄了一遍相同的三段拼接，改一处漏一处是必然的。
//
// **拼接顺序（务必保持）**：长期记忆 → 预设提示词 → 当前时间。
// 即记忆块最靠前（离用户输入最远，权重最低），时间最新（最靠后）。
// 曾想过调成"预设→时间→记忆"，但那是行为变更，本次只做去重，不动顺序。

/**
 * 组装最终发给模型的 systemPrompt。
 *
 * @param presetPrompt 预设的 systemPrompt，无预设时传空串
 * @param includeSystemTime 是否附加当前时间（会话级开关）
 * @param memoryBlock 已构建好的长期记忆块，无记忆时传空串
 * @param nowMillis 用于格式化的时间戳，**测试可注入固定值**
 * @param timeLocale 日期时间的 locale（默认跟随系统）
 * @param dayLocale 星期的 locale（默认中文，产出「星期六」而非 "Saturday"）
 */
fun assembleSystemPrompt(
    presetPrompt: String,
    includeSystemTime: Boolean,
    memoryBlock: String,
    nowMillis: Long = System.currentTimeMillis(),
    timeLocale: Locale = Locale.getDefault(),
    dayLocale: Locale = Locale.CHINESE
): String {
    var prompt = presetPrompt

    if (includeSystemTime) {
        val now = SimpleDateFormat("yyyy年MM月dd日 HH:mm:ss", timeLocale).format(Date(nowMillis))
        val dayOfWeek = SimpleDateFormat("EEEE", dayLocale).format(Date(nowMillis))
        val timeStr = "当前时间：$now ($dayOfWeek)"
        prompt = if (prompt.isNotEmpty()) "$prompt\n\n$timeStr" else timeStr
    }

    if (memoryBlock.isNotEmpty()) {
        prompt = if (prompt.isNotEmpty()) "$memoryBlock\n\n$prompt" else memoryBlock
    }

    return prompt
}
