package com.example.myapp

// ═══════════════════ 备选回复（同一条消息的多个版本） ═══════════════════
//
// 「重新生成」不是覆盖原回复，而是把当前回复存进备选数组、重新生成一份，
// 用户可以前后翻看对比。UI 上的 `1/3` 翻页器由此驱动。
//
// **核心不变量：`alternativeContents[i]` 与 `alternativeReasonings[i]` 必须一一对应。**
// 这是两个平行列表而非一个 `List<Pair<String, String>>`，因为 `ChatMessage`
// 要被 Gson 直接序列化（DTO 里也是这两个平铺字段）。
// 平行列表的代价是索引容易错位，所以所有读写都收口到本文件的函数里，
// 调用方不允许自己 `toMutableList()` 后手动 `add`。
//
// 注意 `content` / `reasoningContent` 是**当前显示的那一版**，不属于备选数组。
// 因此有两处刻意的非对称，改动前先想清楚：
//   · 重新生成**开始时**要把当前内容存进备选并清空正文（否则新内容会拼在旧内容后面）；
//   · 重新生成**完成时**也要把刚生成的内容存进备选，但**不清空**（它就是当前正文）。
// 两处都设 `currentAltIndex = 备选数 - 1`，即翻到最新那一版。

/** 把当前正文与思考追加进备选数组，返回新消息。
 *
 * @param clearContent 是否同时清空正文与思考。
 *   `true` 用于重新生成**开始时**（给新回复腾位置）；
 *   `false` 用于重新生成**完成时**（刚生成的内容就是当前正文）。
 *
 * 注意：**不检查正文是否为空**。调用方若要跳过空回复，需自行判断——
 * 保留这个非对称是因为两处的空值语义不同（见文件头注释）。
 */
fun ChatMessage.pushAlternative(clearContent: Boolean): ChatMessage {
    val alts = alternativeContents + content
    val reas = alternativeReasonings + reasoningContent
    return copy(
        alternativeContents = alts,
        alternativeReasonings = reas,
        content = if (clearContent) "" else content,
        reasoningContent = if (clearContent) "" else reasoningContent,
        currentAltIndex = alts.size - 1
    )
}

/** 翻到第 [targetIndex] 个备选，返回新消息；**无需翻动时返回 null**。
 *
 * 返回 null 的两种情况：
 *   · 备选数组为空（无从翻动）；
 *   · 夹紧后的下标就是当前下标（点了「上一版」但已经在最早一版）。
 *
 * 下标越界时夹紧到最近的一端，而不是抛异常——翻页器是连续点击的，
 * 用户快速连点「下一版」时必然越界。`reasoningContent` 用 `getOrElse`
 * 兜底，防止两个平行列表长度不一致时崩在渲染路径上。
 */
fun ChatMessage.switchAlternative(targetIndex: Int): ChatMessage? {
    if (alternativeContents.isEmpty()) return null
    val safeIdx = targetIndex.coerceIn(0, alternativeContents.size - 1)
    if (safeIdx == currentAltIndex) return null
    return copy(
        content = alternativeContents[safeIdx],
        reasoningContent = alternativeReasonings.getOrElse(safeIdx) { "" },
        currentAltIndex = safeIdx
    )
}

/**
 * 重新生成**完成时**是否该把结果存进备选数组。
 *
 * 这是 [pushAlternative] 的**调用方守卫**：`pushAlternative` 刻意不检查正文是否为空
 * （见其 KDoc 的非对称说明），所以"空回复不入备选"这条规则由本函数负责。
 *
 * 两个条件各自防一件事：
 * - **必须是 assistant**：用户消息、`status`、`agent_step` 等都不是"回复"，入了会污染翻页器；
 * - **正文必须非空**：流式失败/取消时正文为空，存进去会多出一个空白版本，
 *   用户翻到它会看到一片空白，且 `1/2` 的计数莫名其妙多一格。
 *
 * 注意 reasoningContent **不参与判断**：只思考没回答同样视为空回复（用户要的是回答）。
 */
fun shouldPushAlternative(last: ChatMessage?): Boolean =
    last != null && last.role == "assistant" && last.content.isNotEmpty()
