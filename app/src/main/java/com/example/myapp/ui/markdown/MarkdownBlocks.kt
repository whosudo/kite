package com.example.myapp.ui.markdown

import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myapp.AppConfig
import com.example.myapp.TableFullscreenActivity
import com.example.myapp.resolveCodeBlockColors
import com.google.gson.Gson
import kotlinx.coroutines.launch

// ═══════════════════════ Markdown 解析与渲染 ═══════════════════════
//
// 从 Screens.kt 拆出。这一层只做"把 Markdown 字符串变成 Compose 可渲染的块"，
// 不碰会话状态、不碰网络，也不碰 SharedPreferences——因此可以单独阅读与测试。
//
// 约定（详见 AGENTS.md 坑 #8）：
// · 公式必须走 markwonSetText()，不能自己给 TextView.text 赋值；
// · ext-latex 的行内语法也是 $$…$$，单 $…$ 由 normalizeLatexDelimiters() 补齐。

data class CodeBlock(val language: String, val content: String)

/** 判断内容是否包含代码块 */
internal fun hasCodeBlock(content: String): Boolean = content.contains("```")

// ── Markdown 表格/公式解析 ──
sealed class MarkdownBlock {
    data class Text(val content: String) : MarkdownBlock()
    data class Table(
        val headers: List<String>,
        val alignments: List<TextAlign>,
        val rows: List<List<String>>
    ) : MarkdownBlock()
    data class Latex(val content: String) : MarkdownBlock()
}

private fun isTableSeparator(line: String): Boolean {
    return line.all { it == '|' || it == '-' || it == ':' || it == ' ' }
}

private fun parseTableRow(line: String): List<String> =
    line.removeSurrounding("|").split("|").map { it.trim() }

private fun parseAlignments(separator: String): List<TextAlign> =
    separator.removeSurrounding("|").split("|").map { cell ->
        val t = cell.trim()
        when {
            t.startsWith(":") && t.endsWith(":") -> TextAlign.Center
            t.endsWith(":") -> TextAlign.End
            else -> TextAlign.Start
        }
    }

