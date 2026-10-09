package com.example.myapp

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.myapp.ui.theme.MyAppTheme
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import io.noties.markwon.Markwon
import io.noties.markwon.ext.latex.JLatexMathPlugin
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.inlineparser.MarkwonInlineParserPlugin
import io.noties.markwon.linkify.LinkifyPlugin

class TableFullscreenActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

        val headers = intent.getStringArrayListExtra("headers")?.toList() ?: emptyList()
        val alignments = intent.getStringArrayListExtra("alignments")?.map {
            when (it) {
                "Center" -> TextAlign.Center
                "End" -> TextAlign.End
                else -> TextAlign.Start
            }
        } ?: emptyList()
        val rowsJson = intent.getStringExtra("rows") ?: "[]"
        val rows: List<List<String>> = Gson().fromJson(rowsJson, object : TypeToken<List<List<String>>>() {}.type)

        val prefs = getSharedPreferences("ai_chat_data", MODE_PRIVATE)
        val appConfig = loadAppConfig(prefs)

        setContent {
            MyAppTheme(appConfig = appConfig) {
                TableFullscreenContent(
                    headers = headers,
                    alignments = alignments,
                    rows = rows,
                    appConfig = appConfig
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TableFullscreenContent(
    headers: List<String>,
    alignments: List<TextAlign>,
    rows: List<List<String>>,
    appConfig: AppConfig = AppConfig()
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val headerColor = if (appConfig.tableHeaderColor.isNotEmpty())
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
    val textColor = MaterialTheme.colorScheme.onSurface
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val rowEvenColor = Color.Transparent
    val rowOddColor = primaryColor.copy(alpha = 0.04f)
    val bgColor = if (appConfig.tableFullscreenBgColor.isNotEmpty())
        try { Color(android.graphics.Color.parseColor(appConfig.tableFullscreenBgColor)) }
        catch (_: Exception) { MaterialTheme.colorScheme.background }
    else MaterialTheme.colorScheme.background
    val tableFontSize = appConfig.tableFontSize
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "\u26F6 \u8868\u683C",
                        fontSize = 18.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                    )
                },
                navigationIcon = { },
                actions = {
                    IconButton(onClick = { (context as? Activity)?.finish() }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "\u5173\u95ED",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        val vScroll = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .padding(paddingValues)
                .verticalScroll(vScroll)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerColor)
                    .padding(vertical = 4.dp)
            ) {
                headers.forEachIndexed { idx, header ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        contentAlignment = when (alignments.getOrElse(idx) { TextAlign.Start }) {
                            TextAlign.Center -> Alignment.Center
                            TextAlign.End -> Alignment.CenterEnd
                            else -> Alignment.CenterStart
                        }
                    ) {
                        SelectableMarkdownCell(
                            markdown = header,
                            color = onHeaderColor,
                            fontSize = tableFontSize + 2f
                        )
                    }
                }
            }
            rows.forEachIndexed { rowIdx, row ->
                val padded = row + List(maxOf(0, headers.size - row.size)) { "" }
                val rowBgColor = if (rowIdx % 2 == 0) rowEvenColor else rowOddColor
                Row(modifier = Modifier.fillMaxWidth().background(rowBgColor)) {
                    padded.take(headers.size).forEachIndexed { colIdx, cell ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            contentAlignment = when (alignments.getOrElse(colIdx) { TextAlign.Start }) {
                                TextAlign.Center -> Alignment.Center
                                TextAlign.End -> Alignment.CenterEnd
                                else -> Alignment.CenterStart
                            }
                        ) {
                            SelectableMarkdownCell(
                                markdown = cell,
                                color = textColor,
                                fontSize = tableFontSize + 2f
                            )
                        }
                    }
                }
                if (rowIdx < rows.size - 1) {
                    Divider(color = borderColor, thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
fun SelectableMarkdownCell(
    markdown: String,
    color: Color,
    fontSize: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val markwon = remember {
        Markwon.builder(context)
            .usePlugin(StrikethroughPlugin.create())
            .usePlugin(LinkifyPlugin.create())
            // inline 解析器：inlinesEnabled 依赖它，缺失会使 build() 抛异常、Markdown 回退为原始文本。
            .usePlugin(MarkwonInlineParserPlugin.create())
            .usePlugin(JLatexMathPlugin.create(18f) { builder ->
                builder.inlinesEnabled(true)
                builder.blocksEnabled(true)
            })
            .build()
    }
    val normalizedMarkdown = remember(markdown) { normalizeLatexDelimiters(markdown) }
    AndroidView(
        factory = {
            android.widget.TextView(it).apply {
                setPadding(0, 0, 0, 0)
                setTextColor(color.toArgb())
                textSize = fontSize
                setLineSpacing(0f, 1.3f)
                setTextIsSelectable(true)
                highlightColor = android.graphics.Color.TRANSPARENT
            }
        },
        update = { tv ->
            tv.setTextColor(color.toArgb())
            // 与 Screens.kt 同理：必须走 markwon.setMarkdown，否则 JLatexMathPlugin 的
            // beforeSetText / afterSetText 钩子不触发，公式会永远停在"原始 LaTeX 源码"的占位状态。
            if (tv.tag != normalizedMarkdown) {
                tv.tag = normalizedMarkdown
                try { markwon.setMarkdown(tv, normalizedMarkdown) }
                catch (_: Throwable) { tv.text = normalizedMarkdown }
            }
        },
        modifier = modifier
    )
}
