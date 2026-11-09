package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `splitStreamingMarkdown` 的回归。
 *
 * 这个切分决定了流式回答"哪一段已经定型、哪一段还在长"。切错的后果是可见的：
 * 把未闭合的代码块/公式当成独立块交给 Markdown 渲染器，会得到一块闪烁的、语法高亮错乱的半成品。
 *
 * 因此每一条用例都在钉**块边界**这一个语义：
 * · 空行是安全切点，但只在"四种块全部闭合"时才算；
 * · 块内部的空行一律不切；
 * · `stable + tail == 原文` 是硬不变量（切分只允许挪切点，不允许改字符）。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class StreamingMarkdownTest {

    /** 断言切分结果，并顺带校验"不丢字符、不改字符"这条不变量。 */
    private fun assertSplit(text: String, expectedStable: String, expectedTail: String) {
        val (stable, tail) = splitStreamingMarkdown(text)
        val shown = text.replace("\n", "\\n")
        assertEquals("stable 不符合预期，输入：<$shown>", expectedStable, stable)
        assertEquals("tail 不符合预期，输入：<$shown>", expectedTail, tail)
        assertEquals("切分必须无损，输入：<$shown>", text, stable + tail)
    }

    // ── 没有安全切点 ──

    @Test
    fun noBlankLine_hasNoSafeCut() {
        assertSplit("hello world", "", "hello world")
        assertSplit("a\nb\nc", "", "a\nb\nc")
        assertSplit("# 标题\n正文第一行\n正文第二行", "", "# 标题\n正文第一行\n正文第二行")
    }

    @Test
    fun blankFirstLine_isSafeCut() {
        // 首行就是空行：切点在它之后，stable 只有一个换行（UI 侧 isNotBlank 会跳过它）
        assertSplit("\n正文", "\n", "正文")
    }

    // ── 普通段落 ──

    @Test
    fun paragraphThenBlank_cutsAfterBlankLine() {
        assertSplit("第一段\n\n第二段", "第一段\n\n", "第二段")
        assertSplit("第一段\n\n第二段\n\n第三段", "第一段\n\n第二段\n\n", "第三段")
    }

    @Test
    fun multipleBlankLines_useLastSafePoint() {
        assertSplit("a\n\n\nb", "a\n\n\n", "b")
        assertSplit("a\n\n\n\nb", "a\n\n\n\n", "b")
    }

    @Test
    fun trailingWhitespaceTail_isMergedIntoStable() {
        // 尾部只剩空白 → stable 收下全文、tail 为空（不给 UI 一个"还在长"的空白尾巴）
        assertSplit("段落\n\n   ", "段落\n\n   ", "")
        assertSplit("段落\n\n", "段落\n\n", "")
        assertSplit("段落", "", "段落")
    }

    // ── ``` 围栏 ──

    @Test
    fun blankInsideUnclosedFence_isNotCut() {
        val input = "```kotlin\nval a = 1\n\nval b = 2"
        assertSplit(input, "", input)
    }

    @Test
    fun blankAfterClosedFence_isCut() {
        val input = "```kotlin\nval a = 1\n```\n\n后续段落"
        assertSplit(input, "```kotlin\nval a = 1\n```\n\n", "后续段落")
    }

    @Test
    fun indentedFence_isRecognized() {
        // 围栏允许缩进：判定用 trimStart()
        val input = "  ```\ncode\n\n  ```\n\ntail"
        assertSplit(input, "  ```\ncode\n\n  ```\n\n", "tail")
    }

    @Test
    fun stillOpenFenceGoesToPlainTextTail() {
        // 刚打出一个未闭合的围栏：已写完的段落进 stable，围栏本身留在纯文本尾部
        assertSplit("文本\n\n```", "文本\n\n", "```")
    }

    // ── $$ 公式块（独占行） ──

    @Test
    fun blankInsideUnclosedMathBlock_isNotCut() {
        val input = "\$\$\nx = 1\n\ny = 2"
        assertSplit(input, "", input)
    }

    @Test
    fun blankAfterClosedMathBlock_isCut() {
        val input = "\$\$\nx = 1\n\$\$\n\ntail"
        assertSplit(input, "\$\$\nx = 1\n\$\$\n\n", "tail")
    }

    @Test
    fun inlineDoubleDollar_isNotABlock() {
        // 行内 $$…$$ 不是块级公式，不该影响切点
        val input = "价格是 \$\$5\$\$ 元\n\ntail"
        assertSplit(input, "价格是 \$\$5\$\$ 元\n\n", "tail")
    }

    // ── \[ … \] 公式块 ──

    @Test
    fun blankInsideUnclosedBracketBlock_isNotCut() {
        val input = "\\[\nx = 1\n\ny = 2"
        assertSplit(input, "", input)
    }

    @Test
    fun blankAfterClosedBracketBlock_isCut() {
        val input = "\\[\nx = 1\n\\]\n\ntail"
        assertSplit(input, "\\[\nx = 1\n\\]\n\n", "tail")
    }

    @Test
    fun singleLineBracketBlock_isBalanced() {
        // 同一行内 \[ … \] 已配平，不算"进入了块"
        val input = "\\[ x = 1 \\]\n\ntail"
        assertSplit(input, "\\[ x = 1 \\]\n\n", "tail")
    }

    // ── \begin{…} 环境 ──

    @Test
    fun blankInsideUnclosedEnv_isNotCut() {
        val input = "\\begin{align}\nx = 1\n\ny = 2"
        assertSplit(input, "", input)
    }

    @Test
    fun blankAfterClosedEnv_isCut() {
        val input = "\\begin{align}\nx = 1\n\\end{align}\n\ntail"
        assertSplit(input, "\\begin{align}\nx = 1\n\\end{align}\n\n", "tail")
    }

    @Test
    fun envNestedInMath_doesNotCloseMath() {
        // 四种块互斥：$$\begin{aligned}…\end{aligned}$$ 里的 \end 不能把外层 $$ 判成已闭合
        val head = "\$\$\n\\begin{aligned}\nx &= 1\n\\end{aligned}\n\ny\n\$\$\n\n"
        assertSplit(head + "tail", head, "tail")
    }

    @Test
    fun fenceInsideMath_doesNotToggle() {
        // 在 $$ 块内部出现的 ``` 不开启围栏，因此块内空行照样不切
        val head = "\$\$\n```\n\n\$\$\n\n"
        assertSplit(head + "tail", head, "tail")
    }

    // ── 表格 ──

    @Test
    fun tableBlock_isNotSplitInTheMiddle() {
        val input = "| 列1 | 列2 |\n|---|---|\n| 1 | 2 |\n\n后续"
        val (stable, tail) = splitStreamingMarkdown(input)
        assertEquals("后续", tail)
        // 整个表格必须留在 stable 里，不能从表头/分隔行之间切开
        assertTrue("stable 丢了表格末行：<$stable>", stable.contains("| 1 | 2 |"))
        assertSplit(input, "| 列1 | 列2 |\n|---|---|\n| 1 | 2 |\n\n", "后续")
    }

    @Test
    fun tableBlockWithoutTrailingBlank_hasNoSafeCut() {
        val input = "| 列1 | 列2 |\n|---|---|\n| 1 | 2 |"
        assertSplit(input, "", input)
    }

    // ── 边界输入 ──

    @Test
    fun emptyAndBlankInput() {
        assertSplit("", "", "")
        assertSplit("   ", "   ", "")
        assertSplit("\n\n", "\n\n", "")
    }

    @Test
    fun crlfLineEndings_areHandled() {
        // 换行符原样保留，切点落在 \r\n 之后
        assertSplit("a\r\n\r\nb", "a\r\n\r\n", "b")
    }

    @Test
    fun stablePlusTail_alwaysEqualsInput() {
        val inputs = listOf(
            "",
            " ",
            "单行",
            "a\n\nb",
            "```\ncode\n\ncode\n```\n\nx",
            "\$\$\nmath\n\$\$\n\nx",
            "\\[\nmath\n\\]\n\nx",
            "\\begin{align}\nm\n\\end{align}\n\nx",
            "| a |\n|---|\n| 1 |\n\nx",
            "# 标题\n\n- 列表1\n- 列表2\n\n> 引用\n\n结尾"
        )
        inputs.forEach { text ->
            val (stable, tail) = splitStreamingMarkdown(text)
            assertEquals("切分必须无损：<${text.replace("\n", "\\n")}>", text, stable + tail)
            // 纯空白尾部必须并入 stable，不允许留一个"看起来还在长"的空白尾巴
            if (tail.isBlank()) {
                assertEquals("空白尾部应并入 stable：<${text.replace("\n", "\\n")}>", text, stable)
            }
        }
    }
}
