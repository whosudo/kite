package com.example.myapp.ui.chat

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapp.AppConfig
import com.example.myapp.ChatMessage
import com.example.myapp.MessageAttachment
import com.example.myapp.ThinkingMode
import com.example.myapp.fileTypeEmoji
import com.example.myapp.formatFileSize
import com.example.myapp.util.hexLuminance
import com.example.myapp.ui.markdown.CodeBlockView
import com.example.myapp.ui.markdown.MarkdownText
import com.example.myapp.ui.markdown.StreamingMarkdownText
import com.example.myapp.ui.markdown.hasCodeBlock

// ═══════════════════════ 消息气泡 ═══════════════════════
//
// 从 Screens.kt 拆出。纯展示组件：只拿 message + 一堆回调，不直接碰会话状态、
// 不碰网络、不碰 SharedPreferences——所有"做什么"都由调用方通过 lambda 决定。
//
// 仍待改进：参数有 19 个（其中 10 个是 lambda），应该打成 MessageBubbleState +
// MessageBubbleActions 两个 data class。留到第 3 层做，避免一次性改动过大。

// ═══════════════════════════════════════════════════
//  消息气泡
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    message: ChatMessage,
    thinkingMode: ThinkingMode = ThinkingMode.OFF,
    showAvatars: Boolean = true,
    userAvatarPath: String = "",
    aiAvatarPath: String = "",
    followupQuestions: List<String>? = null,
    onFollowupClick: ((String) -> Unit)? = null,
    onRefreshFollowup: (() -> Unit)? = null,
    onEdit: ((String, List<MessageAttachment>) -> Unit)? = null,
    appConfig: AppConfig = AppConfig(),
    onImagePreview: ((base64: String, name: String) -> Unit)? = null,
    isReasoningActive: Boolean = false,
    thinkingElapsedMs: Long = 0L,
    onAiEdit: ((String) -> Unit)? = null,
    onRegenerate: (() -> Unit)? = null,
    onSwitchAlt: ((Int) -> Unit)? = null,
    alternativeCount: Int = 0,
    currentAltIndex: Int = 0,
    onDelete: (() -> Unit)? = null,
    onQuote: ((String) -> Unit)? = null
) {
    val isUser = message.role == "user"
    val context = LocalContext.current
    var isEditing by remember { mutableStateOf(false) }
    var editText by remember { mutableStateOf(message.content) }
    var showMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        // 用户头像（气泡上方）
        if (showAvatars && isUser) {
            Box(
                modifier = Modifier
                    .padding(end = 14.dp, bottom = 2.dp)
                    .size(24.dp)
                    .clip(CircleShape)
            ) {
                if (userAvatarPath.isNotEmpty()) {
                    val usrBmp = remember(userAvatarPath) {
                        try { BitmapFactory.decodeFile(userAvatarPath) } catch (_: Exception) { null }
                    }
                    if (usrBmp != null) {
                        Image(bitmap = usrBmp.asImageBitmap(), contentDescription = null,
                            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Text("👤", fontSize = 14.sp)
                    }
                } else {
                    Text("👤", fontSize = 14.sp)
                }
            }
        }
        // AI 头像（气泡上方）
        if (showAvatars && !isUser) {
            Box(
                modifier = Modifier
                    .padding(start = 14.dp, bottom = 2.dp)
                    .size(24.dp)
                    .clip(CircleShape)
            ) {
                if (aiAvatarPath.isNotEmpty()) {
                    val aiBmp = remember(aiAvatarPath) {
                        try { BitmapFactory.decodeFile(aiAvatarPath) } catch (_: Exception) { null }
                    }
                    if (aiBmp != null) {
                        Image(bitmap = aiBmp.asImageBitmap(), contentDescription = null,
                            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Text("🤖", fontSize = 14.sp)
                    }
                } else {
                    Text("🤖", fontSize = 14.sp)
                }
            }
        }
        // 思考内容。两种情形都要显示：
        // 1) 思考模式开启：照旧，流式期间自动展开、结束后延时折叠；
        // 2) 思考模式关闭但模型仍然返回了 reasoning（无法关闭思考的推理模型）：
        //    标题注明原因，并且**始终默认折叠**，不随流式自动展开。
        val reasoningForced = thinkingMode == ThinkingMode.OFF && message.reasoningContent.isNotEmpty()
        if (message.reasoningContent.isNotEmpty()) {
            var expanded by remember { mutableStateOf(false) }
            val wasReasoningActive = remember { mutableStateOf(isReasoningActive) }

            LaunchedEffect(isReasoningActive) {
                if (reasoningForced) {
                    // 默认折叠：这一档不自动展开
                    wasReasoningActive.value = isReasoningActive
                } else {
                    if (isReasoningActive) {
                        expanded = true
                    } else if (wasReasoningActive.value) {
                        kotlinx.coroutines.delay(1000)
                        expanded = false
                    }
                    wasReasoningActive.value = isReasoningActive
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .clickable { expanded = !expanded }
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (reasoningForced) "思考过程（该模型无法关闭思考）" else "思考过程",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                            fontWeight = FontWeight.Medium
                        )
                        if (!isReasoningActive && thinkingElapsedMs > 0) {
                            Spacer(Modifier.width(4.dp))
                            Text("(${thinkingElapsedMs / 1000}s)", fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.5f))
                        }
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.5f)
                        )
                    }
                    if (expanded) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = message.reasoningContent,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        // 附件显示在气泡上方
        if (message.attachments.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
            ) {
                message.attachments.forEach { att ->
                    if (att.isImage && att.base64Data.isNotEmpty()) {
                        // 图片附件
                        val bmp = remember(att.base64Data) {
                            try {
                                val bytes = android.util.Base64.decode(att.base64Data, android.util.Base64.NO_WRAP)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            } catch (_: Exception) { null }
                        }
                        if (bmp != null) {
                            val maxImgWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp * 0.7f
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = att.name,
                                modifier = Modifier
                                    .widthIn(max = maxImgWidth)
                                    .heightIn(max = 300.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onImagePreview?.invoke(att.base64Data, att.name) },
                                contentScale = ContentScale.Fit
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    } else {
                        // 文件附件芯片
                        val chipColor = if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceVariant
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = chipColor
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(fileTypeEmoji(att.type), fontSize = 14.sp)
                                Spacer(Modifier.width(4.dp))
                                Text(att.name, fontSize = 12.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 180.dp))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }

        // 消息内容（只有有内容才渲染）
        if (message.content.isNotEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Surface(
                    modifier = Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = { showMenu = true }
                    ),
                    shape = if (isUser) RoundedCornerShape(18.dp, 18.dp, 5.dp, 18.dp) else RoundedCornerShape(14.dp),
                    color = if (isUser && appConfig.userBubbleColor.isNotEmpty())
                        try { Color(android.graphics.Color.parseColor(appConfig.userBubbleColor)) }
                        catch (_: Exception) { MaterialTheme.colorScheme.primaryContainer }
                    else if (isUser) MaterialTheme.colorScheme.primaryContainer
                    else if (appConfig.aiBubbleColor.isNotEmpty())
                        try { Color(android.graphics.Color.parseColor(appConfig.aiBubbleColor)) }
                        catch (_: Exception) { Color.Transparent }
                    else Color.Transparent,
                    tonalElevation = 0.dp
                ) {
                    val onCustomBubble = { hex: String, fallback: Color ->
                        hexLuminance(hex)?.let { if (it > 0.5f) Color(0xFF1A1A1A) else Color(0xFFF0F0F0) } ?: fallback
                    }
                    val bubbleColor = if (isUser && appConfig.userBubbleColor.isNotEmpty())
                        onCustomBubble(appConfig.userBubbleColor, MaterialTheme.colorScheme.onPrimaryContainer)
                    else if (isUser) MaterialTheme.colorScheme.onPrimaryContainer
                    else if (appConfig.aiBubbleColor.isNotEmpty())
                        onCustomBubble(appConfig.aiBubbleColor, MaterialTheme.colorScheme.onSurface)
                    else MaterialTheme.colorScheme.onSurface
                    val content = message.content.ifEmpty { " " }
                    val screenWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
                    val maxWidth = if (isUser) screenWidth * 0.78f else screenWidth * 0.9f

                    Column(
                        modifier = Modifier.widthIn(max = maxWidth)
                    ) {
                        if (isUser) {
                            // 用户消息：可编辑
                            if (isEditing) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    TextField(
                                        value = editText,
                                        onValueChange = { editText = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = TextFieldDefaults.textFieldColors(
                                            textColor = bubbleColor,
                                            containerColor = Color.Transparent,
                                            focusedIndicatorColor = bubbleColor.copy(alpha = 0.5f),
                                            unfocusedIndicatorColor = bubbleColor.copy(alpha = 0.3f)
                                        ),
                                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = appConfig.messageFontSize.sp)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(onClick = { isEditing = false }) {
                                            Text("取消", color = bubbleColor.copy(alpha = 0.7f), fontSize = 12.sp)
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        TextButton(onClick = {
                                            isEditing = false
                                            if (editText.trim().isNotEmpty()) {
                                                onEdit?.invoke(editText.trim(), message.attachments)
                                            }
                                        }) {
                                            Text("重新发送", color = bubbleColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            } else {
                                Column {
                                    Text(
                                        text = content,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        color = bubbleColor,
                                        fontSize = appConfig.messageFontSize.sp,
                                        lineHeight = (appConfig.messageFontSize + 7).sp
                                    )
                                    if (onEdit != null) {
                                        Text(
                                            text = "编辑",
                                            fontSize = 10.sp,
                                            color = bubbleColor.copy(alpha = 0.3f),
                                            modifier = Modifier
                                                .align(Alignment.End)
                                                .padding(end = 10.dp, bottom = 4.dp)
                                                .clickable {
                                                    editText = message.content
                                                    isEditing = true
                                                }
                                        )
                                    }
                                }
                            }
                        } else {
                            // AI 消息
                            if (isEditing) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    TextField(
                                        value = editText,
                                        onValueChange = { editText = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = TextFieldDefaults.textFieldColors(
                                            textColor = bubbleColor,
                                            containerColor = Color.Transparent,
                                            focusedIndicatorColor = bubbleColor.copy(alpha = 0.5f),
                                            unfocusedIndicatorColor = bubbleColor.copy(alpha = 0.3f)
                                        ),
                                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = appConfig.messageFontSize.sp)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(onClick = { isEditing = false }) {
                                            Text("取消", color = bubbleColor.copy(alpha = 0.7f), fontSize = 12.sp)
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        TextButton(onClick = {
                                            isEditing = false
                                            if (editText.trim().isNotEmpty()) {
                                                onAiEdit?.invoke(editText.trim())
                                            }
                                        }) {
                                            Text("保存", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            } else if (isReasoningActive && !hasCodeBlock(content)) {
                                // 流式生成中：已完成的段落走 Markdown 渲染，仍在增长的最后一块用纯文本，
                                // 避免每个 token 重新解析整篇 Markdown（切分规则见 splitStreamingMarkdown）
                                StreamingMarkdownText(
                                    markdown = content,
                                    color = bubbleColor,
                                    fontSize = appConfig.messageFontSize.sp,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    appConfig = appConfig
                                )
                            } else if (!hasCodeBlock(content)) {
                                // 纯 Markdown
                                MarkdownText(
                                    markdown = content,
                                    color = bubbleColor,
                                    fontSize = appConfig.messageFontSize.sp,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    appConfig = appConfig
                                )
                            } else {
                                // 混合内容：用显式状态机解析
                                var inCode = false
                                var codeLang = ""
                                val codeBuf = StringBuilder()
                                val textBuf = StringBuilder()

                                for (line in content.lines()) {
                                    if (line.trimStart().startsWith("```")) {
                                        if (inCode) {
                                            // 关闭代码块
                                            CodeBlockView(
                                                code = codeBuf.toString(),
                                                language = codeLang,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                appConfig = appConfig
                                            )
                                            codeBuf.clear()
                                            inCode = false
                                        } else {
                                            // 先渲染之前积累的文本
                                            val t = textBuf.toString().trim()
                                            if (t.isNotEmpty()) {
                                                MarkdownText(markdown = t, color = bubbleColor, fontSize = appConfig.messageFontSize.sp,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                                    appConfig = appConfig)
                                            }
                                            textBuf.clear()
                                            // 打开代码块
                                            inCode = true
                                            codeLang = line.trim().removePrefix("```").trim()
                                        }
                                    } else {
                                        if (inCode) {
                                            if (codeBuf.isNotEmpty()) codeBuf.append('\n')
                                            codeBuf.append(line)
                                        } else {
                                            if (textBuf.isNotEmpty()) textBuf.append('\n')
                                            textBuf.append(line)
                                        }
                                    }
                                }
                                // 未关闭的代码块（流式传输中）
                                if (inCode && codeBuf.isNotEmpty()) {
                                    CodeBlockView(code = codeBuf.toString(), language = codeLang,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        appConfig = appConfig)
                                }
                                // 剩余文本
                                val t = textBuf.toString().trim()
                                if (t.isNotEmpty()) {
                                    MarkdownText(markdown = t, color = bubbleColor, fontSize = appConfig.messageFontSize.sp,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                        appConfig = appConfig)
                                }
                            }
                        }

                        // 底部操作按钮（仅 AI 消息）
                        if (!isUser && message.content.length > 5) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 左侧：备选切换 + token 用量 + 停止原因
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (alternativeCount > 1) {
                                        Text("◀", fontSize = 14.sp,
                                            color = if (currentAltIndex > 0) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
                                            modifier = Modifier.clickable { onSwitchAlt?.invoke(currentAltIndex - 1) })
                                        Text(" ${currentAltIndex + 1}/$alternativeCount ",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                                        Text("▶", fontSize = 14.sp,
                                            color = if (currentAltIndex < alternativeCount - 1) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
                                            modifier = Modifier.clickable { onSwitchAlt?.invoke(currentAltIndex + 1) })
                                    }
                                    if (message.totalTokens > 0) {
                                        if (alternativeCount > 1) Spacer(Modifier.width(8.dp))
                                        Text(
                                            (if (message.tokensEstimated) "~" else "") + "${message.totalTokens} tokens",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                        )
                                    }
                                    if (message.finishReason == "length") {
                                        Spacer(Modifier.width(6.dp))
                                        Text("· 已截断", fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
                                    }
                                }
                                // 右侧：操作按钮
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (onRegenerate != null) {
                                        Text("重试", fontSize = 10.sp,
                                            color = bubbleColor.copy(alpha = 0.3f),
                                            modifier = Modifier.clickable { onRegenerate.invoke() })
                                    }
                                    if (onAiEdit != null) {
                                        Text("编辑", fontSize = 10.sp,
                                            color = bubbleColor.copy(alpha = 0.3f),
                                            modifier = Modifier.clickable {
                                                editText = message.content
                                                isEditing = true
                                            })
                                    }
                                    Text("复制全部", fontSize = 10.sp,
                                        color = bubbleColor.copy(alpha = 0.3f),
                                        modifier = Modifier.clickable {
                                            val plain = content
                                                .replace(Regex("```[\\s\\S]*?```"), { it.value.replace("```", "") })
                                                .replace(Regex("[`*_#>\\[\\]()!]"), "")
                                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                            cm.setPrimaryClip(android.content.ClipData.newPlainText("message", plain))
                                            Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                                        })
                                }
                            }
                        }
                    }
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(text = { Text("复制") }, onClick = {
                        showMenu = false
                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("message", message.content))
                        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                    })
                    if (onQuote != null) {
                        DropdownMenuItem(text = { Text("引用") }, onClick = {
                            showMenu = false
                            onQuote.invoke(message.content)
                        })
                    }
                    if ((isUser && onEdit != null) || (!isUser && onAiEdit != null)) {
                        DropdownMenuItem(text = { Text("编辑") }, onClick = {
                            showMenu = false
                            editText = message.content
                            isEditing = true
                        })
                    }
                    if (!isUser && onRegenerate != null) {
                        DropdownMenuItem(text = { Text("重试") }, onClick = {
                            showMenu = false
                            onRegenerate.invoke()
                        })
                    }
                    if (onDelete != null) {
                        DropdownMenuItem(text = { Text("删除", color = MaterialTheme.colorScheme.error) }, onClick = {
                            showMenu = false
                            onDelete.invoke()
                        })
                    }
                }
            }
        }

        if (!isUser && followupQuestions != null && followupQuestions.isNotEmpty()) {
            Column(modifier = Modifier.padding(start = 20.dp, end = 40.dp, top = 4.dp)) {
                followupQuestions.forEachIndexed { idx, question ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clickable { onFollowupClick?.invoke(question) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${idx + 1}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                question,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                if (onRefreshFollowup != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            "🔄 换一批",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onRefreshFollowup.invoke() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }

}

