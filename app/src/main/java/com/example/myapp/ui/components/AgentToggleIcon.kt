package com.example.myapp.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// ═══════════════════ Agent 快捷开关图标 ═══════════════════
//
// 输入栏里与「文件 / 图片 / 联网搜索」同列，所以必须和它们同一视觉重量：
// 18dp、单色 tint、不用多色渐变（否则一排图标里它会跳出来）。
//
// 用 Material 的 AutoAwesome（四角星）而不是机器人头：
//   · 机器人头在 18dp 下细节糊成一团，看不出是什么；
//   · 四角星在 18dp 下轮廓依然干净，且与「智能/自动」的语义一致；
//   · 与发送按钮的 spark 样式视觉同源，但那个是发送按钮专用，这里是独立开关。
//
// 状态表达靠 tint + 底色（与联网搜索按钮一致）：
//   关闭 = onSurfaceVariant + 无底色
//   开启 = primary + primaryContainer 圆形底

/** Agent 快捷开关图标。[enabled] 为 true 时用主色，表示当前会话已启用 Agent 引擎。 */
@Composable
fun AgentToggleIcon(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    tint: Color
) {
    Icon(
        imageVector = Icons.Default.AutoAwesome,
        // contentDescription 让 uiautomator / 读屏能定位到它（同列其他按钮也都有描述）
        contentDescription = if (enabled) "Agent 已开启" else "Agent 已关闭",
        modifier = modifier.size(18.dp),
        tint = tint
    )
}
