package com.example.myapp

// ═══════════════════════ 出站消息装配 ═══════════════════════
//
// 从 `Screens.kt` 的 `sendMessage()` 里抽出。这段逻辑规则微妙却零测试，
// 每次改动只能靠真机手验：
//   · 末尾那条 assistant 占位消息必须先去掉（它是为了立刻显示"正在生成"而插的）；
//   · `status` / `agent_step` 是 UI 辅助消息，不能发给模型；
//   · 末尾的用户消息要**换掉内容**（换成拼过搜索/网页上下文的那版），所以要先 drop 再加；
//   · `contextLimit <= 0` 表示不限制，不是"取 0 条"。

/** 装配结果。
 *
 * @param messages 最终发给模型的消息列表
 * @param visionStripped 是否因模型未标注支持图片而剥掉了图片附件
 *   （调用方据此写 WARN 日志，纯函数不碰 LogStore）
 */
data class OutboundMessages(
    val messages: List<ChatMessage>,
    val visionStripped: Boolean
)

/**
 * 把会话消息装配成出站请求。
 *
 * @param allMessages **包含**末尾 assistant 占位消息的完整列表
 * @param userContent 加工后的用户消息内容（已拼搜索/网页上下文）
 * @param contextLimit 上下文章节数，`<= 0` 表示不限制
 * @param modelMeta 模型能力元数据；**未登记（`isKnown()` 为 false）时一律放行图片**，
 *   这是"未知 ≠ 不支持"约定在出站路径上的落点
 */
fun buildOutboundMessages(
    allMessages: List<ChatMessage>,
    userContent: String,
    contextLimit: Int,
    modelMeta: ModelMeta
): OutboundMessages {
    // 1) 去掉末尾的 assistant 占位消息
    val history = allMessages.dropLast(1)

    // 2) 滤掉 UI 辅助消息，再去掉末尾的原始用户消息（内容待替换）
    val trimmed = history
        .filter { it.role != "status" && it.role != "agent_step" }
        .dropLast(1)

    // 3) 按上下文上限取尾部；<= 0 表示不限制
    val limited = if (contextLimit > 0) trimmed.takeLast(contextLimit) else trimmed

    // 4) 重新追加用户消息，内容用加工后的版本
    val withUser = limited + history.last().copy(content = userContent)

    // 5) 能力校验：已知且明确不支持图片时，剥掉所有消息里的图片附件
    val visionBlocked = modelMeta.isKnown() && !modelMeta.supportsVision &&
        withUser.any { m -> m.attachments.any { it.isImage } }

    return if (visionBlocked) {
        OutboundMessages(
            messages = withUser.map { m -> m.copy(attachments = m.attachments.filterNot { it.isImage }) },
            visionStripped = true
        )
    } else {
        OutboundMessages(messages = withUser, visionStripped = false)
    }
}

// ═══════════════════ 重新生成路径的消息装配 ═══════════════════
//
// `regenerateLastResponse()` 用的是**另一套**裁剪规则，与 [buildOutboundMessages]
// 刻意不同，抽出来是为了把差异钉在测试里：
//
//   · 只滤 `status`，**不滤 `agent_step`**——重新生成时模型需要看到上一轮的工具步骤，
//     否则它会重复发起同样的工具调用；
//   • 不做上下文上限（regenerate 的场景是"这一轮答得不好，原样重问"，
//     截断历史会让模型丢失判定依据）；
//   • 不做视觉能力阻断——附件在上一轮已经过发送路径的校验；
//   • 不替换用户消息内容（没有搜索/网页上下文要拼）。

/**
 * 装配重新生成请求的出站消息。
 *
 * @param allMessages 完整会话消息（含末尾那条待重写的 assistant 消息）
 * @param lastAiIndex 末尾 assistant 消息的下标；其前一条必须是 user 消息
 * @return 发给模型的消息列表；**前置条件不满足时返回 null**（调用方据此放弃重新生成）
 */
fun buildRegenerateMessages(
    allMessages: List<ChatMessage>,
    lastAiIndex: Int
): List<ChatMessage>? {
    // 前置校验：下标合法，且前一条确实是 user 消息
    if (lastAiIndex < 1 || lastAiIndex >= allMessages.size) return null
    val userMsg = allMessages.getOrNull(lastAiIndex - 1) ?: return null
    if (userMsg.role != "user") return null

    // 取该 AI 消息之前的全部历史，滤掉 UI 辅助消息，再把用户消息原样拼回末尾
    val history = allMessages.take(lastAiIndex - 1).filter { it.role != "status" }
    return history + userMsg
}
