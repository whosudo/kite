package com.example.myapp.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapp.ui.components.AgentToggleIcon
import com.example.myapp.ui.components.SendButtonIcon

// ═══════════════════ 输入栏（Calm Paper） ═══════════════════
//
// 悬浮圆角卡片：上方多行输入，下方一行功能图标 + 圆形发送按钮。
// 图标收进容器内，替代旧版"图标散落在输入框外"的布局。

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    isStreaming: Boolean,
    searchEnabled: Boolean,
    onToggleSearch: () -> Unit,
    onAttachFile: () -> Unit,
    onAttachImage: (() -> Unit)? = null,
    onFullscreen: (() -> Unit)? = null,
    /** Agent 引擎开关（会话级）。null 表示不展示该按钮。 */
    agentEnabled: Boolean = false,
    onToggleAgent: (() -> Unit)? = null,
    sendButtonStyle: String = "arrow_up"
) {
    val cs = MaterialTheme.colorScheme
    Surface(color = Color.Transparent) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                    TextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp, max = 120.dp),
                        placeholder = { Text("输入消息…", fontSize = 14.sp, color = cs.onSurfaceVariant.copy(alpha = 0.6f)) },
                        colors = TextFieldDefaults.textFieldColors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                            containerColor = Color.Transparent
                        ),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp),
                        maxLines = 4
                    )
                    InputActionRow(
                        value = value,
                        isStreaming = isStreaming,
                        searchEnabled = searchEnabled,
                        agentEnabled = agentEnabled,
                        sendButtonStyle = sendButtonStyle,
                        actions = InputActions(
                            onSend = onSend,
                            onAttachFile = onAttachFile,
                            onToggleSearch = onToggleSearch,
                            onAttachImage = onAttachImage,
                            onFullscreen = onFullscreen,
                            onToggleAgent = onToggleAgent
                        )
                    )
                }
            }
        }
    }
}

/**
 * 输入栏底部一排的图标回调集合。
 *
 * 收成一个不可变数据类，是为了避开 detekt 的 LongParameterList（阈值 8 个）。
 * 拆成多个 Composable 后仍然需要把这一堆回调传下去，逐个展开就是 11 个参数；
 * 归组后每个子组件的签名都能回到 4 个以内，而且调用处看着更清楚
 * （哪个回调属于哪一组一目了然）。
 */
private data class InputActions(
    val onSend: () -> Unit,
    val onAttachFile: () -> Unit,
    val onToggleSearch: () -> Unit,
    val onAttachImage: (() -> Unit)?,
    val onFullscreen: (() -> Unit)?,
    val onToggleAgent: (() -> Unit)?
)

/**
 * 输入框下方那一排功能图标 + 发送按钮。
 *
 * 拆成三个子组件（[AttachmentIcons] / [AgentToggleButton] / [SendCircleButton]）
 * 是因为 detekt 的 LongMethod 上限是 60 行；回调归入 [InputActions] 是为了
 * 避开 LongParameterList（阈值 8 个）。拆开后每个都只负责一件事。
 */
@Composable
private fun InputActionRow(
    value: String,
    isStreaming: Boolean,
    searchEnabled: Boolean,
    agentEnabled: Boolean,
    sendButtonStyle: String,
    actions: InputActions
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        AttachmentIcons(
            onAttachFile = actions.onAttachFile,
            onAttachImage = actions.onAttachImage,
            onToggleSearch = actions.onToggleSearch,
            searchEnabled = searchEnabled
        )
        // Agent 快捷开关：紧跟在「联网搜索」右边，与文件/图片同一排。
        // 从顶栏移下来是因为顶栏胶囊已放不下（模型 + 思考 + 角色再叠一个就会换行，
        // 长预设名更会把它们挤开）。
        actions.onToggleAgent?.let { toggle ->
            AgentToggleButton(enabled = agentEnabled, onClick = toggle)
        }
        if (actions.onFullscreen != null && value.count { it == '\n' } >= 1) {
            IconButton(onClick = actions.onFullscreen, modifier = Modifier.size(36.dp)) {
                Text("⛶", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
        SendCircleButton(isStreaming = isStreaming, style = sendButtonStyle, onSend = actions.onSend)
    }
}

/** 文件 / 图片 / 联网搜索三个工具图标。 */
@Composable
private fun AttachmentIcons(
    onAttachFile: () -> Unit,
    onAttachImage: (() -> Unit)?,
    onToggleSearch: () -> Unit,
    searchEnabled: Boolean
) {
    val cs = MaterialTheme.colorScheme
    IconButton(onClick = onAttachFile, modifier = Modifier.size(36.dp)) {
        Icon(Icons.Default.AttachFile, "附加文件", modifier = Modifier.size(18.dp),
            tint = cs.onSurfaceVariant)
    }
    if (onAttachImage != null) {
        IconButton(onClick = onAttachImage, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.AddPhotoAlternate, "附加图片", modifier = Modifier.size(18.dp),
                tint = cs.onSurfaceVariant)
        }
    }
    IconButton(onClick = onToggleSearch, modifier = Modifier.size(36.dp)) {
        Icon(
            if (searchEnabled) Icons.Default.Public else Icons.Default.Search,
            "联网搜索",
            modifier = Modifier.size(18.dp),
            tint = if (searchEnabled) cs.primary else cs.onSurfaceVariant
        )
    }
}

/** Agent 快捷开关：开启时带主色圆形底，与联网搜索按钮的状态表达一致。 */
@Composable
private fun AgentToggleButton(enabled: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (enabled) cs.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            AgentToggleIcon(
                enabled = enabled,
                tint = if (enabled) cs.primary else cs.onSurfaceVariant
            )
        }
    }
}

/** 圆形发送/停止按钮。 */
@Composable
private fun SendCircleButton(isStreaming: Boolean, style: String, onSend: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    FilledIconButton(
        onClick = {
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
            onSend()
        },
        modifier = Modifier.size(38.dp),
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (isStreaming) cs.errorContainer else cs.primary,
            contentColor = if (isStreaming) cs.onErrorContainer else cs.onPrimary
        )
    ) {
        androidx.compose.animation.Crossfade(targetState = isStreaming, label = "sendIcon") { streaming ->
            SendButtonIcon(
                style = style,
                isStreaming = streaming,
                tint = if (streaming) cs.onErrorContainer else cs.onPrimary
            )
        }
    }
}
