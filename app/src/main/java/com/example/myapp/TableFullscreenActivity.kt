package com.example.myapp

import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.text.font.FontWeight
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
                val bgColor = if (rowIdx % 2 == 0) rowEvenColor else rowOddColor
                Row(modifier = Modifier.fillMaxWidth().background(bgColor)) {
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
    val hasBlockLatex = markdown.contains("$$")
    val hasInlineLatex = !hasBlockLatex && looksLikeLatex(markdown)

    if (hasBlockLatex || hasInlineLatex) {
        FullscreenLatexCell(markdown = markdown, modifier = modifier)
    } else {
        val context = LocalContext.current
        val markwon = remember {
            Markwon.builder(context)
                .usePlugin(StrikethroughPlugin.create())
                .usePlugin(LinkifyPlugin.create())
                .usePlugin(JLatexMathPlugin.create(18f))
                .build()
        }
        val normalizedMarkdown = remember(markdown) { normalizeLatexDelimiters(markdown) }
        val spanned = remember(normalizedMarkdown) {
            try { markwon.toMarkdown(normalizedMarkdown) }
            catch (_: Exception) { android.text.SpannedString(normalizedMarkdown) }
        }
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
                tv.text = spanned
            },
            modifier = modifier
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun FullscreenLatexCell(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val normalized = remember(markdown) { normalizeLatexDelimiters(markdown) }
    val cleaned = normalized.replace("\n", " ").replace("\r", "")
    val escaped = cleaned
        .replace("%", "%%P%%")
        .replace("#", "%%H%%")
        .replace("\\", "\\\\")
        .replace("'", "\\'")
        .replace("\"", "\\\"")
        .replace("`", "\\`")
        .replace("</", "<\\/")
        .replace("-->", "-\\->")
        .replace("&", "\\x26")
        .replace("<", "\\x3c")
        .replace(">", "\\x3e")
        .replace("%%P%%", "%")
        .replace("%%H%%", "#")

    val html = remember(escaped) {
        """
        <!DOCTYPE html><html><head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width,initial-scale=1">
        <link rel="stylesheet" href="katex.min.css">
        <script src="katex.min.js"></script>
        <style>
        *{margin:0;padding:0}body{background:transparent;padding:4px 8px;font-size:16px;
        overflow-x:auto;line-height:1.6}
        </style></head><body>
        <div id="r"></div>
        <script>
        var t='$escaped';
        t=t.replace(/\$\$([\s\S]*?)\$\$/g,function(m,p1){
            var d=document.createElement('span');
            try{katex.render(p1.trim(),d,{displayMode:true,throwOnError:false,strict:false});}
            catch(e){d.textContent=p1;}
            return d.outerHTML;
        });
        t=t.replace(/\$([^$]*?[\\^_{}=+\-*/()<>|,;:!?[\]][^$]*?)\$/g,function(m,p1){
            var d=document.createElement('span');
            try{katex.render(p1.trim(),d,{displayMode:false,throwOnError:false,strict:false});}
            catch(e){d.textContent=p1;}
            return d.outerHTML;
        });
        document.getElementById('r').innerHTML=t;
        </script></body></html>
        """.trimIndent()
    }

    val lastHtml = remember { androidx.compose.runtime.mutableStateOf("") }

    AndroidView(
        factory = { ctx ->
            android.webkit.WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                webViewClient = object : android.webkit.WebViewClient() {
                    override fun onReceivedError(
                        view: android.webkit.WebView?,
                        request: android.webkit.WebResourceRequest?,
                        error: android.webkit.WebResourceError?
                    ) {}
                }
                loadDataWithBaseURL("file:///android_asset/katex/", html, "text/html", "UTF-8", null)
                lastHtml.value = html
            }
        },
        update = { webView ->
            if (lastHtml.value != html) {
                webView.loadDataWithBaseURL("file:///android_asset/katex/", html, "text/html", "UTF-8", null)
                lastHtml.value = html
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 30.dp, max = 500.dp)
            .horizontalScroll(rememberScrollState())
    )
}