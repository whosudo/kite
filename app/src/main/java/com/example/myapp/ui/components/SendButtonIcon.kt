package com.example.myapp.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowCircleUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

// ═══════════════════ 发送按钮图标 ═══════════════════
//
// 输入栏的圆形按钮与外观设置里的预览共用同一份映射，避免两处各写一套 when 后走样。
// 流式时固定「停止」，与旧版行为一致：此时 style 完全不参与决策。

/** 发送按钮图标。流式中一律显示停止图标，否则按 [style] 取 [sendButtonVector]。 */
@Composable
fun SendButtonIcon(
    style: String,
    isStreaming: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    Icon(
        imageVector = if (isStreaming) Icons.Default.Close else sendButtonVector(style),
        contentDescription = if (isStreaming) "停止" else "发送",
        modifier = modifier.size(if (isStreaming) 18.dp else 22.dp),
        tint = tint
    )
}

/**
 * style → 图标。id 与 `sendButtonStyles` 一一对应；
 * `arrow_up` 与任何未知 id（旧配置、手改 JSON）都回退到箭头，不至于画出空白按钮。
 */
internal fun sendButtonVector(style: String): ImageVector = when (style) {
    "plane" -> Icons.Default.Send
    "ring_arrow" -> Icons.Default.ArrowCircleUp
    "spark" -> Icons.Default.AutoAwesome
    "double_arrow" -> Icons.Default.KeyboardDoubleArrowUp
    else -> Icons.Default.KeyboardArrowUp
}
