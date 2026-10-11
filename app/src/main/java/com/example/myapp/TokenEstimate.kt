package com.example.myapp

// ═══════════════════ token 估算口径（服务端不返回 usage 时的兜底） ═══════════════════
//
// 发送完成要把 token 用量写进最终那条 AI 消息。服务端返回 usage 时用真实值，
// 不返回时才走这里的估算（`resolveTokenStats` 负责挑真实值还是估算值）。
//
// 收口到这里的理由不只是去重：**两侧的估算口径刻意不同**，而这个不对称
// 埋在 `Screens.kt` 的一行表达式里、零测试——
//   · 提示词侧**不含** reasoningContent：systemPrompt + 各消息正文。
//     思考内容属于模型内部过程，不计入"发给模型多少 token"；
//   · 补全侧**含** reasoningContent：正文 + 思考，因为两者都是模型产出的。
// 把这个不对称写进测试，防止后来者"顺手统一"——统一任何一侧都会让
// 界面上的 token 统计悄悄偏移，而这种偏移不报错、也几乎不会被注意到。

/** 提示词侧的估算 token：systemPrompt + 每条出站消息的**正文**。
 *
 * 刻意**不含** `reasoningContent`：思考内容不是"发给模型的输入"。
 * （历史消息里的 reasoning 是上一轮的产物，本轮并不会再发一遍。）
 */
fun estimatePromptTokens(systemPrompt: String, outboundMessages: List<ChatMessage>): Int =
    estimateTokens(systemPrompt) + outboundMessages.sumOf { estimateTokens(it.content) }

/** 补全侧的估算 token：最终 AI 消息的**正文 + 思考**。
 *
 * 刻意**含** `reasoningContent`：两者都是模型这一轮产出的内容，
 * 少算思考会让"输出 token"明显偏小（推理模型的思考往往比回答还长）。
 */
fun estimateCompletionTokens(last: ChatMessage): Int =
    estimateTokens(last.content) + estimateTokens(last.reasoningContent)
