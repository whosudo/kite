package com.example.myapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ═══════════════════ Calm Paper 设计系统 ═══════════════════
//
// UI 重设计（design/ui_redesign.html）的共享组件。
// 颜色全部从 MaterialTheme.colorScheme 派生（calm 主题在 Theme.kt 里注入设计令牌），
// 因此其余 6 套主题下这些组件也能正常工作。
// 约定：ui/ 层纯展示，不碰 prefs / 网络。

/** 语义色对（背景, 前景）。Danger 走 scheme 的 error 系；其余按明暗自适应。 */
@Composable
internal fun calmToneColors(tone: CalmTone): Pair<Color, Color> {
    val cs = MaterialTheme.colorScheme
    val dark = cs.background.luminance() < 0.5f
    return when (tone) {
        CalmTone.Neutral -> cs.surfaceVariant to cs.onSurfaceVariant
        CalmTone.Accent -> cs.primaryContainer to cs.onPrimaryContainer
        CalmTone.Success -> {
            val fg = if (dark) Color(0xFF4ADE80) else Color(0xFF16A34A)
            fg.copy(alpha = if (dark) 0.15f else 0.10f) to fg
        }
        CalmTone.Danger -> cs.errorContainer to cs.error
        CalmTone.Warning -> {
            val fg = if (dark) Color(0xFFFBBF24) else Color(0xFFD97706)
            fg.copy(alpha = if (dark) 0.15f else 0.10f) to fg
        }
        CalmTone.Info -> {
            val fg = if (dark) Color(0xFF60A5FA) else Color(0xFF2563EB)
            fg.copy(alpha = if (dark) 0.15f else 0.10f) to fg
        }
    }
}

/** 白底 + 细边框 + 20dp 圆角的卡片（替代老式大灰块）。 */
@Composable
internal fun CalmCard(
    modifier: Modifier = Modifier,
    corner: Dp = 20.dp,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(corner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) { content() }
}

/** 分组小标题（全大写感、弱化色）。 */
@Composable
internal fun CalmSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = modifier.padding(horizontal = 4.dp, vertical = 6.dp)
    )
}

/** 小徽章：上下文窗口 / 视觉 / 推理 / 可用 / 鉴权失败 等。 */
@Composable
internal fun CalmBadge(text: String, tone: CalmTone = CalmTone.Neutral) {
    val (bg, fg) = calmToneColors(tone)
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        color = fg,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    )
}

/** 胶囊 chip：提供商 / 分类过滤。selected 时强调色实底。 */
@Composable
internal fun CalmChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val dark = cs.background.luminance() < 0.5f
    Text(
        text = text,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Medium,
        color = if (selected) (if (dark) cs.onPrimary else cs.onPrimary) else cs.onSurfaceVariant,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) cs.primary else cs.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 7.dp)
    )
}

/** 分段控件（替代老式 TabRow）：基本配置/模型管理/密钥、故障转移/轮询 等。 */
@Composable
internal fun CalmSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(cs.surfaceVariant)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEachIndexed { idx, opt ->
            val on = idx == selectedIndex
            Text(
                text = opt,
                fontSize = 12.5.sp,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                color = if (on) cs.onSurface else cs.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (on) cs.surface else Color.Transparent)
                    .clickable { onSelect(idx) }
                    .padding(vertical = 7.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

/** 开关行：标题 + 可选副标题 + Switch。 */
@Composable
internal fun CalmSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp))
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

/** 设置中心列表行：彩色圆角方块图标 + 标题/副标题 + 箭头。 */
@Composable
internal fun CalmSettingRow(
    icon: ImageVector,
    tone: CalmTone,
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null
) {
    val (bg, fg) = calmToneColors(tone)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp))
            }
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(16.dp))
    }
}

/** 滑杆行：标签 + 数值胶囊 + 细轨滑杆。 */
@Composable
internal fun CalmSliderRow(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 13.sp, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(
                valueText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(cs.surfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = cs.primary,
                activeTrackColor = cs.primary,
                inactiveTrackColor = cs.surfaceVariant
            )
        )
    }
}

/** 搜索输入框：灰底圆角 + 放大镜图标。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalmSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, fontSize = 13.sp) },
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
        },
        shape = RoundedCornerShape(13.dp),
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp),
        colors = TextFieldDefaults.textFieldColors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    )
}

/** 填充式表单字段：标签在上 + 灰底圆角输入（替代老式浮动标签 OutlinedTextField）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalmFilledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    trailing: @Composable (() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp))
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = if (placeholder.isNotEmpty()) {
                { Text(placeholder, fontSize = 13.sp) }
            } else null,
            shape = RoundedCornerShape(12.dp),
            singleLine = singleLine,
            trailingIcon = trailing,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp),
            colors = TextFieldDefaults.textFieldColors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        )
    }
}
