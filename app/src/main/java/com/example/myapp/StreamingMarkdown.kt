package com.example.myapp

/**
 * 流式 Markdown 的「稳定前缀 / 增长尾部」切分。
 *
 * 流式回答每来一个 token 就整篇重新渲染，既贵又会闪；纯文本又完全没有格式。
 * 折中方案：只把**已经写完**的部分交给 Markdown 渲染器，最后一个还在增长的段落用纯文本追加。
 *
 * 切点取「最后一个安全空行之后」。空行是 Markdown 天然的块边界（段落、列表、表格、代码块之间），
 * 在它之前重新解析不会改变语义；而**块内部**的空行不能当切点，否则会把半个代码块/公式当成独立块渲染。
 *
 * 四种需要跟踪的块级结构：
 * · ``` 围栏（`line.trimStart().startsWith("```")` 切换，且当前不在公式块内时才认）；
 * · `$$` 独占一行的公式块（行内 `$$…$$` 不算，因为它不是独立块）；
 * · `\[ … \]` 公式块；
 * · `\begin{env} … \end{env}` LaTeX 环境。
 *
 * 四者**互斥**：一旦进入某个块，其余标记在该块闭合前都不再解释——这正是
 * `$$\begin{aligned}…\end{aligned}$$` 这类嵌套不会被误判成"环境块已闭合"的原因。
 *
 * 纯函数，不碰 Android API，由 `StreamingMarkdownTest` 在 JVM 上覆盖。
 *
 * @return `(stable, tail)`，保证 `stable + tail == text`；找不到安全切点时返回 `("", text)`。
 */
fun splitStreamingMarkdown(text: String): Pair<String, String> {
    val cut = safeCutOffset(text)
    val tail = text.substring(cut)
    // 尾部只剩空白（含空串）时并入 stable：不要给 UI 一个"看起来还在增长"的空白尾巴
    if (tail.isBlank()) return text to ""
    return text.substring(0, cut) to tail
}

/**
 * 扫描时的块级状态。刻意做成互斥的单一状态而不是四个独立开关：
 * 独立开关在 `$$\begin{aligned}…` 这种嵌套下会把 `\end{aligned}` 当成"环境块结束"，
 * 而外层 `$$` 其实还没闭合。
 */
private enum class BlockMode {
    /** 不在任何块级结构内 */
    NONE,

    /** 未闭合的 ``` 围栏 */
    FENCE,

    /** 未闭合的 `$$` 公式块 */
    MATH,

    /** 未闭合的 `\[ … \]` 公式块 */
    BRACKET,

    /** 未闭合的 `\begin{…} … \end{…}` 环境 */
    ENV
}

/** 处理一行之后的新状态。块内只看"闭合标记"，块外只看"开启标记"。 */
private fun advanceBlockMode(mode: BlockMode, line: String): BlockMode {
    val trimmed = line.trim()
    val fenceLine = line.trimStart().startsWith("```")
    return when (mode) {
        BlockMode.FENCE -> if (fenceLine) BlockMode.NONE else mode
        BlockMode.MATH -> if (trimmed == "$$") BlockMode.NONE else mode
        BlockMode.BRACKET -> if (trimmed.contains("\\]")) BlockMode.NONE else mode
        BlockMode.ENV -> if (trimmed.contains("\\end{")) BlockMode.NONE else mode
        BlockMode.NONE -> enterBlockMode(trimmed, fenceLine)
    }
}

/** 不在任何块内时，判断这一行是否开启了一个新块。 */
private fun enterBlockMode(trimmed: String, fenceLine: Boolean): BlockMode = when {
    fenceLine -> BlockMode.FENCE
    trimmed == "$$" -> BlockMode.MATH
    // 同一行内 `\[ … \]` 已配平，不算进入块
    trimmed.contains("\\[") && !trimmed.contains("\\]") -> BlockMode.BRACKET
    trimmed.contains("\\begin{") && !trimmed.contains("\\end{") -> BlockMode.ENV
    else -> BlockMode.NONE
}

/**
 * 返回最后一个"安全空行"的结束偏移（含换行符），没有安全点时为 0。
 *
 * 逐行扫描并保留原始换行符，因此 `text.substring(0, cut) + text.substring(cut)` 恒等于原文。
 */
private fun safeCutOffset(text: String): Int {
    var mode = BlockMode.NONE
    var cut = 0
    var index = 0
    while (index < text.length) {
        val newline = text.indexOf('\n', index)
        val lineEnd = if (newline < 0) text.length else newline + 1
        val line = text.substring(index, if (newline < 0) text.length else newline)
        mode = advanceBlockMode(mode, line)
        if (mode == BlockMode.NONE && line.isBlank()) cut = lineEnd
        index = lineEnd
    }
    return cut
}
