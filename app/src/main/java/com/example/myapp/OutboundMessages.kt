package com.example.myapp

// ═══════════════════════ 出站消息装配 ═══════════════════════
//
// 从 `Screens.kt` 的 `sendMessage()` 里抽出。这段逻辑规则微妙却零测试，
// 每次改动只能靠真机手验：
//   · 末尾那条 assistant 占位消息必须先去掉（它是为了立刻显示"正在生成"而插的）；
//   · `status` / `agent_step` 是 UI 辅助消息，不能发给模型；
//   · 末尾的用户消息要**换掉内容**（换成拼过搜索/网页上下文的那版）；
//     但必须**按 role 定位**它，不能靠位置推断——搜索触发时 search/link/status
//     会插在用户消息之后（详见 buildOutboundMessages 内的注释）；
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

    // 2) 按**角色**定位真正的用户消息，而不是靠位置推断。
    //
    // 为什么不能 dropLast(1)：联网搜索/URL 抓取触发时，`search`/`link`/`status` 三类 UI 辅助消息
    // 是被 `add(lastIndex, …)` 插到用户消息**之后**、占位消息之前的（Screens.kt 的 searchWeb /
    // fetchWebPage / matchWebFetchRules 三处）。此时 history 形如 [.., user, search, link, status]，
    // 旧的 `filter{…}.dropLast(1)` 会丢掉 search 卡片，而 `history.last()` 拿到的是 status 消息——
    // 加工后的正文被挂到一个三层协议都会过滤掉的角色上，搜索/抓取上下文从未发给模型。
    // 2026-11-09 在无头模拟器上用真实中转站 + Tavily 实测复现：Tavily 正常返回结果、
    // 界面渲染出「搜索到 N 条结果」卡片，但模型的回答里没有任何只有搜索结果才有的信息。
    val userIndex = history.indexOfLast { it.role == "user" }
    if (userIndex < 0) {
        // 没有任何用户消息（理论上不该发生）：退化为不过滤，至少把内容发出去
        return OutboundMessages(messages = history, visionStripped = false)
    }

    // 3) 用户消息之前的历史才参与上下文上限裁剪
    val before = history.subList(0, userIndex)
        .filter { it.role != "status" && it.role != "agent_step" }
    val limited = if (contextLimit > 0) before.takeLast(contextLimit) else before

    // 4) 重新追加用户消息，内容用加工后的版本（搜索/网页上下文已拼在里面）
    val withUser = limited + history[userIndex].copy(content = userContent)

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
//     否则它会重复发起同样的工具调用；但 agent_step 会被三层协议的出站过滤整条丢掉，
//     所以这里把它**折叠进上一条 assistant 消息**（改 role + 并内容），让意图真正生效；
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

    // 取该 AI 消息之前的全部历史。
    //
    // 曾经这里只滤 `status`、**刻意保留 `agent_step`**，注释写的是
    // 「重新生成时模型需要看到上一轮的工具步骤，否则它会重复发起同样的工具调用」。
    // 但三层协议的出站构造（ApiService.kt 的 role 白名单、ApiProtocols.kt 的
    // `role == "user" || role == "assistant"`）都会把 agent_step 整条丢掉，
    // 于是这个设计意图从未生效——保留了个寂寞。
    //
    // 现在把它**折叠进上一条 assistant 消息**：agent_step 的 role 改成 assistant，
    // 内容并进去。这样它既能通过协议层过滤，又确实让模型看到了上一轮做过什么。
    val history = allMessages.take(lastAiIndex - 1)
    val folded = mutableListOf<ChatMessage>()
    for (m in history) {
        when (m.role) {
            "status" -> { /* UI 辅助消息，丢弃 */ }
            "agent_step" -> {
                val prev = folded.lastOrNull()
                if (prev != null && prev.role == "assistant") {
                    folded[folded.lastIndex] = prev.copy(
                        content = (prev.content + "\n\n" + m.content).trim()
                    )
                } else {
                    // 前面没有 assistant 可挂（例如 agent_step 紧随 user 消息）：
                    // 造一条 assistant 消息承载它，避免再次被协议层过滤掉
                    folded.add(m.copy(role = "assistant"))
                }
            }
            else -> folded.add(m)
        }
    }
    return folded + userMsg
}
