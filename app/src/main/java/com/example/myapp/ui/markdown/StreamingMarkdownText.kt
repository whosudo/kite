package com.example.myapp.ui.markdown

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.myapp.AppConfig
import com.example.myapp.splitStreamingMarkdown

/**
 * 流式回答的 Markdown 渲染。
 *
 * 只把**已经写完的段落**交给 [MarkdownText]，最后一个还在增长的段落用纯文本追加：
 * 既保住了实时富文本，又避免每个 token 重新解析整篇 Markdown。
 * 切分规则见 [splitStreamingMarkdown]。
 *
 * 注意 [MarkdownText] 内部用 `remember(markdown)` 缓存解析结果，而 Compose 的
 * `remember` 对 String 键是**按 equals 比较**的——因此当切点没变时（绝大多数 token），
 * 即便 `stable` 是新建的 String 实例、内容相同，也不会重新解析。
 */
@Composable
fun StreamingMarkdownText(
    markdown: String,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    appConfig: AppConfig = AppConfig()
) {
    val (stable, tail) = remember(markdown) { splitStreamingMarkdown(markdown) }
    Column(modifier.fillMaxWidth()) {
        if (stable.isNotBlank()) {
            MarkdownText(stable, color, fontSize, appConfig = appConfig)
        }
        if (tail.isNotBlank()) {
            Text(
                text = tail,
                color = color,
                fontSize = fontSize,
                lineHeight = (fontSize.value + 7).sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
