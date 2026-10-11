package com.example.myapp

// ═══════════════════════ 记忆指令识别 ═══════════════════════
//
// 从 `Screens.kt` 的 `sendMessage()` 里抽出。用户在对话里说「帮我记住…」时，
// 除了正常发给模型，还要额外写一条结构化记忆。这段逻辑零测试，
// 而它的规则（触发词表、正则剥离、大小写、分隔符）很容易在改动中被悄悄改坏。

/** 触发词表。**顺序即正则优先序**：长的必须排在短的前面，
 *  否则「记住这个」会先被「记住」匹配到，剩下的「这个」被当作内容。 */
private val MEMORY_TRIGGERS = listOf("帮我记住", "记住这个", "记住", "记忆", "remember")

/** 与 [MEMORY_TRIGGERS] 对应的剥离正则：触发词 + 紧随的冒号/空白。
 *  用 `replace`（全部替换）而非 `replaceFirst`——一句话里出现多次指令时都该剥掉。 */
private val MEMORY_TRIGGER_REGEX =
    Regex("(帮我记住|记住这个|记住|记忆|remember)[:：\\s]*", RegexOption.IGNORE_CASE)

/**
 * 判断一句话是不是「记住…」类指令，并剥出要记的内容。
 *
 * @return 要写入记忆的内容；**不是指令**、或剥完内容为空时返回 `null`
 *   （调用方据此决定是否 `addMemory`）
 */
fun extractMemoryCommand(text: String): String? {
    if (MEMORY_TRIGGERS.none { text.contains(it, ignoreCase = true) }) return null
    val content = text.replace(MEMORY_TRIGGER_REGEX, "").trim()
    return content.ifEmpty { null }
}