fun parseMarkdownBlocks(markdown: String): List<MarkdownBlock> {
    val lines = markdown.lines()
    val blocks = mutableListOf<MarkdownBlock>()
    val textBuf = StringBuilder()
    var i = 0

    while (i < lines.size) {
        val line = lines[i].trim()

        // 检测 $$...$$ 块级公式
        if (line == "$$") {
            // 查找结束 $$
            val formulaLines = mutableListOf<String>()
            i++
            var found = false
            while (i < lines.size) {
                val fLine = lines[i]
                if (fLine.trim() == "$$") {
                    found = true
                    i++
                    break
                }
                formulaLines.add(fLine)
                i++
            }
            if (formulaLines.isNotEmpty()) {
                if (textBuf.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                    textBuf.clear()
                }
                blocks.add(MarkdownBlock.Latex(formulaLines.joinToString("\n")))
            } else if (!found) {
                // 没有闭合的 $$，当普通文本处理
                if (textBuf.isNotEmpty()) textBuf.append('\n')
                textBuf.append("$$")
            }
            continue
        }

        // 单行 $$formula$$ 形式
        if (line.startsWith("$$") && line.endsWith("$$") && line.length >= 4) {
            if (textBuf.isNotEmpty()) {
                blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                textBuf.clear()
            }
            blocks.add(MarkdownBlock.Latex(line.removeSurrounding("$$")))
            i++
            continue
        }

        // \[...\] 块级公式（单行或多行）
        if (line.startsWith("\\[") && line.endsWith("\\]") && line.length >= 4) {
            // 单行 \[formula\]
            if (textBuf.isNotEmpty()) {
                blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                textBuf.clear()
            }
            blocks.add(MarkdownBlock.Latex(line.substring(2, line.length - 2).trim().removeSurrounding("$")))
            i++
            continue
        }
        if (line == "\\[" || (line.startsWith("\\[") && !line.endsWith("\\]"))) {
            // 多行 \[ ... \]
            val formulaLines = mutableListOf<String>()
            if (line.length > 2) formulaLines.add(line.substring(2))
            i++
            var found = false
            while (i < lines.size) {
                val fLine = lines[i]
                if (fLine.trim() == "\\]" || fLine.trim().endsWith("\\]")) {
                    val last = fLine.trim()
                    if (last == "\\]") {
                        // pure closing line
                    } else {
                        formulaLines.add(last.removeSuffix("\\]"))
                    }
                    found = true
                    i++
                    break
                }
                formulaLines.add(fLine)
                i++
            }
            if (formulaLines.isNotEmpty()) {
                if (textBuf.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                    textBuf.clear()
                }
                blocks.add(MarkdownBlock.Latex(formulaLines.joinToString("\n")))
            } else if (!found) {
                if (textBuf.isNotEmpty()) textBuf.append('\n')
                textBuf.append("\\[")
            }
            continue
        }

        // \begin{env}...\end{env} 块级公式
        if (line.trimStart().startsWith("\\begin{")) {
            val envName = line.trim().removePrefix("\\begin{").substringBefore("}")
            val endTag = "\\end{$envName}"
            val startI = i
            if (line.contains(endTag)) {
                // 单行: \begin{...} ... \end{...}
                val content = line.substringAfter("\\begin{").substringBefore(endTag).substringAfter("}")
                if (content.isNotBlank()) {
                    if (textBuf.isNotEmpty()) {
                        blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                        textBuf.clear()
                    }
                    blocks.add(MarkdownBlock.Latex(line.trim()))
                    i++
                    continue
                }
            } else {
                // 多行: 收集直到 \end{envName}
                val formulaLines = mutableListOf(line)
                i++
                var found = false
                while (i < lines.size) {
                    if (lines[i].trim().startsWith(endTag)) {
                        formulaLines.add(lines[i].trim())
                        found = true
                        i++
                        break
                    }
                    formulaLines.add(lines[i])
                    i++
                }
                if (found) {
                    if (textBuf.isNotEmpty()) {
                        blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                        textBuf.clear()
                    }
                    blocks.add(MarkdownBlock.Latex(formulaLines.joinToString("\n")))
                    continue
                } else {
                    // 未找到闭合标签，回退当普通文本
                    i = startI
                }
            }
        }

        // \(...\) 行内公式（单独一行时作为 Latex 块渲染）
        if (line.startsWith("\\(") && line.endsWith("\\)") && line.length >= 4) {
            // 检查是否只有一个 \(...\) 对（多个时交给 normalizeLatexDelimiters 处理）
            val openCount = line.windowed(2).count { it == "\\(" }
            val closeCount = line.windowed(2).count { it == "\\)" }
            if (openCount == 1 && closeCount == 1) {
                if (textBuf.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                    textBuf.clear()
                }
                blocks.add(MarkdownBlock.Latex(line.substring(2, line.length - 2)))
                i++
                continue
            }
            // 多个 \(...\) 对，回退到文本处理（由 normalizeLatexDelimiters 处理）
        }

        // [ ... ] 形式的公式（单行，内容含 LaTeX 特征字符，排除 markdown 链接 [...](...)
        if (line.startsWith("[") && line.endsWith("]") && !line.contains("](") && line.length > 2) {
            val inner = line.substring(1, line.length - 1)
            if (inner.contains("\\") || inner.contains("{") || inner.contains("^") || inner.contains("_")) {
                if (textBuf.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                    textBuf.clear()
                }
                blocks.add(MarkdownBlock.Latex(inner.trim()))
                i++
                continue
            }
        }
        // [ ... ] 多行公式（以 [ 开头含 LaTeX 特征，但不以 ] 结尾，排除 markdown 链接）
        if (line.startsWith("[") && !line.contains("](")) {
            val afterBracket = line.substring(1)
            if (afterBracket.contains("\\") || afterBracket.contains("{") || afterBracket.contains("^")) {
                val startI = i
                val formulaLines = mutableListOf(afterBracket)
                i++
                var found = false
                while (i < lines.size) {
                    val fLine = lines[i]
                    if (fLine.trim().endsWith("]")) {
                        val last = fLine.trim()
                        if (last != "]") {
                            formulaLines.add(last.removeSuffix("]"))
                        }
                        found = true
                        i++
                        break
                    }
                    formulaLines.add(fLine)
                    i++
                }
                if (found && formulaLines.isNotEmpty()) {
                    if (textBuf.isNotEmpty()) {
                        blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                        textBuf.clear()
                    }
                    blocks.add(MarkdownBlock.Latex(formulaLines.joinToString("\n").trim()))
                    continue
                } else {
                    // 没找到闭合 ]，回退当普通文本
                    i = startI
                }
            }
        }

        // 表格检测
        if (line.startsWith("|") && line.endsWith("|") && i + 1 < lines.size) {
            val nextLine = lines[i + 1].trim()
            if (isTableSeparator(nextLine)) {
                if (textBuf.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                    textBuf.clear()
                }
                val headers = parseTableRow(line)
                val alignments = parseAlignments(nextLine)
                val rows = mutableListOf<List<String>>()
                i += 2
                while (i < lines.size) {
                    val rowLine = lines[i].trim()
                    if (rowLine.startsWith("|") && rowLine.endsWith("|")) {
                        rows.add(parseTableRow(rowLine))
                        i++
                    } else {
                        break
                    }
                }
                blocks.add(MarkdownBlock.Table(headers, alignments, rows))
                continue
            }
        }
        if (textBuf.isNotEmpty()) textBuf.append('\n')
        textBuf.append(lines[i])
        i++
    }

    if (textBuf.isNotEmpty()) {
        blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
    }
    return blocks.ifEmpty { listOf(MarkdownBlock.Text(markdown)) }
}

