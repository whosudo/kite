package com.example.myapp.ui.chat

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ═══════════════════ 输入栏 ═══════════════════
//
// 从 Screens.kt 拆出。注意：历史上 ui/chat/InputBar.kt 曾是一次未完成拆分的产物
// （缺 onAttachImage 参数导致从未接线，成为死代码），已删除；本文件是完整版。


// ═══════════════════════════════════════════════════
//  输入栏
// ═══════════════════════════════════════════════════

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
    Surface(tonalElevation = 3.dp, shadowElevation = 8.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalAlignment = Alignment.Bottom
        ) {
            IconButton(
                onClick = onAttachFile,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(Icons.Default.AttachFile, "附加文件", modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onAttachImage != null) {
                IconButton(
                    onClick = onAttachImage,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, "附加图片", modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            TextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f).heightIn(min = 44.dp, max = 120.dp),
                placeholder = { Text("输入消息...", fontSize = 14.sp) },
                shape = RoundedCornerShape(22.dp),
                colors = TextFieldDefaults.textFieldColors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp),
                maxLines = 4
            )

            // 全屏按钮：文本超过 2 行时显示
            if (onFullscreen != null && value.count { it == '\n' } >= 1) {
                IconButton(
                    onClick = onFullscreen,
                    modifier = Modifier.size(40.dp)
                ) {
                    Text("⛶", fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            IconButton(
                onClick = onToggleSearch,
                modifier = Modifier.size(40.dp)
            ) {
                Text(
                    text = if (searchEnabled) "🌐" else "🔍",
                    fontSize = 16.sp
                )
            }

            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            FilledTonalIconButton(
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    onSend()
                },
                modifier = Modifier.size(44.dp)
            ) {
                androidx.compose.animation.Crossfade(targetState = isStreaming, label = "sendIcon") { streaming ->
                    if (streaming) {
                        Icon(Icons.Default.Close, "停止", modifier = Modifier.size(20.dp))
                    } else {
                        Icon(Icons.Default.Send, "发送", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

