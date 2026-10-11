package com.example.myapp.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ═══════════════════════ 通用设置行 ═══════════════════════
//
// 从 Screens.kt 拆出（原先顺带落在了 ui/chat/SessionSidebar.kt 里，但它是跨模块复用的，
// 不该属于 chat 包）。被 SessionSidebar 与 SearchSettingsDialogs 共用。
//
// 后续 ui/components/ 还会收拢更多同类原子：AppSliderItem / AppColorRow / OverflowMenu，
// 以及统一的全屏弹窗外壳 FullscreenDialog（现在有 5 种手写变体）。


@Composable
internal fun PrefSwitchRow(
    label: String,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onToggle() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.weight(1f))
        Text(
            text = if (enabled) "\u5f00" else "\u5173",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        )
    }
}

