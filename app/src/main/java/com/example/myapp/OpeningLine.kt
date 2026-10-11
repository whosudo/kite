package com.example.myapp

// ═══════════════════ 切换预设后的开场白管理 ═══════════════════
//
// 用户在聊天界面上切换角色预设时，要把会话里的"开场白"换成新预设的。
// 这个决策原先内联在 `Screens.kt` 的 `onSelect` 里，**零测试**，
// 而且紧挨着一段什么都不做的死代码（一个 `if` 体只有注释），
// 读起来像是"这里有逻辑"其实没有——极易让人改错地方。
//
// 决策表（四条分支，第三条最反直觉）：
//   · 会话为空                  → 追加新开场白；
//   · 只有 1 条且是 assistant    → 那是旧开场白，**替换**成新的；
//   · 只有 1 条但是 user         → **保留不动**（用户已经开口提问，
//                                  拿开场白覆盖他的问题会直接吞掉这条消息）；
//   · 2 条及以上                → 已是真实对话，一律不动。
//
// 第四条是"保守"策略：宁可留着过期开场白，也不冒删用户消息的险。

/**
 * 切换预设后返回调整过的消息列表；**不修改入参**。
 *
 * @param messages 当前会话消息（含末尾的 assistant 占位消息）
 * @param opening  新预设随机挑出的开场白；为空表示新预设没有开场白
 * @return 新的消息列表。无需变动时返回**同一个实例**，调用方可据此跳过写盘
 */
fun manageOpeningLine(messages: List<ChatMessage>, opening: String?): List<ChatMessage> {
    val hasOpening = !opening.isNullOrEmpty()
    return when {
        // 空会话：有新开场白就补上，没有就保持空
        messages.isEmpty() ->
            if (hasOpening) messages + ChatMessage(role = "assistant", content = opening!!) else messages

        // 只有一条且是 assistant：视为旧开场白，整体替换。
        // 没有新开场白时清空——原实现就是先 clear 再条件 add。
        messages.size == 1 && messages[0].role == "assistant" ->
            if (hasOpening) listOf(ChatMessage(role = "assistant", content = opening!!)) else emptyList()

        // 其余（1 条 user 消息，或 2 条以上的真实对话）：一律不动
        else -> messages
    }
}