@Composable
fun InlineMarkdownCell(
    markdown: String,
    color: Color,
    fontSize: Float,
    modifier: Modifier = Modifier,
    maxLines: Int = 5
) {
    // LaTeX 通过 Markwon JLatexMath 统一渲染（行内/块级）
    val normalizedMarkdown = remember(markdown) { normalizeLatexDelimiters(markdown) }
    AndroidView(
        factory = {
            android.widget.TextView(it).apply {
                setPadding(0, 0, 0, 0)
                setTextColor(color.toArgb())
                textSize = fontSize
                setLineSpacing(0f, 1.2f)
                setTextIsSelectable(true)
                this.maxLines = maxLines
                ellipsize = android.text.TextUtils.TruncateAt.END
                highlightColor = android.graphics.Color.TRANSPARENT
            }
        },
        update = { tv ->
            tv.setTextColor(color.toArgb())
            markwonSetText(tv, normalizedMarkdown)
        },
        modifier = modifier
    )
}

@Composable
fun MarkdownTable(
    headers: List<String>,
    alignments: List<TextAlign>,
    rows: List<List<String>>,
    textColor: Color,
    modifier: Modifier = Modifier,
    appConfig: AppConfig = AppConfig()
) {
    var showFullscreen by remember { mutableStateOf(false) }
    val surfaceColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val rowEvenColor = Color.Transparent
    val rowOddColor = primaryColor.copy(alpha = 0.04f)

    val headerBgColor = if (appConfig.tableHeaderColor.isNotEmpty())
        try { Color(android.graphics.Color.parseColor(appConfig.tableHeaderColor)) }
        catch (_: Exception) { MaterialTheme.colorScheme.surfaceVariant }
    else MaterialTheme.colorScheme.surfaceVariant
    val onHeaderColor = if (appConfig.tableHeaderColor.isNotEmpty())
        try {
            val c = android.graphics.Color.parseColor(appConfig.tableHeaderColor)
            val lum = (0.299 * android.graphics.Color.red(c) +
                0.587 * android.graphics.Color.green(c) +
                0.114 * android.graphics.Color.blue(c)) / 255
            if (lum > 0.5) Color(0xFF1A1A1A) else Color(0xFFF0F0F0)
        } catch (_: Exception) { MaterialTheme.colorScheme.onSurfaceVariant }
    else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = surfaceColor.copy(alpha = 0.4f),
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box {
            Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                    color = headerBgColor
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        headers.forEachIndexed { idx, header ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = when (alignments.getOrElse(idx) { TextAlign.Start }) {
                                    TextAlign.Center -> Alignment.Center
                                    TextAlign.End -> Alignment.CenterEnd
                                    else -> Alignment.CenterStart
                                }
                            ) {
                                InlineMarkdownCell(
                                    markdown = header,
                                    color = onHeaderColor,
                                    fontSize = appConfig.tableFontSize,
                                    maxLines = 3
                                )
                            }
                        }
                    }
                }
                rows.forEachIndexed { rowIdx, row ->
                    val padded = row + List(maxOf(0, headers.size - row.size)) { "" }
                    val bgColor = if (rowIdx % 2 == 0) rowEvenColor else rowOddColor
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bgColor)
                    ) {
                        padded.take(headers.size).forEachIndexed { colIdx, cell ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = when (alignments.getOrElse(colIdx) { TextAlign.Start }) {
                                    TextAlign.Center -> Alignment.Center
                                    TextAlign.End -> Alignment.CenterEnd
                                    else -> Alignment.CenterStart
                                }
                            ) {
                                InlineMarkdownCell(
                                    markdown = cell,
                                    color = textColor,
                                    fontSize = appConfig.tableFontSize,
                                    maxLines = 8
                                )
                            }
                        }
                    }
                    if (rowIdx < rows.size - 1) {
                        Divider(
                            color = borderColor,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { showFullscreen = true }
                    .background(onPrimaryColor.copy(alpha = 0.25f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "\u26F6",
                    color = onPrimaryColor,
                    fontSize = 12.sp
                )
            }
        }
    }

    if (showFullscreen) {
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            val intent = android.content.Intent(context, TableFullscreenActivity::class.java).apply {
                putExtra("headers", ArrayList(headers))
                putExtra("alignments", ArrayList(alignments.map { a ->
                    when (a) {
                        TextAlign.Center -> "Center"
                        TextAlign.End -> "End"
                        else -> "Start"
                    }
                }))
                putExtra("rows", Gson().toJson(rows))
            }
            context.startActivity(intent)
            showFullscreen = false
        }
    }
}

