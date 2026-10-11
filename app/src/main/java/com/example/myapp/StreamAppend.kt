package com.example.myapp

// ═══════════════════ 流式块的追加 ═══════════════════
//
// 流式响应每收到一个 chunk 都要「追加进末尾那条 assistant 气泡」。
// 这个动作在 `Screens.kt` 里出现过 3 次（Agent 的 `Delta` 事件、
// 普通路径的 `onChunk`、重新生成的 `onChunk`），三处的 4 行代码一模一样。
//
// 收口到这里的理由不只是去重：**追加的语义本身需要被钉住**——
// 正文与思考是两个独立字段，各自累加、互不影响；思考首次出现时要重置计时器。
// 这些细节散在 3 处时，改一处漏两处的概率极高，而流式路径出问题
// 在真机上表现为"回答缺一段"或"思考内容串到正文里"，极难复现。

/**
 * 末尾那条消息是否是「可以追加流式内容的 assistant 气泡」。
 *
 * 必须是 assistant：用户消息、`status`、`agent_step`、`search` 等都不是气泡，
 * 往里写会把 UI 辅助消息污染成回答（用户会看到一串 JSON 混在对话里）。
 *
 * **不看正文是否为空**：空正文正是流式刚开始的状态，此时恰恰要追加。
 * 这与 `shouldPushAlternative`（要求正文非空）的判断方向相反——
 * 一个是"准备写"，一个是"写完了"，不要统一。
 */
fun shouldAppendStreamChunk(last: ChatMessage?): Boolean =
    last != null && last.role == "assistant"

/**
 * 把一个流式 chunk 追加进 assistant 气泡，返回新消息。
 *
 * **正文与思考各自累加、互不影响**：`content` 只加 `content`，
 * `reasoningContent` 只加 `reasoningContent`。早期版本曾把两者混在一起累加，
 * 导致思考内容串进正文、Markdown 渲染出一堆破碎的段落。
 *
 * 注意本函数**不检查 role**，调用方需自行用 [shouldAppendStreamChunk] 守卫
 * （与 `pushAlternative` 的契约风格一致：加工函数保持纯粹，守卫放在调用点）。
 */
fun ChatMessage.appendStreamChunk(content: String, reasoning: String): ChatMessage =
    copy(
        content = this.content + content,
        reasoningContent = this.reasoningContent + reasoning
    )

/**
 * 思考内容首次出现时是否该启动思考计时器。
 *
 * 只在 `thinkingStartTime == 0` 时启动一次：计时器记录的是
 * 「从开始思考到首次输出思考内容」的耗时，重复赋值会让它一直停在最新时刻，
 * 界面上的"思考中 N 秒"就永远不会往前走。
 */
fun shouldStartThinkingTimer(thinkingStartTime: Long, reasoning: String): Boolean =
    reasoning.isNotEmpty() && thinkingStartTime == 0L
