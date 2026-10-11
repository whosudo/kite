package com.example.myapp.ui.markdown

import android.content.Context
import android.util.Log
import android.widget.TextView
import io.noties.markwon.Markwon
import io.noties.markwon.ext.latex.JLatexMathPlugin
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.inlineparser.MarkwonInlineParserPlugin
import io.noties.markwon.linkify.LinkifyPlugin

// ═══════════════════════ Markdown 渲染 ═══════════════════════
//
// 集中存放 Markwon 实例与 LaTeX 分隔符归一化。
// 历史上这套配置在 Screens.kt 与 TableFullscreenActivity.kt 各存一份，改一处漏一处
// （例如插件注册顺序这种"看起来无关紧要"的差异就会让全部 Markdown 退化成原始文本）。

/**
 * 进程内共享的 [Markwon] 实例。
 *
 * **必须用 `applicationContext`**：早先版本直接把调用处的 Activity context 存进这个
 * 进程级单例，等于把第一个 Activity 永久留住（配置旋转也不会释放）。
 */
internal fun markwonInstance(context: Context): Markwon {
    if (_markwon == null) {
        _markwon = Markwon.builder(context.applicationContext)
            .usePlugin(StrikethroughPlugin.create())
            .usePlugin(LinkifyPlugin.create())
            // inline 解析器插件：JLatexMathPlugin 的 inlinesEnabled 依赖它，缺失会导致 build() 抛异常、
            // 进而所有 Markdown 回退为原始文本（** ## 不渲染）。必须在 JLatexMathPlugin 之前注册。
            .usePlugin(MarkwonInlineParserPlugin.create())
            .usePlugin(JLatexMathPlugin.create(18f) { builder ->
                builder.inlinesEnabled(true)
                builder.blocksEnabled(true)
            })
            .build()
    }
    return _markwon!!
}

private var _markwon: Markwon? = null

/**
 * 把 Markdown 渲染进 TextView —— **必须走 `Markwon.setMarkdown`，不要自己 `tv.text = markwon.toMarkdown(md)`**。
 *
 * 这是"LaTeX 公式不渲染"的根因：`JLatexMathPlugin` 依赖 `beforeSetText` / `afterSetText` 两个钩子
 * 去调度公式的异步 drawable（`JLatexAsyncDrawableSpan` 先画**原始 LaTeX 源码**当占位符，
 * 后台渲染完成后才替换成排版结果）。手工给 `tv.text` 赋值会跳过这两个钩子，异步 loader 永不启动，
 * 公式就永远停在"显示源码"的占位状态——看起来像渲染坏了，其实解析与插件都是好的。
 *
 * 用 `tv.tag` 记住上次渲染的文本，避免每次重组都重新解析。
 */
// 刻意捕 Throwable 而不是 Exception：JLatexMath 在字体/资源异常路径上抛的是 Error，
// 只捕 Exception 会让整条消息列表崩掉，而这里降级成"显示原文"是完全可接受的。
@Suppress("TooGenericExceptionCaught")
internal fun markwonSetText(tv: TextView, markdown: String) {
    if (tv.tag == markdown) return
    tv.tag = markdown
    try {
        markwonInstance(tv.context).setMarkdown(tv, markdown)
    } catch (e: Throwable) {
        Log.w("MarkwonSetText", "Markdown 渲染失败，回退为原文", e)
        tv.text = markdown
    }
}

// ── LaTeX 分隔符归一化 ────────────────────────────────

internal val latexInlineRegex = Regex("""\$[^$]*?[\\^_{}][^$]*?\$""")
internal val latexBlockRegex = Regex("""\$\$[\s\S]+?\$\$""")
internal val latexParenRegex = Regex("""\\\([^)]*?[\\^_{}][^)]*?\\\)""")
internal val latexBracketRegex = Regex("""\\\[[\s\S]+?\\]""")
internal val latexSquareBracketRegex = Regex("""\[[^\]]*?[\\^_{}][^\]]*?]""")
// 简单数学表达式: $a+b$, $x=1$, $n*2$ 等（不含 \\^_{} 但含数学运算符）
internal val latexSimpleMathRegex = Regex("""\$[^$]*?[=+\-*/()<>|,;][^$]*?\$""")

/** 将多种 LaTeX 分隔符统一转为 Markwon JLatexMath 认识的 `$$…$$`。
 *  用 lambda 返回字面替换，避免替换串中 $ 被当作分组引用而损坏内容。
 *
 *  **注意：ext-latex 的行内语法也是 `$$…$$`，不是 `$…$`。**
 *  反编译 `JLatexMathInlineProcessor` 可见：`specialCharacter()` 返回 `$`（36），
 *  但 `parse()` 用的正则是 `(\${2})([\s\S]+?)\1` —— 必须两个 `$` 才匹配。
 *  所以单 `$E=mc^2$` 只会触发解析器然后匹配失败、原样显示成文本。
 *  最后一条 replace 负责把单 `$…$` 补成 `$$…$$`。
 *
 *  该 replace 带两道守卫，避免误伤正文里的美元金额：
 *  · 前后不能再有 `$`（不碰已经是 `$$…$$` 的）；
 *  · 内容里必须含 `\ ^ _ = + * / { }` 之一，且首尾不能是空白。
 *    于是 `$E=mc^2$`、`$\alpha$` 会被转换，而 `$5 and $10`、`$100$` 保持原样。 */
internal fun normalizeLatexDelimiters(text: String): String {
    return try {
        text
            .replace(Regex("""\\\[([\s\S]*?)\\]""")) { m -> "$$" + m.groupValues[1] + "$$" }
            .replace(Regex("""\[(\s*[^\]]*?[\\^_{}][^\]]*?\s*)](?!\()""")) { m -> "$$" + m.groupValues[1] + "$$" }
            .replace(Regex("""\\\(([\s\S]*?)\\\)""")) { m -> "$$" + m.groupValues[1] + "$$" }
            .replace(
                Regex("""(?<!\$)\$(?!\s)([^\$\n]*?[\\^_=+*/{}][^\$\n]*?)(?<!\s)\$(?!\$)""")
            ) { m -> "$$" + m.groupValues[1] + "$$" }
    } catch (_: Exception) { text }
}