@Composable
fun MarkdownText(
    markdown: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
    appConfig: AppConfig = AppConfig()
) {
    val context = LocalContext.current
    val blocks = remember(markdown) {
        try { parseMarkdownBlocks(markdown) }
        catch (_: Exception) { listOf(MarkdownBlock.Text(markdown)) }
    }
    val linkColor = MaterialTheme.colorScheme.primary

    Column(modifier = modifier.fillMaxWidth()) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Text -> {
                    if (block.content.isNotBlank()) {
                        val normalizedContent = remember(block.content) { normalizeLatexDelimiters(block.content) }
                        AndroidView(
                            factory = {
                                android.widget.TextView(it).apply {
                                    setPadding(0, 0, 0, 0)
                                    setTextColor(color.toArgb())
                                    setLinkTextColor(linkColor.toArgb())
                                    textSize = fontSize.value
                                    setLineSpacing(0f, 1.35f)
                                    setTextIsSelectable(true)
                                    setHighlightColor(Color.Transparent.toArgb())
                                    movementMethod =
                                        android.text.method.LinkMovementMethod.getInstance()
                                }
                            },
                            update = { tv ->
                                tv.setTextColor(color.toArgb())
                                tv.setLinkTextColor(linkColor.toArgb())
                                markwonSetText(tv, normalizedContent)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                is MarkdownBlock.Table -> {
                    MarkdownTable(
                        headers = block.headers,
                        alignments = block.alignments,
                        rows = block.rows,
                        textColor = color,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        appConfig = appConfig
                    )
                }
                is MarkdownBlock.Latex -> {
                    // 块级公式：Markwon JLatexMath 渲染（不再使用 KaTeX/WebView）
                    // $$ 独占一行是 JLatexMathPlugin 的块级语法
                    val latexMarkdown = "$$\n${block.content}\n$$"
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                android.widget.TextView(ctx).apply {
                                    setPadding(24, 24, 24, 24)
                                    gravity = android.view.Gravity.CENTER_HORIZONTAL
                                    setTextColor(color.toArgb())
                                    setTextIsSelectable(true)
                                    highlightColor = android.graphics.Color.TRANSPARENT
                                }
                            },
                            update = { tv ->
                                tv.setTextColor(color.toArgb())
                                markwonSetText(tv, latexMarkdown)
                            },
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CodeBlockView(
    code: String,
    language: String,
    modifier: Modifier = Modifier,
    appConfig: AppConfig = AppConfig()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    var showFullscreen by remember { mutableStateOf(false) }
    var showHtmlPreview by remember { mutableStateOf(false) }
    val isHtml = language.lowercase() in listOf("html", "htm", "xml")

    val themeColors = resolveCodeBlockColors(appConfig)
    val bgColor = try { Color(android.graphics.Color.parseColor(themeColors.bg)) } catch (_: Exception) { Color(0xFF1A1A2E) }
    val headerBg = try { Color(android.graphics.Color.parseColor(themeColors.header)) } catch (_: Exception) { Color(0xFF16213E) }
    val textColor = try { Color(android.graphics.Color.parseColor(themeColors.text)) } catch (_: Exception) { Color(0xFFE0E0E0) }
    val dividerColor = bgColor.copy(red = (bgColor.red + 0.1f).coerceAtMost(1f),
        green = (bgColor.green + 0.1f).coerceAtMost(1f),
        blue = (bgColor.blue + 0.1f).coerceAtMost(1f))

    val langLabel = language.ifEmpty { "code" }
    val langColor = remember(langLabel) {
        val hue = (langLabel.hashCode() and 0x7FFFFFFF) % 360
        Color.hsl(hue.toFloat(), 0.5f, 0.6f)
    }
    val copyColor = Color(0xFF888888)
    val copiedColor = Color(0xFF27C93F)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Color(0xFFFF5F56), CircleShape)
                    )
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Color(0xFFFFBD2E), CircleShape)
                    )
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Color(0xFF27C93F), CircleShape)
                    )
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = langColor.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = langLabel,
                            fontSize = 11.sp,
                            color = langColor,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isHtml) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showHtmlPreview = true }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("预览", fontSize = 11.sp, color = Color(0xFF4FC3F7))
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showFullscreen = true }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("全屏", fontSize = 11.sp, color = copyColor)
                    }
                    Spacer(Modifier.width(4.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("code", code))
                                copied = true
                                scope.launch {
                                    kotlinx.coroutines.delay(2000)
                                    copied = false
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (copied) "已复制" else "复制",
                            fontSize = 11.sp,
                            color = if (copied) copiedColor else copyColor,
                            fontWeight = if (copied) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
            Divider(color = dividerColor, thickness = 0.5.dp)
            val scrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .horizontalScroll(scrollState)
                    .padding(12.dp)
            ) {
                Text(
                    text = code,
                    color = textColor,
                    fontSize = appConfig.codeFontSize.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    lineHeight = (appConfig.codeFontSize + 7).sp,
                    softWrap = false,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }

    // 全屏代码查看
    if (showFullscreen) {
        Dialog(onDismissRequest = { showFullscreen = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = bgColor
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(headerBg)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = RoundedCornerShape(4.dp), color = langColor.copy(alpha = 0.2f)) {
                            Text(langLabel, fontSize = 11.sp, color = langColor, fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (copied) "已复制" else "复制",
                                fontSize = 11.sp,
                                color = if (copied) copiedColor else copyColor,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        cm.setPrimaryClip(android.content.ClipData.newPlainText("code", code))
                                        copied = true
                                        scope.launch { kotlinx.coroutines.delay(2000); copied = false }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                            IconButton(onClick = { showFullscreen = false }) {
                                Icon(Icons.Default.Close, "关闭", tint = copyColor)
                            }
                        }
                    }
                    Divider(color = dividerColor, thickness = 0.5.dp)
                    Row(
                        modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).padding(12.dp)
                    ) {
                        Text(code, color = textColor, fontSize = appConfig.codeFontSize.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            lineHeight = (appConfig.codeFontSize + 7).sp,
                            letterSpacing = 0.5.sp)
                    }
                }
            }
        }
    }

    // HTML 预览
    if (showHtmlPreview) {
        Dialog(onDismissRequest = { showHtmlPreview = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("HTML 预览", fontSize = 14.sp, fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f))
                        IconButton(onClick = { showHtmlPreview = false }) {
                            Icon(Icons.Default.Close, "关闭")
                        }
                    }
                    Divider()
                    android.webkit.WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        loadDataWithBaseURL(null, code, "text/html", "UTF-8", null)
                    }.let { webView ->
                        androidx.compose.ui.viewinterop.AndroidView(
                            factory = { webView },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

