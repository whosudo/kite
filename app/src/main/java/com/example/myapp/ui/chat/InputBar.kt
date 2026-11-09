package com.example.myapp.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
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
    onFullscreen: (() -> Unit)? = null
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
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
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
                        if (onFullscreen != null && value.count { it == '\n' } >= 1) {
                            IconButton(onClick = onFullscreen, modifier = Modifier.size(36.dp)) {
                                Text("⛶", fontSize = 16.sp, color = cs.onSurfaceVariant)
                            }
                        }
                        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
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
                                if (streaming) {
                                    Icon(Icons.Default.Close, "停止", modifier = Modifier.size(18.dp))
                                } else {
                                    Icon(Icons.Default.KeyboardArrowUp, "发送", modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
