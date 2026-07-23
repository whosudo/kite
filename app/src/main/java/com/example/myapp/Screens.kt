package com.example.myapp

import com.example.myapp.agent.AgentEngine
import com.example.myapp.agent.AgentEvent
import com.example.myapp.agent.AgentStepData
import com.example.myapp.agent.ApprovalPolicy
import com.example.myapp.agent.RiskLevel
import com.example.myapp.agent.Tool
import com.example.myapp.agent.ToolContext
import com.example.myapp.agent.ToolRegistry
import android.annotation.SuppressLint
import android.content.SharedPreferences
import android.os.Build
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalConfiguration
import io.noties.markwon.Markwon
import io.noties.markwon.ext.latex.JLatexMathPlugin
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.linkify.LinkifyPlugin
import com.google.gson.Gson
import java.io.File
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ═══════════════════════════════════════════════════
//  文件编码与类型处理
// ═══════════════════════════════════════════════════

private const val MAX_FILE_SIZE = 5 * 1024 * 1024L // 5MB

private val imageExtensions = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp")
private val binaryExtensions = setOf(
    "exe", "dll", "so", "dylib", "bin", "dat", "o", "a", "lib",
    "zip", "rar", "7z", "tar", "gz", "bz2", "xz",
    "mp3", "mp4", "avi", "mkv", "mov", "wav", "flac", "ogg",
    "class", "jar", "apk", "dex",
    "sqlite", "db"
)

private fun copyImageToInternal(context: android.content.Context, uri: Uri, filename: String): String {
    return try {
        val dir = java.io.File(context.filesDir, "avatars")
        if (!dir.exists()) dir.mkdirs()
        val file = java.io.File(dir, filename)
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        file.absolutePath
    } catch (_: Exception) { "" }
}

private fun readFileContent(bytes: ByteArray): String {
    val utf8 = String(bytes, Charsets.UTF_8)
    if (!utf8.contains('�')) return utf8
    for (charset in listOf("GB18030", "GBK", "GB2312")) {
        try {
            val decoded = String(bytes, charset(charset))
            if (!decoded.contains('�')) return decoded
        } catch (_: Exception) {}
    }
    return String(bytes, Charsets.ISO_8859_1)
}

private fun sanitizeFileName(name: String): String =
    name.replace(Regex("[`#|\\[\\]\n\r]"), "_")

private fun formatFileSize(bytes: Long): String = when {
    bytes < 1024 -> "${bytes}B"
    bytes < 1024 * 1024 -> "${bytes / 1024}KB"
    else -> String.format("%.1fMB", bytes / (1024.0 * 1024.0))
}

private fun fileTypeEmoji(ext: String): String = when (ext.lowercase()) {
    in imageExtensions -> "🖼️"
    "docx", "doc" -> "📝"
    "xlsx", "xls" -> "📊"
    "pptx", "ppt" -> "📑"
    "pdf" -> "📕"
    "md" -> "📋"
    "json", "xml", "yaml", "yml" -> "⚙️"
    "kt", "java", "py", "js", "ts", "go", "rs", "c", "cpp", "swift" -> "💻"
    "sh", "bash" -> "⌨️"
    "sql" -> "🗃️"
    "txt" -> "📄"
    else -> "📎"
}

/** 待用户确认的工具调用（审批门）。 */
data class PendingConfirmation(
    val toolName: String,
    val toolDesc: String,
    val argsPretty: String,
    val risk: RiskLevel,
    val deferred: kotlinx.coroutines.CompletableDeferred<Boolean>
)

// ═══════════════════════════════════════════════════
//  聊天主界面
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(prefs: SharedPreferences, appConfig: AppConfig, onAppConfigChange: (AppConfig) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    // ── ViewModel（承载核心数据状态 + 防抖持久化）──
    val vm: ChatViewModel = viewModel(factory = ChatViewModel.Factory(prefs))

    // ── 数据（所有权在 ViewModel，此处以 by 委托复用原变量名）──
    val sessions = vm.sessions
    var activeSessionId by vm.activeSessionIdState
    val providers = vm.providers
    var providerIndex by vm.providerIndexState
    var modelIndex by vm.modelIndexState

    // ── UI 状态 ──
    var input by remember { mutableStateOf("") }
    var isStreaming by vm.isStreamingState
    var streamingJob by vm.streamingJobState
    var showSettings by remember { mutableStateOf(false) }
    var showAppearanceSettings by remember { mutableStateOf(false) }
    var showModelSearch by remember { mutableStateOf(false) }
    var showSettingsHub by remember { mutableStateOf(false) }
    var showMemorySettings by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showPresetSelector by remember { mutableStateOf(false) }
    var showPresetManager by remember { mutableStateOf(false) }
    var pendingEditPresetId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteSessionId by remember { mutableStateOf<String?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var autoScroll by remember { mutableStateOf(prefs.getBoolean("auto_scroll", true)) }
    var searchConfig by remember { mutableStateOf(loadSearchConfig(prefs)) }
    var webFetchConfig by remember { mutableStateOf(loadWebFetchConfig(prefs)) }
    var showSearchSettings by remember { mutableStateOf(false) }
    var showWebFetchSettings by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }
    var showSessionSettings by remember { mutableStateOf(false) }
    var showDefaultSessionSettings by remember { mutableStateOf(false) }
    var showFullscreenInput by remember { mutableStateOf(false) }
    var showProviderTemplatePicker by remember { mutableStateOf(false) }
    var viewingUrl by remember { mutableStateOf<String?>(null) }
    var pendingConfirmation by remember { mutableStateOf<PendingConfirmation?>(null) }
    var pendingRenameSessionId by remember { mutableStateOf<String?>(null) }
    var batchDeleteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isBatchMode by remember { mutableStateOf(false) }
    var thinkingStartTime by remember { mutableStateOf(0L) }
    var thinkingElapsedMs by remember { mutableStateOf(0L) }
    var renameText by remember { mutableStateOf("") }
    var followupQuestionsMap by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var attachedFiles by remember { mutableStateOf<List<AttachedFile>>(emptyList()) }
    var parsingCount by remember { mutableStateOf(0) }
    var showFilePreview by remember { mutableStateOf<AttachedFile?>(null) }
    var previewImageBase64 by remember { mutableStateOf<String?>(null) }
    var previewImageName by remember { mutableStateOf("") }
    var linkContents by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var expandedLinks by remember { mutableStateOf<Set<Int>>(emptySet()) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        val existingUris = attachedFiles.map { it.uri }.toSet()
        scope.launch(Dispatchers.IO) {
            val toProcess = uris.count { it.toString() !in existingUris }
            withContext(Dispatchers.Main) { parsingCount += toProcess }
            suspend fun addParsed(af: AttachedFile) = withContext(Dispatchers.Main) {
                attachedFiles = attachedFiles + af
                parsingCount = (parsingCount - 1).coerceAtLeast(0)
            }
            for (uri in uris) {
                if (uri.toString() in existingUris) continue
                val rawName = try {
                    val cursor = context.contentResolver.query(uri, null, null, null, null)
                    val name = cursor?.use {
                        val idx = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0 && it.moveToFirst()) it.getString(idx) else null
                    }
                    name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "文件"
                } catch (_: Exception) {
                    uri.lastPathSegment ?: "文件"
                }
                val fileName = Uri.decode(rawName)
                val ext = fileName.substringAfterLast('.', "").lowercase()

                try {
                    val fileSize = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use {
                        it.length
                    } ?: -1L

                    if (fileSize > MAX_FILE_SIZE) {
                        addParsed(AttachedFile(
                            name = fileName, uri = uri.toString(), type = ext, fileSize = fileSize,
                            content = "> 文件 `$fileName` 超过 5MB 限制 (${formatFileSize(fileSize)})"
                        ))
                        continue
                    }

                    if (ext in binaryExtensions) {
                        addParsed(AttachedFile(
                            name = fileName, uri = uri.toString(), type = ext, fileSize = fileSize,
                            content = "> 不支持的二进制格式: .$ext"
                        ))
                        continue
                    }

                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: continue

                    if (ext in imageExtensions) {
                        // 图片 → 缩放后 base64（最大 512px，JPEG 质量 80%）
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                        val maxDim = maxOf(opts.outWidth, opts.outHeight)
                        val sample = if (maxDim > 512) (maxDim / 512).coerceAtLeast(1) else 1
                        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                        val scaled = if (bmp != null && maxOf(bmp.width, bmp.height) > 512) {
                            val scale = 512f / maxOf(bmp.width, bmp.height)
                            Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
                        } else bmp
                        val outStream = java.io.ByteArrayOutputStream()
                        scaled?.compress(Bitmap.CompressFormat.JPEG, 80, outStream)
                        scaled?.recycle(); if (scaled != bmp) bmp?.recycle()
                        val resizedBytes = outStream.toByteArray()
                        val base64 = android.util.Base64.encodeToString(resizedBytes, android.util.Base64.NO_WRAP)
                        val sendContent = "![${sanitizeFileName(fileName)}](data:image/jpeg;base64,$base64)"
                        addParsed(AttachedFile(
                            name = fileName, uri = uri.toString(), type = ext,
                            isImage = true, base64Data = base64, fileSize = fileSize,
                            content = sendContent
                        ))
                    } else if (ext in DocumentParser.supportedExtensions) {
                        val parsed = DocumentParser.parseDocument(fileName, bytes)
                        addParsed(AttachedFile(
                            name = fileName, content = parsed,
                            uri = uri.toString(), type = ext, fileSize = fileSize
                        ))
                    } else if (ext in setOf("doc", "xls", "ppt")) {
                        addParsed(AttachedFile(
                            name = fileName,
                            content = "暂不支持旧版 Office 格式 .$ext，请在 Office 中另存为 .${ext}x（如 .docx/.xlsx/.pptx）后重试",
                            uri = uri.toString(), type = ext, fileSize = fileSize
                        ))
                    } else {
                        val content = readFileContent(bytes)
                        val langMap = mapOf(
                            "kt" to "kotlin", "kts" to "kotlin", "java" to "java",
                            "py" to "python", "js" to "javascript", "ts" to "typescript",
                            "html" to "html", "css" to "css", "xml" to "xml",
                            "json" to "json", "yaml" to "yaml", "yml" to "yaml",
                            "md" to "markdown", "txt" to "", "sh" to "bash",
                            "sql" to "sql", "go" to "go", "rs" to "rust",
                            "cpp" to "cpp", "c" to "c", "h" to "c",
                            "swift" to "swift", "gradle" to "groovy"
                        )
                        val lang = langMap[ext] ?: ""
                        val mdContent = if (lang.isNotEmpty()) {
                            "```$lang\n${content.trim()}\n```"
                        } else if (ext in listOf("txt", "md")) {
                            content.trim()
                        } else {
                            "```\n${content.trim()}\n```"
                        }
                        addParsed(AttachedFile(
                            name = fileName, content = mdContent,
                            uri = uri.toString(), type = ext, fileSize = fileSize
                        ))
                    }
                } catch (e: Exception) {
                    addParsed(AttachedFile(
                        name = fileName, uri = uri.toString(), type = ext,
                        content = "> 读取 `$fileName` 失败: ${e.message}"
                    ))
                }
            }
        }
    }

    fun copyImageToInternal(uri: Uri, filename: String): String =
        com.example.myapp.copyImageToInternal(context, uri, filename)

    val userAvatarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val path = copyImageToInternal(uri, "user_avatar.png")
            if (path.isNotEmpty()) {
                onAppConfigChange(appConfig.copy(userAvatarPath = path))
                saveAppConfig(prefs, appConfig.copy(userAvatarPath = path))
            }
        }
    }

    val aiAvatarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val path = copyImageToInternal(uri, "ai_avatar.png")
            if (path.isNotEmpty()) {
                onAppConfigChange(appConfig.copy(aiAvatarPath = path))
                saveAppConfig(prefs, appConfig.copy(aiAvatarPath = path))
            }
        }
    }

    val backgroundLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val path = copyImageToInternal(uri, "chat_background.png")
            if (path.isNotEmpty()) {
                onAppConfigChange(appConfig.copy(chatBackgroundPath = path))
                saveAppConfig(prefs, appConfig.copy(chatBackgroundPath = path))
            }
        }
    }

    // ── 导出/导入配置 ──
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val json = exportAllToJson(prefs)
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(json.toByteArray(Charsets.UTF_8))
                    }
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        Toast.makeText(context, "✅ 配置已导出", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        Toast.makeText(context, "❌ 导出失败: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    var showImportConfirm by remember { mutableStateOf(false) }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val json = context.contentResolver.openInputStream(uri)?.use { isr ->
                        isr.bufferedReader(Charsets.UTF_8).readText()
                    } ?: throw Exception("无法读取文件")
                    val success = importAllFromJson(prefs, json)
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        if (success) {
                            Toast.makeText(context, "✅ 导入成功，请重启应用以生效", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "❌ 导入失败：文件格式不正确", Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: Exception) {
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        Toast.makeText(context, "❌ 导入失败: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    // 导入确认弹窗
    if (showImportConfirm) {
        AlertDialog(
            onDismissRequest = { showImportConfirm = false },
            title = { Text("导入配置") },
            text = { Text("导入将覆盖当前所有设置、对话和预设，确定要继续吗？") },
            confirmButton = {
                TextButton(onClick = {
                    showImportConfirm = false
                    importLauncher.launch(arrayOf("application/json"))
                }) { Text("确定", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showImportConfirm = false }) { Text("取消") }
            }
        )
    }

    // ── 当前会话 ──
    val activeSession = sessions.find { it.id == activeSessionId } ?: sessions.firstOrNull()
    ?: run {
        val ds = loadDefaultSessionSettings(prefs)
        ChatSession(id = generateId(), title = "新对话",
            temperature = ds.temperature, maxTokens = ds.maxTokens,
            sessionSettings = ds)
    }.also { sessions.add(it) }

    val displayProvider = providers.getOrElse(providerIndex) { providers.firstOrNull() ?: ApiProvider("未配置", "") }
    val displayModel = displayProvider.models.getOrElse(modelIndex) { "" }

    // ── 持久化（委托给 ViewModel + PrefsRepository）──

    fun saveAll() = vm.saveAll()

    // ── 发消息（用 sessionId 查找，避免协程捕获旧引用）──

    fun stopStreaming() = vm.stopStreaming()

    fun sendMessage() {
        if (isStreaming) {
            stopStreaming()
            return
        }

        val textInput = input.trim()
        if (textInput.isEmpty() && attachedFiles.isEmpty()) return

        // 构建附件数据
        val msgAttachments = attachedFiles.map { af ->
            val mime = if (af.isImage) when (af.type) {
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "gif" -> "image/gif"
                "webp" -> "image/webp"
                "bmp" -> "image/bmp"
                else -> "image/jpeg"
            } else ""
            MessageAttachment(
                name = af.name, type = af.type, isImage = af.isImage,
                base64Data = af.base64Data, contentForApi = af.content, mimeType = mime
            )
        }
        // API 发送内容：仅非图片文件拼入文本（图片走多模态格式）
        val nonImageFiles = attachedFiles.filter { !it.isImage }
        val filePrefix = if (nonImageFiles.isNotEmpty()) {
            "## 📎 附件内容\n\n" + nonImageFiles.joinToString("\n\n---\n\n") {
                "### ${sanitizeFileName(it.name)}\n\n${it.content}"
            } + "\n\n---\n\n"
        } else ""
        val textForApi = if (filePrefix.isNotEmpty()) filePrefix + textInput else textInput

        val freshProviders = loadProviders(prefs)
        val prov = freshProviders.getOrElse(loadSelectedProviderIndex(prefs)) {
            freshProviders.firstOrNull() ?: ApiProvider("未配置", "")
        }
        val modIdx = loadSelectedModelIndex(prefs)
        val model = prov.models.getOrElse(modIdx) { "" }

        if (prov.apiKey.isBlank()) {
            Toast.makeText(context, "请先在设置中配置 API Key", Toast.LENGTH_SHORT).show()
            return
        }
        if (model.isBlank()) {
            Toast.makeText(context, "请先在设置中配置模型", Toast.LENGTH_SHORT).show()
            return
        }

        val sessionId = activeSessionId
        val session = sessions.find { it.id == sessionId } ?: return

        followupQuestionsMap = emptyMap()

        session.messages.add(ChatMessage(role = "user", content = textInput, attachments = msgAttachments))
        session.messages.add(ChatMessage(role = "assistant", content = ""))
        session.updatedAt = System.currentTimeMillis()
        if (session.messages.size <= 2 && session.title == "新对话") {
            session.title = textInput.take(20).ifEmpty { "📎 附件" }
        }
        input = ""
        attachedFiles = emptyList()
        isStreaming = true
        saveAll()

        // 记忆系统：关键词触发，写入结构化记忆库（去重）
        if (appConfig.memoryEnabled) {
            val memoryTriggers = listOf("帮我记住", "记住这个", "记住", "记忆", "remember")
            if (memoryTriggers.any { textInput.contains(it, ignoreCase = true) }) {
                val memoryContent = textInput.replace(Regex("(帮我记住|记住这个|记住|记忆|remember)[:：\\s]*", RegexOption.IGNORE_CASE), "").trim()
                if (memoryContent.isNotEmpty()) addMemory(prefs, memoryContent)
            }
        }

        val chatMessages = session.messages.dropLast(1)
        var systemPrompt = ""
        val currentPreset = findRolePresetById(prefs, session.presetId)
        if (currentPreset != null) {
            systemPrompt = currentPreset.buildSystemPrompt()
        }
        if (session.includeSystemTime) {
            val now = java.text.SimpleDateFormat("yyyy年MM月dd日 HH:mm:ss", java.util.Locale.getDefault())
                .format(java.util.Date())
            val dayOfWeek = java.text.SimpleDateFormat("EEEE", java.util.Locale.CHINESE).format(java.util.Date())
            val timeStr = "当前时间：$now ($dayOfWeek)"
            systemPrompt = if (systemPrompt.isNotEmpty()) "$systemPrompt\n\n$timeStr" else timeStr
        }
        // 注入长期记忆（结构化记忆库，渐进披露）
        if (appConfig.memoryEnabled) {
            val memBlock = buildMemoryPrompt(prefs)
            if (memBlock.isNotEmpty()) {
                systemPrompt = if (systemPrompt.isNotEmpty()) "$memBlock\n\n$systemPrompt" else memBlock
            }
        }
        val ss = session.sessionSettings
        val temperature = ss.temperature
        val thinkingMode = session.thinkingMode
        val maxTokens = ss.maxTokens
        val topP = ss.topP
        val contextLimit = ss.contextMessageLimit
        val currentSearchConfig = searchConfig
        val currentWebFetchConfig = webFetchConfig

        var chunkCount = 0

        streamingJob = scope.launch {
            var wasCancelled = false
            try {
                var userMessageContent = textForApi

                if (currentSearchConfig.enabled) {
                    val results = searchWeb(textInput, currentSearchConfig)
                    if (results.isNotEmpty()) {
                        val searchContext = "以下是搜索到的相关资料，请参考后回答用户问题：\n\n" +
                            results.mapIndexed { i, r ->
                                "[${i + 1}] ${r.title}\n${r.url}\n${r.content}"
                            }.joinToString("\n\n")
                        userMessageContent = "$textForApi\n\n$searchContext"
                        val resultMsg = "🔍 搜索结果：\n\n" +
                            results.mapIndexed { i, r ->
                                "**[${i + 1}] [${r.title}](${r.url})**\n${r.content}"
                            }.joinToString("\n\n")
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            session.messages.add(
                                session.messages.lastIndex,
                                ChatMessage(role = "search", content = resultMsg)
                            )
                        }
                    }
                }

                val urlRegex = Regex("https?://[\\w./?=&%-]+")
                val urls = urlRegex.findAll(textInput).map { it.value }.distinct().toList()
                val fetchedLinks = mutableListOf<Pair<String, String>>()
                val fetchErrors = mutableListOf<String>()
                if (urls.isNotEmpty()) {
                    for (url in urls) {
                        val result = fetchWebPage(url)
                        if (result.success) {
                            fetchedLinks.add(url to result.content)
                        } else {
                            fetchErrors.add("$url: ${result.error}")
                        }
                    }
                    if (fetchedLinks.isNotEmpty()) {
                        val linkContent = fetchedLinks.joinToString("\n\n---\n\n") { (u, md) ->
                            "## 网页: $u\n\n$md"
                        }
                        userMessageContent = "以下是从网页中提取的内容，请参考后回答用户问题：\n\n$linkContent\n\n---\n\n${userMessageContent}"
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            session.messages.add(
                                session.messages.lastIndex,
                                ChatMessage(role = "link", content = linkContent)
                            )
                        }
                    }
                }

                if (currentWebFetchConfig.enabled && currentWebFetchConfig.rules.isNotEmpty()) {
                    val matchedRules = currentWebFetchConfig.rules.filter { rule ->
                        rule.trigger.isNotBlank() && textInput.contains(rule.trigger, ignoreCase = true)
                    }
                    if (matchedRules.isNotEmpty()) {
                        val allUrls = matchedRules.flatMap { it.urls }.filter { it.isNotBlank() }.distinct().toList()
                        if (allUrls.isNotEmpty()) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                session.messages.add(
                                    session.messages.lastIndex,
                                    ChatMessage(role = "status", content = "🌐 检测到触发词「${matchedRules.first().trigger}」，正在抓取 ${allUrls.size} 个网页...")
                                )
                            }
                            val fetchedContent = mutableListOf<Pair<String, String>>()
                            val ruleErrors = mutableListOf<String>()
                            for (url in allUrls) {
                                val result = fetchWebPage(url)
                                if (result.success) {
                                    fetchedContent.add(url to result.content)
                                } else {
                                    ruleErrors.add("$url: ${result.error}")
                                }
                            }
                            if (fetchedContent.isNotEmpty()) {
                                val webfetchContent = fetchedContent.joinToString("\n\n---\n\n") { (u, md) ->
                                    "## 网页: $u\n\n$md"
                                }
                                userMessageContent = "以下是从网页中提取的内容，请参考后回答用户问题：\n\n$webfetchContent\n\n---\n\n${userMessageContent}"
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    session.messages.add(
                                        session.messages.lastIndex,
                                        ChatMessage(role = "link", content = webfetchContent)
                                    )
                                }
                            }
                            if (ruleErrors.isNotEmpty()) {
                                val errorMsg = "⚠️ 以下网页抓取失败：\n" + ruleErrors.joinToString("\n") { "- $it" }
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    session.messages.add(
                                        session.messages.lastIndex,
                                        ChatMessage(role = "status", content = errorMsg)
                                    )
                                }
                            }
                        }
                    }
                }

                val filteredMessages = chatMessages.filter { it.role != "status" && it.role != "agent_step" }.dropLast(1)
                val limitedMessages = if (contextLimit > 0) filteredMessages.takeLast(contextLimit) else filteredMessages
                val messagesToSend = limitedMessages +
                    chatMessages.last().copy(content = userMessageContent)

                // Agent 引擎：手动联网搜索关闭且会话启用 Agent 模式时，走原生 function-calling 多轮循环
                val useAgent = ss.agentModeEnabled && !currentSearchConfig.enabled

                if (useAgent) {
                    LogStore.add(LogEntry(level = "INFO", tag = "sendMessage", request = "使用 Agent 引擎 (appControl=${ss.agentAppControlEnabled}, policy=${ss.agentApprovalPolicy})"), prefs)
                    val stepMsgIds = HashMap<String, String>()
                    val onEvent: suspend (AgentEvent) -> Unit = { ev ->
                        when (ev) {
                            is AgentEvent.Delta -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                val s = sessions.find { it.id == sessionId }
                                val last = s?.messages?.lastOrNull()
                                if (s != null && last != null && last.role == "assistant") {
                                    s.messages[s.messages.lastIndex] = last.copy(
                                        content = last.content + ev.content,
                                        reasoningContent = last.reasoningContent + ev.reasoning
                                    )
                                    if (ev.reasoning.isNotEmpty() && thinkingStartTime == 0L) thinkingStartTime = System.currentTimeMillis()
                                    vm.saveAllDebounced()
                                }
                            }
                            is AgentEvent.ToolStarted -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                val s = sessions.find { it.id == sessionId } ?: return@withContext
                                val step = AgentStepData(tool = ev.tool, args = ev.argsPretty, status = "running", risk = ev.risk.name)
                                val stepMsg = ChatMessage(role = "agent_step", content = gson.toJson(step))
                                stepMsgIds[ev.callId] = stepMsg.id
                                s.messages.add(s.messages.lastIndex.coerceAtLeast(0), stepMsg)
                            }
                            is AgentEvent.ToolFinished -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                val s = sessions.find { it.id == sessionId } ?: return@withContext
                                val mid = stepMsgIds[ev.callId] ?: return@withContext
                                val idx = s.messages.indexOfFirst { it.id == mid }
                                if (idx >= 0) {
                                    val old = try { gson.fromJson(s.messages[idx].content, AgentStepData::class.java) } catch (_: Exception) { null }
                                    val merged = (old ?: AgentStepData(ev.tool, "", "done")).copy(
                                        status = if (ev.success) "done" else "error",
                                        summary = ev.summary
                                    )
                                    s.messages[idx] = s.messages[idx].copy(content = gson.toJson(merged))
                                }
                            }
                            is AgentEvent.Failed -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                val s = sessions.find { it.id == sessionId }
                                val last = s?.messages?.lastOrNull()
                                if (s != null && last != null && last.role == "assistant" && last.content.isEmpty()) {
                                    s.messages[s.messages.lastIndex] = last.copy(content = "⚠️ ${ev.message}")
                                }
                            }
                            is AgentEvent.RoundStarted -> if (ev.round > 1) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                // 新一轮开始意味着上一轮以工具调用结束，其正文只是「前言」。
                                // 清空已累积正文，保证最终气泡只保留最后一轮（无工具调用）的干净 Markdown 回答。
                                val s = sessions.find { it.id == sessionId }
                                val last = s?.messages?.lastOrNull()
                                if (s != null && last != null && last.role == "assistant" && last.content.isNotEmpty()) {
                                    s.messages[s.messages.lastIndex] = last.copy(content = "")
                                }
                            }
                        }
                    }
                    val confirm: suspend (Tool, String) -> Boolean = { tool, argsPretty ->
                        val deferred = kotlinx.coroutines.CompletableDeferred<Boolean>()
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            pendingConfirmation = PendingConfirmation(tool.name, tool.description, argsPretty, tool.risk, deferred)
                        }
                        try { deferred.await() } finally {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { pendingConfirmation = null }
                        }
                    }
                    try {
                        val toolCtx = ToolContext(
                            prefs = prefs, vm = vm, sessionId = sessionId,
                            searchConfig = currentSearchConfig,
                            getAppConfig = { appConfig },
                            applyAppConfig = { newCfg -> onAppConfigChange(newCfg); saveAppConfig(prefs, newCfg) }
                        )
                        val engine = AgentEngine(
                            baseUrl = prov.baseUrl, apiKey = prov.apiKey, model = model,
                            tools = ToolRegistry.buildTools(ss.agentAppControlEnabled, appConfig.memoryEnabled),
                            ctx = toolCtx,
                            approvalPolicy = ApprovalPolicy.fromKey(ss.agentApprovalPolicy),
                            maxRounds = ss.agentSearchMaxRounds,
                            prefs = prefs
                        )
                        val engineResult = engine.run(
                            systemPrompt = systemPrompt, history = messagesToSend,
                            temperature = temperature, topP = topP, maxTokens = maxTokens,
                            thinkingMode = thinkingMode,
                            onEvent = onEvent, confirm = confirm
                        )
                        if (engineResult.error.isEmpty()) {
                            val s = sessions.find { it.id == sessionId }
                            val last = s?.messages?.lastOrNull()
                            if (s != null && last != null && last.role == "assistant") {
                                val hasReal = engineResult.totalTokens > 0 || engineResult.promptTokens > 0 || engineResult.completionTokens > 0
                                val t = if (engineResult.totalTokens > 0) engineResult.totalTokens else engineResult.promptTokens + engineResult.completionTokens
                                s.messages[s.messages.lastIndex] = last.copy(
                                    promptTokens = engineResult.promptTokens,
                                    completionTokens = engineResult.completionTokens,
                                    totalTokens = t,
                                    tokensEstimated = !hasReal,
                                    finishReason = engineResult.finishReason
                                )
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        LogStore.add(LogEntry(level = "ERROR", tag = "sendMessage", error = "Agent 崩溃: ${e.message}\n${e.stackTraceToString().take(500)}"), prefs)
                        val s = sessions.find { it.id == sessionId }
                        val last = s?.messages?.lastOrNull()
                        if (s != null && last != null && last.role == "assistant" && last.content.isEmpty()) {
                            s.messages[s.messages.lastIndex] = last.copy(content = "⚠️ Agent 错误: ${e.message}")
                        }
                    }
                } else {
                val streamResult = streamChat(
                    baseUrl = prov.baseUrl,
                    apiKey = prov.apiKey,
                    model = model,
                    messages = messagesToSend,
                    systemPrompt = systemPrompt,
                    temperature = temperature,
                    topP = topP,
                    thinkingMode = thinkingMode,
                    maxTokens = maxTokens,
                    onChunk = { content, reasoning ->
                        val s = sessions.find { it.id == sessionId } ?: return@streamChat
                        val last = s.messages.lastOrNull()
                        if (last != null && last.role == "assistant") {
                            val idx = s.messages.lastIndex
                            s.messages[idx] = last.copy(
                                content = last.content + content,
                                reasoningContent = last.reasoningContent + reasoning
                            )
                        }
                        if (reasoning.isNotEmpty() && thinkingStartTime == 0L) {
                            thinkingStartTime = System.currentTimeMillis()
                        }
                        chunkCount++
                        vm.saveAllDebounced()
                    },
                    onError = { error ->
                        val s = sessions.find { it.id == sessionId }
                        if (s != null) {
                            val last = s.messages.lastOrNull()
                            if (last != null && last.role == "assistant" && last.content.isEmpty()) {
                                s.messages[s.messages.lastIndex] = last.copy(content = "⚠️ $error")
                            }
                        }
                        isStreaming = false
                        streamingJob = null
                        saveAll()
                    },
                    prefs = prefs
                )
                // 写入 token 用量与停止原因到最终 AI 消息（服务端无 usage 时估算兜底）
                if (streamResult.error.isEmpty()) {
                    val s = sessions.find { it.id == sessionId }
                    val last = s?.messages?.lastOrNull()
                    if (s != null && last != null && last.role == "assistant") {
                        val hasReal = streamResult.totalTokens > 0 ||
                            streamResult.promptTokens > 0 || streamResult.completionTokens > 0
                        val promptEst = estimateTokens(systemPrompt) +
                            messagesToSend.sumOf { estimateTokens(it.content) }
                        val completionEst = estimateTokens(last.content) + estimateTokens(last.reasoningContent)
                        val p = if (hasReal) streamResult.promptTokens else promptEst
                        val c = if (hasReal) streamResult.completionTokens else completionEst
                        val t = if (hasReal && streamResult.totalTokens > 0) streamResult.totalTokens else p + c
                        s.messages[s.messages.lastIndex] = last.copy(
                            promptTokens = p,
                            completionTokens = c,
                            totalTokens = t,
                            tokensEstimated = !hasReal,
                            finishReason = streamResult.finishReason
                        )
                    }
                }
                } // end else (non-agent)
            } catch (_: kotlinx.coroutines.CancellationException) {
                wasCancelled = true
            }
            isStreaming = false
            streamingJob = null
            thinkingStartTime = 0L

            if (wasCancelled) {
                val currentS = sessions.find { it.id == sessionId }
                if (currentS != null) {
                    val last = currentS.messages.lastOrNull()
                    if (last != null && last.role == "assistant" && last.content.isEmpty() && last.reasoningContent.isEmpty()) {
                        currentS.messages.removeAt(currentS.messages.lastIndex)
                    }
                }
            }

            saveAll()

            val currentS = sessions.find { it.id == sessionId }
            val shouldGenerateFollowup = currentS?.followupQuestions == true ||
                currentS?.sessionSettings?.autoGenerateReplies == true
            if (!wasCancelled && currentS != null && shouldGenerateFollowup) {
                val lastAi = currentS.messages.lastOrNull { it.role == "assistant" }
                if (lastAi != null && lastAi.content.isNotBlank()) {
                    val questions = generateQuestions(
                        baseUrl = prov.baseUrl,
                        apiKey = prov.apiKey,
                        model = model,
                        aiResponse = lastAi.content,
                        previousUserMessage = textInput,
                        conversationMessages = currentS.messages.toList(),
                        conversationSystemPrompt = systemPrompt
                    )
                    if (questions.isNotEmpty()) {
                        followupQuestionsMap = followupQuestionsMap + (lastAi.id to questions)
                    }
                }
            }

            if (!wasCancelled && currentS != null && appConfig.autoTitle) {
                val userMsgs = currentS.messages.filter { it.role == "user" && it.content.isNotBlank() }
                val aiMsgs = currentS.messages.filter { it.role == "assistant" && it.content.isNotBlank() }
                if (userMsgs.size == 1 && aiMsgs.size == 1) {
                    val generated = generateTitle(
                        baseUrl = prov.baseUrl,
                        apiKey = prov.apiKey,
                        model = model,
                        userMessage = userMsgs.first().content,
                        aiResponse = aiMsgs.first().content
                    )
                    if (generated.isNotEmpty()) {
                        currentS.title = generated
                        saveAll()
                    }
                }
            }

            // 记忆自动提炼（主动记忆）：后台抽取值得长期记住的用户事实入库，非阻塞、失败静默
            if (!wasCancelled && currentS != null && appConfig.memoryEnabled && appConfig.memoryAutoCapture) {
                val lastUser = currentS.messages.lastOrNull { it.role == "user" }?.content ?: ""
                val lastAi = currentS.messages.lastOrNull { it.role == "assistant" }?.content ?: ""
                if (lastUser.isNotBlank() && lastAi.isNotBlank()) {
                    scope.launch {
                        try {
                            val existing = loadMemory(prefs).joinToString("；") { it.content }
                            val sys = "你是记忆提炼器。从对话中找出【值得长期记住的用户事实】（偏好、身份、目标、长期项目、稳定习惯等），忽略一次性/临时信息。" +
                                "只输出 JSON 字符串数组，如 [\"喜欢简洁回答\"]；没有则输出 []。每条不超过 40 字，不要与已知记忆重复。"
                            val usr = "已知记忆：${existing.ifBlank { "（无）" }}\n\n【用户】$lastUser\n【AI】${lastAi.take(1500)}\n\n提炼："
                            val raw = chatOnce(prov.baseUrl, prov.apiKey, model, sys, usr, 0.2f, 300)
                            var added = 0
                            for (fact in parseMemoryArray(raw)) { if (addMemory(prefs, fact) != null) added++ }
                            if (added > 0) LogStore.add(LogEntry(level = "INFO", tag = "memoryCapture", response = "自动新增 $added 条记忆"), prefs)
                        } catch (_: Exception) {}
                    }
                }
            }

        }
    }

    fun sendFollowupQuestion(question: String, aiMessageId: String) {
        followupQuestionsMap = followupQuestionsMap - aiMessageId
        input = question
        sendMessage()
    }

    fun regenerateLastResponse() {
        if (isStreaming) return
        val session = activeSession ?: return
        val lastAi = session.messages.lastOrNull { it.role == "assistant" } ?: return
        val lastAiIndex = session.messages.indexOf(lastAi)
        if (lastAiIndex < 0) return
        // 找到该 AI 消息之前的用户消息
        val userMsg = session.messages.getOrNull(lastAiIndex - 1)
        if (userMsg == null || userMsg.role != "user") return

        isStreaming = true
        val sessionId = session.id

        streamingJob = scope.launch {
            try {
                val prov = providers.getOrElse(providerIndex) { providers.firstOrNull() ?: return@launch }
                val model = prov.models.getOrElse(modelIndex) { "" }
                if (model.isEmpty() || prov.apiKey.isBlank()) return@launch

                val chatMessages = session.messages.take(lastAiIndex - 1)
                var systemPrompt = ""
                val currentPreset = findRolePresetById(prefs, session.presetId)
                if (currentPreset != null) systemPrompt = currentPreset.buildSystemPrompt()
                if (session.includeSystemTime) {
                    val now = java.text.SimpleDateFormat("yyyy年MM月dd日 HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
                    val dayOfWeek = java.text.SimpleDateFormat("EEEE", java.util.Locale.CHINESE).format(java.util.Date())
                    val timeStr = "当前时间：$now ($dayOfWeek)"
                    systemPrompt = if (systemPrompt.isNotEmpty()) "$systemPrompt\n\n$timeStr" else timeStr
                }
                if (appConfig.memoryEnabled) {
                    val memBlock = buildMemoryPrompt(prefs)
                    if (memBlock.isNotEmpty()) {
                        systemPrompt = if (systemPrompt.isNotEmpty()) "$memBlock\n\n$systemPrompt" else memBlock
                    }
                }

                val messagesToSend = chatMessages.filter { it.role != "status" } + userMsg

                val ss = session.sessionSettings
                streamChat(
                    baseUrl = prov.baseUrl, apiKey = prov.apiKey, model = model,
                    messages = messagesToSend, systemPrompt = systemPrompt,
                    temperature = ss.temperature, topP = ss.topP,
                    thinkingMode = session.thinkingMode,
                    maxTokens = ss.maxTokens,
                    onChunk = { content, reasoning ->
                        val s = sessions.find { it.id == sessionId } ?: return@streamChat
                        val last = s.messages.lastOrNull()
                        if (last != null && last.role == "assistant") {
                            val idx = s.messages.lastIndex
                            s.messages[idx] = last.copy(
                                content = last.content + content,
                                reasoningContent = last.reasoningContent + reasoning
                            )
                        }
                    },
                    onError = { error ->
                        val s = sessions.find { it.id == sessionId }
                        if (s != null) {
                            val last = s.messages.lastOrNull()
                            if (last != null && last.role == "assistant" && last.content.isEmpty()) {
                                s.messages[s.messages.lastIndex] = last.copy(content = "⚠️ $error")
                            }
                        }
                        isStreaming = false
                        streamingJob = null
                        saveAll()
                    },
                    prefs = prefs
                )
            } catch (_: kotlinx.coroutines.CancellationException) {}
            // 流式完成后，将新回复加入备选数组
            val s = sessions.find { it.id == sessionId }
            if (s != null) {
                val last = s.messages.lastOrNull()
                if (last != null && last.role == "assistant" && last.content.isNotEmpty()) {
                    val lastIdx = s.messages.lastIndex
                    val alts = last.alternativeContents.toMutableList()
                    val reas = last.alternativeReasonings.toMutableList()
                    alts.add(last.content)
                    reas.add(last.reasoningContent)
                    s.messages[lastIdx] = last.copy(
                        alternativeContents = alts,
                        alternativeReasonings = reas,
                        currentAltIndex = alts.size - 1
                    )
                }
            }
            isStreaming = false
            streamingJob = null
            saveAll()
        }
    }

    // ── 思考耗时计时器 ──
    LaunchedEffect(isStreaming, thinkingStartTime) {
        if (isStreaming && thinkingStartTime > 0) {
            while (true) {
                thinkingElapsedMs = System.currentTimeMillis() - thinkingStartTime
                kotlinx.coroutines.delay(1000)
            }
        } else {
            thinkingElapsedMs = 0
        }
    }

    // ── 自动滚动 ──
    val listState = rememberLazyListState()
    var scrollDirection by remember { mutableStateOf(0) }
    var lastScrollOffset by remember { mutableStateOf(0) }
    var hideArrowsJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to listState.firstVisibleItemScrollOffset }
            .collect { (scrolling, offset) ->
                if (scrolling) {
                    hideArrowsJob?.cancel()
                    hideArrowsJob = null
                    scrollDirection = when {
                        offset > lastScrollOffset -> 1
                        offset < lastScrollOffset -> -1
                        else -> scrollDirection
                    }
                    lastScrollOffset = offset
                } else if (scrollDirection != 0 && hideArrowsJob == null) {
                    hideArrowsJob = scope.launch {
                        kotlinx.coroutines.delay(1000)
                        scrollDirection = 0
                        hideArrowsJob = null
                    }
                }
            }
    }

    LaunchedEffect(Unit) {
        snapshotFlow {
            val msgs = activeSession.messages
            if (msgs.isNotEmpty()) msgs.last().content.length else 0
        }.collect {
            if (autoScroll && activeSession.messages.isNotEmpty()) {
                // 仅当用户已接近底部时才自动跟随，避免打断向上翻阅
                val layoutInfo = listState.layoutInfo
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                val totalItems = layoutInfo.totalItemsCount
                if (totalItems == 0 || lastVisible >= totalItems - 3) {
                    listState.animateScrollToItem(activeSession.messages.lastIndex)
                }
            }
        }
    }

    // ── 清空所有对话确认弹窗 ──

    if (showProviderTemplatePicker) {
        AlertDialog(
            onDismissRequest = { showProviderTemplatePicker = false },
            title = { Text("选择提供商模板") },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    items(providerTemplates) { tpl ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    providers.add(
                                        ApiProvider(
                                            name = tpl.name,
                                            baseUrl = tpl.baseUrl,
                                            apiKey = "",
                                            models = tpl.models
                                        )
                                    )
                                    providerIndex = providers.lastIndex
                                    modelIndex = 0
                                    saveAll()
                                    showProviderTemplatePicker = false
                                },
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(tpl.name, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                if (tpl.baseUrl.isNotEmpty()) {
                                    Text(
                                        tpl.baseUrl,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                    )
                                }
                                if (tpl.models.isNotEmpty()) {
                                    Text(
                                        tpl.models.joinToString(" · "),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                    )
                                }
                                if (tpl.note.isNotEmpty()) {
                                    Text(
                                        "⚠ ${tpl.note}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showProviderTemplatePicker = false }) { Text("取消") }
            }
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("清空所有对话") },
            text = { Text("确定要清空所有对话吗？此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    val activeS = sessions.find { it.id == activeSessionId }
                    val defPid = loadDefaultPresetId(prefs)
                    val pid = if (defPid.isNotEmpty()) defPid else (activeS?.presetId ?: "")
                    sessions.clear()
                    val defaultSettings = loadDefaultSessionSettings(prefs)
                    val newSession = ChatSession(id = generateId(), title = "新对话",
                        temperature = activeS?.temperature ?: defaultSettings.temperature,
                        thinkingMode = activeS?.thinkingMode ?: ThinkingMode.OFF,
                        maxTokens = activeS?.maxTokens ?: defaultSettings.maxTokens,
                        followupQuestions = activeS?.followupQuestions ?: false,
                        includeSystemTime = activeS?.includeSystemTime ?: defaultSettings.includeSystemTime,
                        presetId = pid,
                        sessionSettings = defaultSettings)
                    val opening = findRolePresetById(prefs, pid)?.effectiveOpeningLines()?.randomOrNull()
                    if (!opening.isNullOrEmpty()) {
                        newSession.messages.add(ChatMessage(role = "assistant", content = opening))
                    }
                    sessions.add(newSession)
                    activeSessionId = newSession.id
                    saveAll()
                    showClearAllDialog = false
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) { Text("取消") }
            }
        )
    }

    // ── 删除确认弹窗 ──

    pendingDeleteSessionId?.let { delId ->
        val delSession = sessions.find { it.id == delId }
        if (delSession != null) {
            AlertDialog(
                onDismissRequest = { pendingDeleteSessionId = null },
                title = { Text("删除对话") },
                text = { Text("确定要删除「${delSession.title}」吗？") },
                confirmButton = {
                    TextButton(onClick = {
                        sessions.removeAll { it.id == delId }
                        if (activeSessionId == delId) {
                            activeSessionId = sessions.firstOrNull()?.id ?: ""
                        }
                        saveAll()
                        pendingDeleteSessionId = null
                    }) { Text("删除", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteSessionId = null }) { Text("取消") }
                }
            )
        }
    }

    // ── 重命名对话弹窗 ──
    pendingRenameSessionId?.let { renameId ->
        val renameSession = sessions.find { it.id == renameId }
        if (renameSession != null) {
            LaunchedEffect(renameId) { renameText = renameSession.title }
            AlertDialog(
                onDismissRequest = { pendingRenameSessionId = null },
                title = { Text("重命名对话") },
                text = {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        label = { Text("标题") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (renameText.isNotBlank()) {
                            renameSession.title = renameText
                            saveAll()
                            pendingRenameSessionId = null
                        }
                    }) { Text("确定") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingRenameSessionId = null }) { Text("取消") }
                }
            )
        }
    }

    // ── 布局 ──

    // 弹窗层（覆盖在最上面）
    if (showSearchSettings) {
        SearchSettingsDialog(
            config = searchConfig,
            onConfigChange = { newConfig ->
                searchConfig = newConfig
                saveSearchConfig(prefs, newConfig)
            },
            onDismiss = { showSearchSettings = false }
        )
    }

    if (showDefaultSessionSettings) {
        SessionSettingsDialog(
            settings = loadDefaultSessionSettings(prefs),
            onSettingsChange = { newSettings ->
                saveDefaultSessionSettings(prefs, newSettings)
            },
            onDismiss = { showDefaultSessionSettings = false }
        )
    }

    // 全屏编辑 - 消息输入
    if (showFullscreenInput) {
        FullScreenEditDialog(
            title = "编辑消息",
            initialText = input,
            maxLength = 20000,
            placeholder = "输入消息...",
            onSave = { input = it; showFullscreenInput = false },
            onDismiss = { showFullscreenInput = false }
        )
    }

    if (showWebFetchSettings) {
        WebFetchSettingsDialog(
            config = webFetchConfig,
            onConfigChange = { newConfig ->
                webFetchConfig = newConfig
                saveWebFetchConfig(prefs, newConfig)
            },
            onDismiss = { showWebFetchSettings = false }
        )
    }

    UrlViewerDialog(
        url = viewingUrl,
        onDismiss = { viewingUrl = null }
    )

    FilePreviewDialog(
        file = showFilePreview,
        onDismiss = { showFilePreview = null }
    )

    // 消息中图片全屏预览
    if (previewImageBase64 != null) {
        Dialog(
            onDismissRequest = { previewImageBase64 = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Black.copy(alpha = 0.95f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val bmp = remember(previewImageBase64) {
                        try {
                            val bytes = android.util.Base64.decode(previewImageBase64, android.util.Base64.NO_WRAP)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        } catch (_: Exception) { null }
                    }
                    if (bmp != null) {
                        androidx.compose.runtime.DisposableEffect(bmp) {
                            onDispose { bmp.recycle() }
                        }
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = previewImageName,
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                    IconButton(
                        onClick = { previewImageBase64 = null },
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                    ) {
                        Icon(Icons.Default.Close, "关闭", tint = Color.White)
                    }
                }
            }
        }
    }

    // 设置中心
    if (showSettingsHub) {
        SettingsHubDialog(
            onDismiss = { showSettingsHub = false },
            onOpenApi = { showSettingsHub = false; showSettings = true },
            onOpenPrefs = { showSettingsHub = false; showAppearanceSettings = true },
            onOpenGlobalSessionSettings = { showSettingsHub = false; showDefaultSessionSettings = true },
            onOpenMemory = { showSettingsHub = false; showMemorySettings = true },
            onOpenHelp = { showSettingsHub = false; showHelp = true },
            onOpenPresetManager = { showSettingsHub = false; pendingEditPresetId = null; showPresetManager = true },
            onOpenWebFetch = { showSettingsHub = false; showWebFetchSettings = true },
            onOpenSearchConfig = { showSettingsHub = false; showSearchSettings = true },
            onExport = {
                showSettingsHub = false
                val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.getDefault())
                    .format(java.util.Date())
                exportLauncher.launch("ai_chat_backup_$timestamp.json")
            },
            onImport = {
                showSettingsHub = false
                showImportConfirm = true
            },
            onOpenLogs = {
                showSettingsHub = false
                showLogs = true
            }
        )
    }

    if (showLogs) {
        LogViewerDialog(prefs = prefs, onDismiss = { showLogs = false })
    }

    if (showSessionSettings) {
        SessionSettingsDialog(
            settings = activeSession.sessionSettings,
            onSettingsChange = { newSettings ->
                activeSession.sessionSettings = newSettings
                activeSession.includeSystemTime = newSettings.includeSystemTime
                saveAll()
            },
            onDismiss = { showSessionSettings = false }
        )
    }

    // Agent 危险操作确认门
    pendingConfirmation?.let { pc ->
        val riskLabel = when (pc.risk) {
            RiskLevel.DESTRUCTIVE -> "高危操作"
            RiskLevel.WRITE -> "写入操作"
            else -> "操作确认"
        }
        AlertDialog(
            onDismissRequest = { pc.deferred.complete(false) },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, null,
                        tint = if (pc.risk == RiskLevel.DESTRUCTIVE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Agent 请求：$riskLabel", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            },
            text = {
                Column {
                    Text("工具：${pc.toolName}", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    if (pc.toolDesc.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(pc.toolDesc, fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                    if (pc.argsPretty.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()) {
                            Text(pc.argsPretty, fontSize = 12.sp,
                                modifier = Modifier.padding(10.dp),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("是否允许 AI 执行此操作？", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                }
            },
            confirmButton = {
                FilledTonalButton(onClick = { pc.deferred.complete(true) }) { Text("允许") }
            },
            dismissButton = {
                OutlinedButton(onClick = { pc.deferred.complete(false) }) { Text("拒绝") }
            }
        )
    }

    // 记忆系统
    if (showMemorySettings) {
        MemorySettingsDialog(
            prefs = prefs,
            appConfig = appConfig,
            onConfigChange = { newConfig ->
                onAppConfigChange(newConfig)
                saveAppConfig(prefs, newConfig)
            },
            onDismiss = { showMemorySettings = false }
        )
    }

    // 使用教程
    if (showHelp) {
        HelpDialog(onDismiss = { showHelp = false })
    }

    if (showPresetSelector) {
        RolePresetSelectorDialog(
            prefs = prefs,
            currentPresetId = activeSession.presetId,
            onSelect = { presetId ->
                activeSession.presetId = presetId
                // 管理开场白：移除旧开场白，添加新开场白
                val opening = findRolePresetById(prefs, presetId)?.effectiveOpeningLines()?.randomOrNull()
                // 移除已有的开场白消息（role == "assistant" 且是第一条且标记为开场白）
                val firstMsg = activeSession.messages.firstOrNull()
                if (firstMsg != null && firstMsg.role == "assistant" && activeSession.messages.size <= 2) {
                    // 如果只有开场白（可能还有用户消息），保留用户消息
                }
                // 如果会话为空或只有开场白，管理开场白
                if (activeSession.messages.isEmpty()) {
                    if (!opening.isNullOrEmpty()) {
                        activeSession.messages.add(ChatMessage(role = "assistant", content = opening))
                    }
                } else if (activeSession.messages.size == 1) {
                    val only = activeSession.messages[0]
                    if (only.role == "assistant") {
                        // 替换开场白
                        activeSession.messages.clear()
                        if (!opening.isNullOrEmpty()) {
                            activeSession.messages.add(ChatMessage(role = "assistant", content = opening))
                        }
                    }
                }
                saveAll()
                showPresetSelector = false
            },
            onManage = {
                showPresetSelector = false
                showPresetManager = true
            },
            onEditPreset = { presetId ->
                showPresetSelector = false
                pendingEditPresetId = presetId
                showPresetManager = true
            },
            onDismiss = { showPresetSelector = false }
        )
    }

    if (showPresetManager) {
        RolePresetManagerDialog(
            prefs = prefs,
            initialEditPresetId = pendingEditPresetId,
            onDismiss = { showPresetManager = false; pendingEditPresetId = null },
            onBackToSelector = {
                showPresetManager = false
                pendingEditPresetId = null
                showPresetSelector = true
            }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.width(280.dp)) {
                SessionSidebar(
                    prefs = prefs,
                    sessions = sessions,
                    activeSessionId = activeSessionId,
                    temperature = activeSession.temperature,
                    thinkingMode = activeSession.thinkingMode,
                    onSessionClick = { id ->
                        if (isBatchMode) {
                            batchDeleteIds = if (batchDeleteIds.contains(id))
                                batchDeleteIds - id
                            else
                                batchDeleteIds + id
                        } else {
                            activeSessionId = id
                            saveActiveSessionId(prefs, id)
                            scope.launch { drawerState.close() }
                        }
                    },
                    onSessionLongClick = { id ->
                        isBatchMode = true
                        batchDeleteIds = setOf(id)
                    },
                    onNewSession = {
                        val activeS = sessions.find { it.id == activeSessionId }
                        val defPid = loadDefaultPresetId(prefs)
                        val pid = if (defPid.isNotEmpty()) defPid else (activeS?.presetId ?: "")
                        val defaultSettings = loadDefaultSessionSettings(prefs)
                        val new = ChatSession(id = generateId(), title = "新对话",
                            temperature = activeS?.temperature ?: defaultSettings.temperature,
                            thinkingMode = activeS?.thinkingMode ?: ThinkingMode.OFF,
                            maxTokens = activeS?.maxTokens ?: defaultSettings.maxTokens,
                            followupQuestions = activeS?.followupQuestions ?: false,
                            includeSystemTime = activeS?.includeSystemTime ?: defaultSettings.includeSystemTime,
                            presetId = pid,
                            sessionSettings = defaultSettings)
                        // 添加开场白
                        val opening = findRolePresetById(prefs, pid)?.effectiveOpeningLines()?.randomOrNull()
                        if (!opening.isNullOrEmpty()) {
                            new.messages.add(ChatMessage(role = "assistant", content = opening))
                        }
                        sessions.add(0, new)
                        activeSessionId = new.id
                        saveAll()
                    },
                    onDeleteSession = { id -> pendingDeleteSessionId = id },
                    onRenameSession = { id -> pendingRenameSessionId = id },
                    onTogglePin = { id ->
                        val s = sessions.find { it.id == id }
                        if (s != null) {
                            s.pinned = !s.pinned
                            saveAll()
                        }
                    },
                    onBatchDelete = { ids ->
                        sessions.removeAll { it.id in ids }
                        if (activeSessionId in ids) {
                            activeSessionId = sessions.firstOrNull()?.id ?: ""
                        }
                        isBatchMode = false
                        batchDeleteIds = emptySet()
                        saveAll()
                    },
                    isBatchMode = isBatchMode,
                    batchDeleteIds = batchDeleteIds,
                    onExitBatchMode = {
                        isBatchMode = false
                        batchDeleteIds = emptySet()
                    },
                    onTemperatureChange = { temp ->
                        activeSession.temperature = temp
                        saveAll()
                    },
                    onThinkingModeChange = { mode ->
                        activeSession.thinkingMode = mode
                        saveAll()
                    },
                    onMaxTokensChange = { tokens ->
                        activeSession.maxTokens = tokens
                        saveAll()
                    },
                    maxTokens = activeSession.maxTokens,
                    followupQuestions = activeSession.followupQuestions,
                    onFollowupQuestionsChange = { enabled ->
                        activeSession.followupQuestions = enabled
                        saveAll()
                    },
                    onOpenSettings = { showSettingsHub = true },
                    onClearAll = { showClearAllDialog = true },
                    autoScroll = autoScroll,
                    onAutoScrollChange = {
                        autoScroll = it
                        prefs.edit().putBoolean("auto_scroll", it).apply()
                    },
                    includeSystemTime = activeSession.includeSystemTime,
                    onIncludeSystemTimeChange = {
                        activeSession.includeSystemTime = it
                        saveAll()
                    },
                    appConfig = appConfig,
                    onThemeChange = { themeId ->
                        onAppConfigChange(appConfig.copy(themeId = themeId))
                        saveAppConfig(prefs, appConfig.copy(themeId = themeId))
                    },
                    onDarkModeChange = { dark ->
                        onAppConfigChange(appConfig.copy(isDarkMode = dark))
                        saveAppConfig(prefs, appConfig.copy(isDarkMode = dark))
                    },
                    onDynamicColorChange = { dyn ->
                        onAppConfigChange(appConfig.copy(useDynamicColor = dyn))
                        saveAppConfig(prefs, appConfig.copy(useDynamicColor = dyn))
                    },
                    onUserAvatarChange = { userAvatarLauncher.launch("image/*") },
                    onAiAvatarChange = { aiAvatarLauncher.launch("image/*") },
                    onPickBackground = { backgroundLauncher.launch("image/*") },
                    onClearBackground = {
                        onAppConfigChange(appConfig.copy(chatBackgroundPath = ""))
                        saveAppConfig(prefs, appConfig.copy(chatBackgroundPath = ""))
                    },
                    onShowAppearanceSettings = { showAppearanceSettings = true },
                )
            }
        }
    ) {
        // 设置抽屉（二级）
        // 设置弹窗（覆盖在侧边栏上）
        if (showSettings) {
            Dialog(
                onDismissRequest = { showSettings = false },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    SettingsDrawer(
                        providers = providers,
                        providerIndex = providerIndex,
                        modelIndex = modelIndex,
                        onProviderIndexChange = {
                            providerIndex = it
                            modelIndex = 0
                            saveAll()
                        },
                        onModelIndexChange = {
                            modelIndex = it
                            saveAll()
                        },
                        onUpdateProvider = { index, provider ->
                            providers[index] = provider
                            saveAll()
                        },
                        onAddProvider = {
                            showProviderTemplatePicker = true
                        },
                        onDeleteProvider = { index ->
                            if (providers.size > 1) {
                                providers.removeAt(index)
                                providerIndex = when {
                                    index < providerIndex -> providerIndex - 1
                                    index == providerIndex -> if (providerIndex >= providers.size) providers.lastIndex else providerIndex
                                    else -> providerIndex
                                }
                                modelIndex = 0
                                saveAll()
                            }
                        },
                        onClose = { showSettings = false }
                    )
                }
            }
        }

        // 外观设置弹窗
        if (showAppearanceSettings) {
            AppearanceSettingsDialog(
                appConfig = appConfig,
                onConfigChange = { newConfig ->
                    onAppConfigChange(newConfig)
                    saveAppConfig(prefs, newConfig)
                },
                onDismiss = { showAppearanceSettings = false },
                onPickUserAvatar = { userAvatarLauncher.launch("image/*") },
                onPickAiAvatar = { aiAvatarLauncher.launch("image/*") },
                onPickBackground = { backgroundLauncher.launch("image/*") },
                onClearBackground = {
                    onAppConfigChange(appConfig.copy(chatBackgroundPath = ""))
                    saveAppConfig(prefs, appConfig.copy(chatBackgroundPath = ""))
                }
            )
        }

        Box(modifier = Modifier.fillMaxSize()) {
            val sessionBg = activeSession.sessionSettings.chatBackgroundPath
            if (sessionBg.isNotEmpty()) {
                val bgBmp = remember(sessionBg) {
                    try { BitmapFactory.decodeFile(sessionBg) } catch (_: Exception) { null }
                }
                if (bgBmp != null) {
                    Image(
                        bitmap = bgBmp.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                        Column {
                            Text(
                                text = activeSession.title,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            FlowRow(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val modes = ThinkingMode.values()
                                val nextMode = modes[(modes.indexOf(activeSession.thinkingMode) + 1) % modes.size]
                                Text(
                                    text = "思考${activeSession.thinkingMode.label}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF8B5CF6),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable {
                                            activeSession.thinkingMode = nextMode
                                            saveAll()
                                        }
                                        .background(Color(0xFF8B5CF6).copy(alpha = 0.08f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                val presetName = findRolePresetById(prefs, activeSession.presetId)?.name ?: "角色"
                                Text(
                                    text = presetName,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { showPresetSelector = true }
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "菜单")
                        }
                    },
                    actions = {
                        // 会话设置按钮
                        IconButton(onClick = { showSessionSettings = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "会话设置")
                        }
                        // 主题切换按钮
                        Box {
                            var showThemeMenu by remember { mutableStateOf(false) }
                            val quickThemes = listOf(
                                "purple" to "经典紫",
                                "ocean" to "深海蓝",
                                "emerald" to "翡翠绿",
                                "amber" to "琥珀橙",
                                "twilight" to "暮光紫黑",
                                "charcoal" to "炭黑金"
                            )
                            IconButton(onClick = { showThemeMenu = true }) {
                                Icon(Icons.Default.Palette, contentDescription = "切换主题")
                            }
                            DropdownMenu(
                                expanded = showThemeMenu,
                                onDismissRequest = { showThemeMenu = false }
                            ) {
                                quickThemes.forEach { (id, name) ->
                                    val preset = themePresets.find { it.id == id }
                                    val isSelected = appConfig.themeId == id
                                    DropdownMenuItem(
                                        text = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .background(
                                                            color = try {
                                                                Color(android.graphics.Color.parseColor(preset?.lightPrimary ?: "#6650A4"))
                                                            } catch (_: Exception) { Color(0xFF6650A4) },
                                                            shape = CircleShape
                                                        )
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Text(name)
                                                if (isSelected) {
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            val newDark = preset?.isDark ?: false
                                            val newConfig = appConfig.copy(
                                                themeId = id,
                                                isDarkMode = newDark,
                                                useDynamicColor = false
                                            )
                                            onAppConfigChange(newConfig)
                                            saveAppConfig(prefs, newConfig)
                                            showThemeMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        // 新对话按钮
                        IconButton(onClick = {
                            val activeS = sessions.find { it.id == activeSessionId }
                            val defPid = loadDefaultPresetId(prefs)
                            val pid = if (defPid.isNotEmpty()) defPid else (activeS?.presetId ?: "")
                            val defaultSettings = loadDefaultSessionSettings(prefs)
                            val new = ChatSession(id = generateId(), title = "新对话",
                                temperature = activeS?.temperature ?: defaultSettings.temperature,
                                thinkingMode = activeS?.thinkingMode ?: ThinkingMode.OFF,
                                maxTokens = activeS?.maxTokens ?: defaultSettings.maxTokens,
                                followupQuestions = activeS?.followupQuestions ?: false,
                                includeSystemTime = activeS?.includeSystemTime ?: defaultSettings.includeSystemTime,
                                presetId = pid,
                                sessionSettings = defaultSettings)
                            val opening = findRolePresetById(prefs, pid)?.effectiveOpeningLines()?.randomOrNull()
                            if (!opening.isNullOrEmpty()) {
                                new.messages.add(ChatMessage(role = "assistant", content = opening))
                            }
                            sessions.add(0, new)
                            activeSessionId = new.id
                            saveAll()
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "新对话")
                        }
                    },
                    colors = TopAppBarDefaults.smallTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            containerColor = if (activeSession.sessionSettings.chatBackgroundPath.isNotEmpty()) Color.Transparent
            else MaterialTheme.colorScheme.background
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // 模型切换（点击弹出搜索）
                if (displayProvider.models.isNotEmpty()) {
                    Surface(
                        tonalElevation = 1.dp,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showModelSearch = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = displayModel.ifEmpty { "选择模型" },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.Search, null, modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        }
                    }
                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                    // 模型搜索弹窗
                    if (showModelSearch) {
                        ModelSearchDialog(
                            providers = providers,
                            currentProviderIndex = providerIndex,
                            currentModelIndex = modelIndex,
                            onSelect = { pIdx, mIdx ->
                                providerIndex = pIdx
                                modelIndex = mIdx
                                saveSelectedProviderIndex(prefs, pIdx)
                                saveSelectedModelIndex(prefs, mIdx)
                                showModelSearch = false
                            },
                            onDismiss = { showModelSearch = false }
                        )
                    }
                }

                // API Key 警告
                if (displayProvider.apiKey.isBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "⚠️ API Key 未配置，点击菜单 → 设置图标",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                // 消息列表
                if (activeSession.messages.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Chat, null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                            Spacer(Modifier.height(16.dp))
                            Text("有什么可以帮你的？", fontSize = 20.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        }
                    }
                } else {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item { Spacer(Modifier.height(4.dp)) }
                            itemsIndexed(
                                activeSession.messages,
                                key = { _, m -> m.id },
                                contentType = { _, m -> m.role }
                            ) { msgIdx, msg ->
                                // 检测是否为开场白（第一条 assistant 消息，且预设有多条开场白）
                                val isOpeningLine = msgIdx == 0 && msg.role == "assistant" &&
                                    activeSession.messages.getOrNull(1)?.role != "assistant"
                                val presetOpenings = if (isOpeningLine) {
                                    findRolePresetById(prefs, activeSession.presetId)?.effectiveOpeningLines() ?: emptyList()
                                } else emptyList()
                                val showOpeningNav = isOpeningLine && presetOpenings.size > 1
                                val openingCurrentIdx = if (showOpeningNav) {
                                    presetOpenings.indexOfFirst { it == msg.content }.coerceAtLeast(0)
                                } else 0

                                Column(modifier = Modifier.animateItemPlacement()) {
                                when (msg.role) {
                                    "search" -> SearchResultsCard(
                                        content = msg.content,
                                        onViewUrl = { url -> viewingUrl = url }
                                    )
                                    "link" -> LinkContentCard(
                                        content = msg.content,
                                        onViewUrl = { url -> viewingUrl = url }
                                    )
                                    "status" -> AgentSearchResultCard(msg.content)
                                    "agent_step" -> AgentStepCard(msg.content)
                                    else -> MessageBubble(
                                        message = msg,
                                        thinkingMode = activeSession.thinkingMode,
                                        showAvatars = appConfig.showAvatars,
                                        userAvatarPath = activeSession.sessionSettings.userAvatarPath.ifEmpty { appConfig.userAvatarPath },
                                        aiAvatarPath = activeSession.sessionSettings.aiAvatarPath.ifEmpty { appConfig.aiAvatarPath },
                                        followupQuestions = followupQuestionsMap[msg.id],
                                        onFollowupClick = { q -> sendFollowupQuestion(q, msg.id) },
                                        onRefreshFollowup = if (msg.role == "assistant" && msg == activeSession.messages.lastOrNull()) {
                                            {
                                                // 找到该 AI 消息之前的用户消息
                                                val aiIdx = activeSession.messages.indexOf(msg)
                                                val prevUser = activeSession.messages.take(aiIdx).lastOrNull { it.role == "user" }
                                                if (prevUser != null) {
                                                    scope.launch {
                                                        val prov = providers.getOrElse(providerIndex) { providers.firstOrNull() }
                                                        val model = prov?.models?.getOrElse(modelIndex) { "" } ?: ""
                                                        if (prov != null && model.isNotEmpty() && prov.apiKey.isNotBlank()) {
                                                            val questions = generateQuestions(
                                                                baseUrl = prov.baseUrl, apiKey = prov.apiKey,
                                                                model = model, aiResponse = msg.content,
                                                                previousUserMessage = prevUser.content,
                                                                conversationMessages = activeSession.messages.toList(),
                                                                conversationSystemPrompt = ""
                                                            )
                                                            if (questions.isNotEmpty()) {
                                                                followupQuestionsMap = followupQuestionsMap + (msg.id to questions)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        } else null,
                                        onEdit = if (msg.role == "user") { newContent, attachments ->
                                            val msgIndex = activeSession.messages.indexOf(msg)
                                            if (msgIndex >= 0) {
                                                while (activeSession.messages.size > msgIndex) {
                                                    activeSession.messages.removeAt(activeSession.messages.lastIndex)
                                                }
                                                input = newContent
                                                attachedFiles = attachments.map { att ->
                                                    AttachedFile(
                                                        name = att.name, content = att.contentForApi,
                                                        uri = "", type = att.type,
                                                        isImage = att.isImage, base64Data = att.base64Data
                                                    )
                                                }
                                                saveAll()
                                            }
                                        } else null,
                                        appConfig = appConfig,
                                        onImagePreview = { base64, name ->
                                            previewImageBase64 = base64
                                            previewImageName = name
                                        },
                                        isReasoningActive = isStreaming && msg.role == "assistant" && msg == activeSession.messages.lastOrNull(),
                                        thinkingElapsedMs = thinkingElapsedMs,
                                        onAiEdit = if (msg.role == "assistant" && !isStreaming) { newContent ->
                                            val idx = activeSession.messages.indexOf(msg)
                                            if (idx >= 0) {
                                                activeSession.messages[idx] = msg.copy(content = newContent)
                                                saveAll()
                                            }
                                        } else null,
                                        onRegenerate = if (msg.role == "assistant" && !isStreaming && msg == activeSession.messages.lastOrNull()) {
                                            {
                                                val idx = activeSession.messages.indexOf(msg)
                                                if (idx >= 0) {
                                                    // 把当前回复存入备选数组
                                                    val alts = msg.alternativeContents.toMutableList()
                                                    val reas = msg.alternativeReasonings.toMutableList()
                                                    alts.add(msg.content)
                                                    reas.add(msg.reasoningContent)
                                                    activeSession.messages[idx] = msg.copy(
                                                        alternativeContents = alts,
                                                        alternativeReasonings = reas,
                                                        content = "",
                                                        reasoningContent = "",
                                                        currentAltIndex = alts.size - 1
                                                    )
                                                    saveAll()
                                                    regenerateLastResponse()
                                                }
                                            }
                                        } else null,
                                        onSwitchAlt = if (msg.role == "assistant" && msg.alternativeContents.size > 1) { targetIdx ->
                                            val safeIdx = targetIdx.coerceIn(0, msg.alternativeContents.size - 1)
                                            val idx = activeSession.messages.indexOf(msg)
                                            if (idx >= 0 && safeIdx != msg.currentAltIndex) {
                                                activeSession.messages[idx] = msg.copy(
                                                    content = msg.alternativeContents[safeIdx],
                                                    reasoningContent = msg.alternativeReasonings.getOrElse(safeIdx) { "" },
                                                    currentAltIndex = safeIdx
                                                )
                                                saveAll()
                                            }
                                        } else null,
                                        alternativeCount = msg.alternativeContents.size,
                                        currentAltIndex = msg.currentAltIndex,
                                        onQuote = if (!isStreaming) { text ->
                                            val quoted = text.lineSequence().joinToString("\n") { "> $it" }
                                            input = if (input.isBlank()) "$quoted\n\n" else "$input\n$quoted\n\n"
                                        } else null,
                                        onDelete = if (!isStreaming) {
                                            {
                                                val idx = activeSession.messages.indexOf(msg)
                                                if (idx >= 0) {
                                                    activeSession.messages.removeAt(idx)
                                                    saveAll()
                                                }
                                            }
                                        } else null
                                    )
                                }
                                // 开场白导航：多条开场白时显示 < N/M >
                                if (showOpeningNav) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = {
                                            val prevIdx = if (openingCurrentIdx > 0) openingCurrentIdx - 1 else presetOpenings.size - 1
                                            activeSession.messages[0] = msg.copy(content = presetOpenings[prevIdx])
                                            saveAll()
                                        }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.KeyboardArrowLeft, "上一条", modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                                        }
                                        Text("${openingCurrentIdx + 1}/${presetOpenings.size}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                            modifier = Modifier.padding(horizontal = 4.dp))
                                        IconButton(onClick = {
                                            val nextIdx = if (openingCurrentIdx < presetOpenings.size - 1) openingCurrentIdx + 1 else 0
                                            activeSession.messages[0] = msg.copy(content = presetOpenings[nextIdx])
                                            saveAll()
                                        }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.KeyboardArrowRight, "下一条", modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                                        }
                                    }
                                }
                                } // Column
                            }
                            if (isStreaming) {
                                item {
                                    Row(
                                        modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp), strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("正在思考...", fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(8.dp)) }
                        }
                        // 滚动悬浮按钮（根据滚动方向显示）
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 8.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AnimatedVisibility(
                                visible = scrollDirection == 1,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    shadowElevation = 4.dp,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clickable {
                                            scope.launch { listState.animateScrollToItem(0) }
                                        }
                                ) {
                                    Icon(
                                        Icons.Default.KeyboardArrowUp, "滚到顶部",
                                        modifier = Modifier.padding(6.dp),
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                            AnimatedVisibility(
                                visible = scrollDirection == -1,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    shadowElevation = 4.dp,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clickable {
                                            scope.launch {
                                                listState.animateScrollToItem(Int.MAX_VALUE)
                                            }
                                        }
                                ) {
                                    Icon(
                                        Icons.Default.KeyboardArrowDown, "最新消息",
                                        modifier = Modifier.padding(6.dp),
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // 已附加文件
                if (attachedFiles.isNotEmpty() || parsingCount > 0) {
                    Surface(
                        tonalElevation = 2.dp,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (parsingCount > 0) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                            Spacer(Modifier.width(6.dp))
                                            Text("解析中 $parsingCount…", fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer)
                                        }
                                    }
                                }
                            }
                            items(attachedFiles, key = { it.uri.ifEmpty { it.name } }) { file ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .animateItemPlacement()
                                        .pointerInput(Unit) {
                                            var dragAccum = 0f
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { dragAccum = 0f },
                                                onDrag = { change, drag ->
                                                    change.consume()
                                                    dragAccum += drag.x
                                                    val threshold = 64.dp.toPx()
                                                    val cur = attachedFiles.indexOf(file)
                                                    if (cur >= 0) {
                                                        if (dragAccum > threshold && cur < attachedFiles.lastIndex) {
                                                            attachedFiles = attachedFiles.toMutableList().also { it.add(cur + 1, it.removeAt(cur)) }
                                                            dragAccum = 0f
                                                        } else if (dragAccum < -threshold && cur > 0) {
                                                            attachedFiles = attachedFiles.toMutableList().also { it.add(cur - 1, it.removeAt(cur)) }
                                                            dragAccum = 0f
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                        .clickable { showFilePreview = file }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // 图片缩略图或文件类型图标
                                        if (file.isImage && file.base64Data.isNotEmpty()) {
                                            val thumb = remember(file.base64Data) {
                                                try {
                                                    val bytes = android.util.Base64.decode(file.base64Data, android.util.Base64.NO_WRAP)
                                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                                } catch (_: Exception) { null }
                                            }
                                            if (thumb != null) {
                                                Image(
                                                    bitmap = thumb.asImageBitmap(),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(24.dp).clip(RoundedCornerShape(4.dp)),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                Text("🖼️", fontSize = 14.sp)
                                            }
                                        } else {
                                            Text(fileTypeEmoji(file.type), fontSize = 14.sp)
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Column {
                                            Text(
                                                text = file.name,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.widthIn(max = 120.dp)
                                            )
                                            if (file.fileSize > 0) {
                                                Text(
                                                    text = formatFileSize(file.fileSize),
                                                    fontSize = 9.sp,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.5f)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(2.dp))
                                        IconButton(
                                            onClick = { attachedFiles = attachedFiles - file },
                                            modifier = Modifier.size(20.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Close, "移除",
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Token 统计（优先最近一轮的服务端真实用量，否则估算当前上下文）
                val msgCount = activeSession.messages.size
                val lastRealTotal = activeSession.messages.lastOrNull { it.totalTokens > 0 && !it.tokensEstimated }
                val tokenIsEstimated = lastRealTotal == null
                val approxTokens = remember(msgCount, lastRealTotal?.id) {
                    if (lastRealTotal != null) lastRealTotal.promptTokens + lastRealTotal.completionTokens
                    else activeSession.messages.sumOf {
                        estimateTokens(it.content) + it.attachments.sumOf { a -> estimateTokens(a.contentForApi) }
                    }
                }
                if (approxTokens > 0) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${if (tokenIsEstimated) "约 " else ""}${String.format("%,d", approxTokens)} tokens · $msgCount 条消息",
                            fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                    }
                }

                // 输入栏
                InputBar(
                    value = input,
                    onValueChange = { input = it },
                    onSend = ::sendMessage,
                    isStreaming = isStreaming,
                    searchEnabled = searchConfig.enabled,
                    onToggleSearch = {
                        val new = searchConfig.copy(enabled = !searchConfig.enabled)
                        searchConfig = new
                        saveSearchConfig(prefs, new)
                    },
                    onAttachFile = { filePickerLauncher.launch(arrayOf("*/*")) },
                    onAttachImage = { filePickerLauncher.launch(arrayOf("image/*")) },
                    onFullscreen = { showFullscreenInput = true }
                )
            }
        }
        }
    }
}

// ═══════════════════════════════════════════════════
//  Markdown 渲染（Markwon + AndroidView）
// ═══════════════════════════════════════════════════

private var _markwon: Markwon? = null

private fun getMarkwon(context: android.content.Context): Markwon {
    if (_markwon == null) {
        _markwon = Markwon.builder(context)
            .usePlugin(StrikethroughPlugin.create())
            .usePlugin(LinkifyPlugin.create())
            .usePlugin(JLatexMathPlugin.create(18f) { builder ->
                builder.inlinesEnabled(true)
                builder.blocksEnabled(true)
            })
            .build()
    }
    return _markwon!!
}

data class CodeBlock(val language: String, val content: String)

/** 判断内容是否包含代码块 */
private fun hasCodeBlock(content: String): Boolean = content.contains("```")

// ── Markdown 表格/公式解析 ──
sealed class MarkdownBlock {
    data class Text(val content: String) : MarkdownBlock()
    data class Table(
        val headers: List<String>,
        val alignments: List<TextAlign>,
        val rows: List<List<String>>
    ) : MarkdownBlock()
    data class Latex(val content: String) : MarkdownBlock()
}

private fun isTableSeparator(line: String): Boolean {
    return line.all { it == '|' || it == '-' || it == ':' || it == ' ' }
}

private fun parseTableRow(line: String): List<String> =
    line.removeSurrounding("|").split("|").map { it.trim() }

private fun parseAlignments(separator: String): List<TextAlign> =
    separator.removeSurrounding("|").split("|").map { cell ->
        val t = cell.trim()
        when {
            t.startsWith(":") && t.endsWith(":") -> TextAlign.Center
            t.endsWith(":") -> TextAlign.End
            else -> TextAlign.Start
        }
    }

fun parseMarkdownBlocks(markdown: String): List<MarkdownBlock> {
    val lines = markdown.lines()
    val blocks = mutableListOf<MarkdownBlock>()
    val textBuf = StringBuilder()
    var i = 0

    while (i < lines.size) {
        val line = lines[i].trim()

        // 检测 $$...$$ 块级公式
        if (line == "$$") {
            // 查找结束 $$
            val formulaLines = mutableListOf<String>()
            i++
            var found = false
            while (i < lines.size) {
                val fLine = lines[i]
                if (fLine.trim() == "$$") {
                    found = true
                    i++
                    break
                }
                formulaLines.add(fLine)
                i++
            }
            if (formulaLines.isNotEmpty()) {
                if (textBuf.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                    textBuf.clear()
                }
                blocks.add(MarkdownBlock.Latex(formulaLines.joinToString("\n")))
            } else if (!found) {
                // 没有闭合的 $$，当普通文本处理
                if (textBuf.isNotEmpty()) textBuf.append('\n')
                textBuf.append("$$")
            }
            continue
        }

        // 单行 $$formula$$ 形式
        if (line.startsWith("$$") && line.endsWith("$$") && line.length >= 4) {
            if (textBuf.isNotEmpty()) {
                blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                textBuf.clear()
            }
            blocks.add(MarkdownBlock.Latex(line.removeSurrounding("$$")))
            i++
            continue
        }

        // \[...\] 块级公式（单行或多行）
        if (line.startsWith("\\[") && line.endsWith("\\]") && line.length >= 4) {
            // 单行 \[formula\]
            if (textBuf.isNotEmpty()) {
                blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                textBuf.clear()
            }
            blocks.add(MarkdownBlock.Latex(line.substring(2, line.length - 2).trim().removeSurrounding("$")))
            i++
            continue
        }
        if (line == "\\[" || (line.startsWith("\\[") && !line.endsWith("\\]"))) {
            // 多行 \[ ... \]
            val formulaLines = mutableListOf<String>()
            if (line.length > 2) formulaLines.add(line.substring(2))
            i++
            var found = false
            while (i < lines.size) {
                val fLine = lines[i]
                if (fLine.trim() == "\\]" || fLine.trim().endsWith("\\]")) {
                    val last = fLine.trim()
                    if (last == "\\]") {
                        // pure closing line
                    } else {
                        formulaLines.add(last.removeSuffix("\\]"))
                    }
                    found = true
                    i++
                    break
                }
                formulaLines.add(fLine)
                i++
            }
            if (formulaLines.isNotEmpty()) {
                if (textBuf.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                    textBuf.clear()
                }
                blocks.add(MarkdownBlock.Latex(formulaLines.joinToString("\n")))
            } else if (!found) {
                if (textBuf.isNotEmpty()) textBuf.append('\n')
                textBuf.append("\\[")
            }
            continue
        }

        // \begin{env}...\end{env} 块级公式
        if (line.trimStart().startsWith("\\begin{")) {
            val envName = line.trim().removePrefix("\\begin{").substringBefore("}")
            val endTag = "\\end{$envName}"
            val startI = i
            if (line.contains(endTag)) {
                // 单行: \begin{...} ... \end{...}
                val content = line.substringAfter("\\begin{").substringBefore(endTag).substringAfter("}")
                if (content.isNotBlank()) {
                    if (textBuf.isNotEmpty()) {
                        blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                        textBuf.clear()
                    }
                    blocks.add(MarkdownBlock.Latex(line.trim()))
                    i++
                    continue
                }
            } else {
                // 多行: 收集直到 \end{envName}
                val formulaLines = mutableListOf(line)
                i++
                var found = false
                while (i < lines.size) {
                    if (lines[i].trim().startsWith(endTag)) {
                        formulaLines.add(lines[i].trim())
                        found = true
                        i++
                        break
                    }
                    formulaLines.add(lines[i])
                    i++
                }
                if (found) {
                    if (textBuf.isNotEmpty()) {
                        blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                        textBuf.clear()
                    }
                    blocks.add(MarkdownBlock.Latex(formulaLines.joinToString("\n")))
                    continue
                } else {
                    // 未找到闭合标签，回退当普通文本
                    i = startI
                }
            }
        }

        // \(...\) 行内公式（单独一行时作为 Latex 块渲染）
        if (line.startsWith("\\(") && line.endsWith("\\)") && line.length >= 4) {
            // 检查是否只有一个 \(...\) 对（多个时交给 normalizeLatexDelimiters 处理）
            val openCount = line.windowed(2).count { it == "\\(" }
            val closeCount = line.windowed(2).count { it == "\\)" }
            if (openCount == 1 && closeCount == 1) {
                if (textBuf.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                    textBuf.clear()
                }
                blocks.add(MarkdownBlock.Latex(line.substring(2, line.length - 2)))
                i++
                continue
            }
            // 多个 \(...\) 对，回退到文本处理（由 normalizeLatexDelimiters 处理）
        }

        // [ ... ] 形式的公式（单行，内容含 LaTeX 特征字符，排除 markdown 链接 [...](...)
        if (line.startsWith("[") && line.endsWith("]") && !line.contains("](") && line.length > 2) {
            val inner = line.substring(1, line.length - 1)
            if (inner.contains("\\") || inner.contains("{") || inner.contains("^") || inner.contains("_")) {
                if (textBuf.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                    textBuf.clear()
                }
                blocks.add(MarkdownBlock.Latex(inner.trim()))
                i++
                continue
            }
        }
        // [ ... ] 多行公式（以 [ 开头含 LaTeX 特征，但不以 ] 结尾，排除 markdown 链接）
        if (line.startsWith("[") && !line.contains("](")) {
            val afterBracket = line.substring(1)
            if (afterBracket.contains("\\") || afterBracket.contains("{") || afterBracket.contains("^")) {
                val startI = i
                val formulaLines = mutableListOf(afterBracket)
                i++
                var found = false
                while (i < lines.size) {
                    val fLine = lines[i]
                    if (fLine.trim().endsWith("]")) {
                        val last = fLine.trim()
                        if (last != "]") {
                            formulaLines.add(last.removeSuffix("]"))
                        }
                        found = true
                        i++
                        break
                    }
                    formulaLines.add(fLine)
                    i++
                }
                if (found && formulaLines.isNotEmpty()) {
                    if (textBuf.isNotEmpty()) {
                        blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                        textBuf.clear()
                    }
                    blocks.add(MarkdownBlock.Latex(formulaLines.joinToString("\n").trim()))
                    continue
                } else {
                    // 没找到闭合 ]，回退当普通文本
                    i = startI
                }
            }
        }

        // 表格检测
        if (line.startsWith("|") && line.endsWith("|") && i + 1 < lines.size) {
            val nextLine = lines[i + 1].trim()
            if (isTableSeparator(nextLine)) {
                if (textBuf.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
                    textBuf.clear()
                }
                val headers = parseTableRow(line)
                val alignments = parseAlignments(nextLine)
                val rows = mutableListOf<List<String>>()
                i += 2
                while (i < lines.size) {
                    val rowLine = lines[i].trim()
                    if (rowLine.startsWith("|") && rowLine.endsWith("|")) {
                        rows.add(parseTableRow(rowLine))
                        i++
                    } else {
                        break
                    }
                }
                blocks.add(MarkdownBlock.Table(headers, alignments, rows))
                continue
            }
        }
        if (textBuf.isNotEmpty()) textBuf.append('\n')
        textBuf.append(lines[i])
        i++
    }

    if (textBuf.isNotEmpty()) {
        blocks.add(MarkdownBlock.Text(textBuf.toString().trimEnd()))
    }
    return blocks.ifEmpty { listOf(MarkdownBlock.Text(markdown)) }
}

internal val latexInlineRegex = Regex("""\$[^$]*?[\\^_{}][^$]*?\$""")
internal val latexBlockRegex = Regex("""\$\$[\s\S]+?\$\$""")
internal val latexParenRegex = Regex("""\\\([^)]*?[\\^_{}][^)]*?\\\)""")
internal val latexBracketRegex = Regex("""\\\[[\s\S]+?\\]""")
internal val latexSquareBracketRegex = Regex("""\[[^\]]*?[\\^_{}][^\]]*?]""")
// 简单数学表达式: $a+b$, $x=1$, $n*2$ 等（不含 \\^_{} 但含数学运算符）
internal val latexSimpleMathRegex = Regex("""\$[^$]*?[=+\-*/()<>|,;][^$]*?\$""")

internal fun looksLikeLatex(text: String): Boolean {
    return try {
        latexBlockRegex.containsMatchIn(text) || latexInlineRegex.containsMatchIn(text)
                || latexParenRegex.containsMatchIn(text) || latexBracketRegex.containsMatchIn(text)
                || latexSquareBracketRegex.containsMatchIn(text)
                || latexSimpleMathRegex.containsMatchIn(text)
    } catch (_: Exception) { false }
}

/** 将多种 LaTeX 分隔符统一转为 $$...$$，供 Markwon JLatexMath 或 KaTeX 使用 */
internal fun normalizeLatexDelimiters(text: String): String {
    return try {
        text
            .replace(Regex("""\\\[([\s\S]*?)\\]"""), "$$1$$")
            .replace(Regex("""\[(\s*[^\]]*?[\\^_{}][^\]]*?\s*)](?!\()"""), "$$1$$")
            .replace(Regex("""\\\(([\s\S]*?)\\\)"""), "$$1$$")
    } catch (_: Exception) { text }
}

@Composable
fun InlineMarkdownCell(
    markdown: String,
    color: Color,
    fontSize: Float,
    modifier: Modifier = Modifier,
    maxLines: Int = 5
) {
    // LaTeX 通过 Markwon JLatexMath 统一渲染（行内/块级）
    val context = LocalContext.current
    val normalizedMarkdown = remember(markdown) { normalizeLatexDelimiters(markdown) }
    val spanned = remember(normalizedMarkdown) {
        try { getMarkwon(context).toMarkdown(normalizedMarkdown) }
        catch (_: Exception) { android.text.SpannedString(normalizedMarkdown) }
    }
    AndroidView(
        factory = {
            android.widget.TextView(it).apply {
                setPadding(0, 0, 0, 0)
                setTextColor(color.toArgb())
                textSize = fontSize
                setLineSpacing(0f, 1.2f)
                setTextIsSelectable(true)
                this.maxLines = maxLines
                ellipsize = android.text.TextUtils.TruncateAt.END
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

@Composable
fun MarkdownTable(
    headers: List<String>,
    alignments: List<TextAlign>,
    rows: List<List<String>>,
    textColor: Color,
    modifier: Modifier = Modifier,
    appConfig: AppConfig = AppConfig()
) {
    var showFullscreen by remember { mutableStateOf(false) }
    val surfaceColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val rowEvenColor = Color.Transparent
    val rowOddColor = primaryColor.copy(alpha = 0.04f)

    val headerBgColor = if (appConfig.tableHeaderColor.isNotEmpty())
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

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = surfaceColor.copy(alpha = 0.4f),
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box {
            Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                    color = headerBgColor
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        headers.forEachIndexed { idx, header ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = when (alignments.getOrElse(idx) { TextAlign.Start }) {
                                    TextAlign.Center -> Alignment.Center
                                    TextAlign.End -> Alignment.CenterEnd
                                    else -> Alignment.CenterStart
                                }
                            ) {
                                InlineMarkdownCell(
                                    markdown = header,
                                    color = onHeaderColor,
                                    fontSize = appConfig.tableFontSize,
                                    maxLines = 3
                                )
                            }
                        }
                    }
                }
                rows.forEachIndexed { rowIdx, row ->
                    val padded = row + List(maxOf(0, headers.size - row.size)) { "" }
                    val bgColor = if (rowIdx % 2 == 0) rowEvenColor else rowOddColor
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bgColor)
                    ) {
                        padded.take(headers.size).forEachIndexed { colIdx, cell ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = when (alignments.getOrElse(colIdx) { TextAlign.Start }) {
                                    TextAlign.Center -> Alignment.Center
                                    TextAlign.End -> Alignment.CenterEnd
                                    else -> Alignment.CenterStart
                                }
                            ) {
                                InlineMarkdownCell(
                                    markdown = cell,
                                    color = textColor,
                                    fontSize = appConfig.tableFontSize,
                                    maxLines = 8
                                )
                            }
                        }
                    }
                    if (rowIdx < rows.size - 1) {
                        Divider(
                            color = borderColor,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { showFullscreen = true }
                    .background(onPrimaryColor.copy(alpha = 0.25f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "\u26F6",
                    color = onPrimaryColor,
                    fontSize = 12.sp
                )
            }
        }
    }

    if (showFullscreen) {
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            val intent = android.content.Intent(context, TableFullscreenActivity::class.java).apply {
                putExtra("headers", ArrayList(headers))
                putExtra("alignments", ArrayList(alignments.map { a ->
                    when (a) {
                        TextAlign.Center -> "Center"
                        TextAlign.End -> "End"
                        else -> "Start"
                    }
                }))
                putExtra("rows", Gson().toJson(rows))
            }
            context.startActivity(intent)
            showFullscreen = false
        }
    }
}

@Composable
fun MarkdownText(
    markdown: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
    appConfig: AppConfig = AppConfig()
) {
    val context = LocalContext.current
    val blocks = remember(markdown) {
        try { parseMarkdownBlocks(markdown) }
        catch (_: Exception) { listOf(MarkdownBlock.Text(markdown)) }
    }
    val linkColor = MaterialTheme.colorScheme.primary

    Column(modifier = modifier.fillMaxWidth()) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Text -> {
                    if (block.content.isNotBlank()) {
                        val normalizedContent = remember(block.content) { normalizeLatexDelimiters(block.content) }
                        val spanned = remember(normalizedContent) {
                            try { getMarkwon(context).toMarkdown(normalizedContent) }
                            catch (_: Exception) { android.text.SpannedString(normalizedContent) }
                        }
                        AndroidView(
                            factory = {
                                android.widget.TextView(it).apply {
                                    setPadding(0, 0, 0, 0)
                                    setTextColor(color.toArgb())
                                    setLinkTextColor(linkColor.toArgb())
                                    textSize = fontSize.value
                                    setLineSpacing(0f, 1.35f)
                                    setTextIsSelectable(true)
                                    setHighlightColor(Color.Transparent.toArgb())
                                    movementMethod =
                                        android.text.method.LinkMovementMethod.getInstance()
                                }
                            },
                            update = { tv ->
                                tv.setTextColor(color.toArgb())
                                tv.setLinkTextColor(linkColor.toArgb())
                                tv.text = spanned
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                is MarkdownBlock.Table -> {
                    MarkdownTable(
                        headers = block.headers,
                        alignments = block.alignments,
                        rows = block.rows,
                        textColor = color,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        appConfig = appConfig
                    )
                }
                is MarkdownBlock.Latex -> {
                    // 块级公式：Markwon JLatexMath 渲染（不再使用 KaTeX/WebView）
                    val latexSpanned = remember(block.content) {
                        try { getMarkwon(context).toMarkdown("$$\n${block.content}\n$$") }
                        catch (_: Exception) { android.text.SpannedString(block.content) }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                android.widget.TextView(ctx).apply {
                                    setPadding(24, 24, 24, 24)
                                    gravity = android.view.Gravity.CENTER_HORIZONTAL
                                    setTextColor(color.toArgb())
                                    setTextIsSelectable(true)
                                    highlightColor = android.graphics.Color.TRANSPARENT
                                }
                            },
                            update = { tv ->
                                tv.setTextColor(color.toArgb())
                                tv.text = latexSpanned
                            },
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CodeBlockView(
    code: String,
    language: String,
    modifier: Modifier = Modifier,
    appConfig: AppConfig = AppConfig()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    var showFullscreen by remember { mutableStateOf(false) }
    var showHtmlPreview by remember { mutableStateOf(false) }
    val isHtml = language.lowercase() in listOf("html", "htm", "xml")

    val themeColors = resolveCodeBlockColors(appConfig)
    val bgColor = try { Color(android.graphics.Color.parseColor(themeColors.bg)) } catch (_: Exception) { Color(0xFF1A1A2E) }
    val headerBg = try { Color(android.graphics.Color.parseColor(themeColors.header)) } catch (_: Exception) { Color(0xFF16213E) }
    val textColor = try { Color(android.graphics.Color.parseColor(themeColors.text)) } catch (_: Exception) { Color(0xFFE0E0E0) }
    val dividerColor = bgColor.copy(red = (bgColor.red + 0.1f).coerceAtMost(1f),
        green = (bgColor.green + 0.1f).coerceAtMost(1f),
        blue = (bgColor.blue + 0.1f).coerceAtMost(1f))

    val langLabel = language.ifEmpty { "code" }
    val langColor = remember(langLabel) {
        val hue = (langLabel.hashCode() and 0x7FFFFFFF) % 360
        Color.hsl(hue.toFloat(), 0.5f, 0.6f)
    }
    val copyColor = Color(0xFF888888)
    val copiedColor = Color(0xFF27C93F)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Color(0xFFFF5F56), CircleShape)
                    )
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Color(0xFFFFBD2E), CircleShape)
                    )
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Color(0xFF27C93F), CircleShape)
                    )
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = langColor.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = langLabel,
                            fontSize = 11.sp,
                            color = langColor,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isHtml) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showHtmlPreview = true }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("预览", fontSize = 11.sp, color = Color(0xFF4FC3F7))
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showFullscreen = true }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("全屏", fontSize = 11.sp, color = copyColor)
                    }
                    Spacer(Modifier.width(4.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("code", code))
                                copied = true
                                scope.launch {
                                    kotlinx.coroutines.delay(2000)
                                    copied = false
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (copied) "已复制" else "复制",
                            fontSize = 11.sp,
                            color = if (copied) copiedColor else copyColor,
                            fontWeight = if (copied) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
            Divider(color = dividerColor, thickness = 0.5.dp)
            val scrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .horizontalScroll(scrollState)
                    .padding(12.dp)
            ) {
                Text(
                    text = code,
                    color = textColor,
                    fontSize = appConfig.codeFontSize.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    lineHeight = (appConfig.codeFontSize + 7).sp,
                    softWrap = false,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }

    // 全屏代码查看
    if (showFullscreen) {
        Dialog(onDismissRequest = { showFullscreen = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = bgColor
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(headerBg)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = RoundedCornerShape(4.dp), color = langColor.copy(alpha = 0.2f)) {
                            Text(langLabel, fontSize = 11.sp, color = langColor, fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (copied) "已复制" else "复制",
                                fontSize = 11.sp,
                                color = if (copied) copiedColor else copyColor,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        cm.setPrimaryClip(android.content.ClipData.newPlainText("code", code))
                                        copied = true
                                        scope.launch { kotlinx.coroutines.delay(2000); copied = false }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                            IconButton(onClick = { showFullscreen = false }) {
                                Icon(Icons.Default.Close, "关闭", tint = copyColor)
                            }
                        }
                    }
                    Divider(color = dividerColor, thickness = 0.5.dp)
                    Row(
                        modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).padding(12.dp)
                    ) {
                        Text(code, color = textColor, fontSize = appConfig.codeFontSize.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            lineHeight = (appConfig.codeFontSize + 7).sp,
                            letterSpacing = 0.5.sp)
                    }
                }
            }
        }
    }

    // HTML 预览
    if (showHtmlPreview) {
        Dialog(onDismissRequest = { showHtmlPreview = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("HTML 预览", fontSize = 14.sp, fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f))
                        IconButton(onClick = { showHtmlPreview = false }) {
                            Icon(Icons.Default.Close, "关闭")
                        }
                    }
                    Divider()
                    android.webkit.WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        loadDataWithBaseURL(null, code, "text/html", "UTF-8", null)
                    }.let { webView ->
                        androidx.compose.ui.viewinterop.AndroidView(
                            factory = { webView },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════
//  搜索设置弹窗
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchSettingsDialog(
    config: SearchConfig,
    onConfigChange: (SearchConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var editEngine by remember { mutableStateOf(config.engine) }
    var editInstanceUrl by remember { mutableStateOf(config.instanceUrl) }
    var editApiKey by remember { mutableStateOf(config.apiKey) }
    var editResultCount by remember { mutableStateOf(config.resultCount.toString()) }
    var expanded by remember { mutableStateOf(false) }

    val currentEngine = try { SearchEngine.valueOf(editEngine.uppercase()) } catch (_: Exception) { SearchEngine.SEARXNG }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("搜索设置") },
        text = {
            Column {
                // 搜索引擎选择
                Text("搜索引擎", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Box {
                    OutlinedTextField(
                        value = currentEngine.label,
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = {
                            Icon(
                                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.clickable { expanded = !expanded }
                            )
                        },
                        modifier = Modifier.fillMaxWidth().clickable { expanded = true }
                    )
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        SearchEngine.values().forEach { engine ->
                            DropdownMenuItem(
                                text = { Text(engine.label) },
                                onClick = {
                                    editEngine = engine.name.lowercase()
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                // SearXNG 实例地址（仅 SearXNG 显示）
                if (currentEngine == SearchEngine.SEARXNG) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = editInstanceUrl,
                        onValueChange = { editInstanceUrl = it },
                        label = { Text("SearXNG 实例地址") },
                        placeholder = { Text("https://searx.be") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                // API Key（需要密钥的引擎显示）
                if (currentEngine.needsKey) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = editApiKey,
                        onValueChange = { editApiKey = it },
                        label = { Text("API Key") },
                        placeholder = { Text("输入 API Key") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = editResultCount,
                    onValueChange = { editResultCount = it },
                    label = { Text("返回结果数") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(Modifier.height(12.dp))
                val hint = when (currentEngine) {
                    SearchEngine.SEARXNG -> "需配置自建的 SearXNG 实例地址"
                    SearchEngine.BING -> "免费，无需 API Key"
                    SearchEngine.SOGOU -> "免费，无需 API Key"
                    SearchEngine.SO360 -> "免费，无需 API Key"
                    SearchEngine.TAVILY -> "需在 tavily.com 获取 API Key"
                    SearchEngine.DUCKDUCKGO -> "免费，但可能需要代理"
                }
                Text(hint, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val count = editResultCount.toIntOrNull() ?: 10
                onConfigChange(config.copy(
                    engine = editEngine,
                    instanceUrl = editInstanceUrl.trim(),
                    apiKey = editApiKey.trim(),
                    resultCount = count.coerceIn(1, 50)
                ))
                onDismiss()
            }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

// ═══════════════════════════════════════════════════
//  网页抓取设置弹窗
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebFetchSettingsDialog(
    config: WebFetchConfig,
    onConfigChange: (WebFetchConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var editRules by remember(config) { mutableStateOf(config.rules.toMutableList()) }
    var editEnabled by remember(config) { mutableStateOf(config.enabled) }
    val context = LocalContext.current

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Refresh, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("网页抓取设置", fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "关闭") }
                }
                Divider()

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PrefSwitchRow(
                        label = "启用网页抓取规则",
                        enabled = editEnabled,
                        onToggle = { editEnabled = !editEnabled }
                    )

                    if (!editEnabled) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                        ) {
                            Text(
                                "当前已关闭，发送消息时不会触发网页抓取",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (editRules.isEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text("暂无规则，点击下方按钮添加", fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        Spacer(Modifier.height(8.dp))
                    }

                    editRules.forEachIndexed { index, rule ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(
                                alpha = if (editEnabled) 0.4f else 0.2f
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("规则 ${index + 1}", fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (editEnabled) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                        modifier = Modifier.weight(1f))
                                    IconButton(
                                        onClick = {
                                            editRules = editRules.toMutableList().also { it.removeAt(index) }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Close, "删除", modifier = Modifier.size(16.dp),
                                            tint = if (editEnabled) MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = rule.trigger,
                                    onValueChange = { newTrigger ->
                                        editRules = editRules.toMutableList().also {
                                            it[index] = it[index].copy(trigger = newTrigger)
                                        }
                                    },
                                    label = { Text("触发词") },
                                    placeholder = { Text("例如：今日新闻") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    enabled = editEnabled
                                )
                                Spacer(Modifier.height(6.dp))
                                val urlsKey = rule.urls.hashCode()
                                OutlinedTextField(
                                    value = remember(urlsKey) { rule.urls.joinToString("\n") },
                                    onValueChange = { newUrls ->
                                        val urls = newUrls.split("\n")
                                            .map { it.trim() }
                                            .filter { it.isNotBlank() }
                                        editRules = editRules.toMutableList().also {
                                            it[index] = it[index].copy(urls = urls)
                                        }
                                    },
                                    label = { Text("网页地址（每行一个）") },
                                    placeholder = { Text("https://example.com") },
                                    modifier = Modifier.fillMaxWidth().height(100.dp),
                                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                                    enabled = editEnabled
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            editRules = (editRules + WebFetchRule()).toMutableList()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = editEnabled
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("添加规则")
                    }

                    Spacer(Modifier.height(8.dp))
                    Text("输入包含触发词时自动抓取网页内容，AI 将参考后回答。", fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                    Text("不同触发词可配置不同的网址（每行一个）。", fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                    Spacer(Modifier.height(4.dp))
                }

                Divider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("取消")
                    }
                    OutlinedButton(
                        onClick = {
                            val cleanRules = editRules
                                .filter { it.trigger.isNotBlank() }
                                .map { it.copy(urls = it.urls.filter { url -> url.isNotBlank() }) }
                            onConfigChange(WebFetchConfig(
                                enabled = editEnabled,
                                rules = cleanRules
                            ))
                            Toast.makeText(context, "网页抓取规则已保存", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("保存")
                    }
                }
            }
        }
    }
}
// ═══════════════════════════════════════════════════
//  搜索结果卡片
// ═══════════════════════════════════════════════════

@Composable
fun SearchResultsCard(
    content: String,
    onViewUrl: (String) -> Unit
) {
    val resultRegex = Regex("\\*\\*\\[(\\d+)] \\[(.+?)]\\((.+?)\\)\\*\\*\\n(.+?)(?=\\n\\n\\*\\*|$)", RegexOption.DOT_MATCHES_ALL)
    val results = resultRegex.findAll(content).map { match ->
        Triple(match.groupValues[2], match.groupValues[3], match.groupValues[4].trim())
    }.toList()

    if (results.isEmpty()) return

    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        // 可点击的标题栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "  搜索到 ${results.size} 条结果",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.weight(1f)
            )
            Icon(
                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
        }
        Spacer(Modifier.height(6.dp))
        if (expanded) {
        results.forEach { (title, url, snippet) ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clickable { onViewUrl(url) }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = url,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (snippet.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = snippet,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        } // if (expanded)
    }
}

// ═══════════════════════════════════════════════════
//  Agent 搜索结果卡片（可点击展开）
// ═══════════════════════════════════════════════════

@Composable
fun AgentSearchResultCard(content: String) {
    var expanded by remember { mutableStateOf(false) }
    val lines = content.lines()
    val summaryLine = lines.firstOrNull() ?: content
    val detailLines = lines.drop(1)
    val hasDetail = detailLines.any { it.isNotBlank() }
    // 去掉 summary 里的 emoji 前缀，改用图标表达
    val cleanSummary = summaryLine.removePrefix("🔍").removePrefix("🌐").trim()

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (hasDetail) Modifier.clickable { expanded = !expanded } else Modifier),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Search, null, modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(8.dp))
                Text(cleanSummary, fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = if (expanded) 3 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
                if (hasDetail) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        null, modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f))
                }
            }
            if (expanded && hasDetail) {
                Spacer(Modifier.height(6.dp))
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                Spacer(Modifier.height(6.dp))
                Text(detailLines.joinToString("\n").trim(), fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    lineHeight = 16.sp)
            }
        }
    }
}

// ═══════════════════════════════════════════════════
//  Agent 工具步骤卡片（折叠）
// ═══════════════════════════════════════════════════

@Composable
fun AgentStepCard(content: String) {
    val step = remember(content) {
        try { gson.fromJson(content, AgentStepData::class.java) } catch (_: Exception) { null }
    } ?: return
    var expanded by remember { mutableStateOf(false) }
    val hasDetail = step.args.isNotBlank() || step.summary.isNotBlank()
    val statusColor = when (step.status) {
        "error" -> MaterialTheme.colorScheme.error
        "done" -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (hasDetail) Modifier.clickable { expanded = !expanded } else Modifier),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (step.status == "running") {
                        CircularProgressIndicator(modifier = Modifier.size(12.dp),
                            strokeWidth = 1.5.dp, color = MaterialTheme.colorScheme.primary)
                    } else {
                        Icon(
                            when (step.status) {
                                "error" -> Icons.Default.Close
                                "done" -> Icons.Default.Check
                                else -> agentToolIcon(step.tool)
                            },
                            null, modifier = Modifier.size(13.dp), tint = statusColor
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(agentToolLabel(step.tool), fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (step.summary.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(step.summary, fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f))
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (hasDetail) {
                    Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        null, modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f))
                }
            }
            if (expanded && hasDetail) {
                Spacer(Modifier.height(6.dp))
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                Spacer(Modifier.height(6.dp))
                if (step.args.isNotBlank()) {
                    Text("参数：${step.args}", fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f), lineHeight = 16.sp)
                }
                if (step.summary.isNotBlank()) {
                    if (step.args.isNotBlank()) Spacer(Modifier.height(4.dp))
                    Text(step.summary, fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f), lineHeight = 16.sp)
                }
            }
        }
    }
}

private fun agentToolLabel(tool: String): String = when (tool) {
    "web_search" -> "🔍 联网搜索"
    "fetch_url" -> "🌐 读取网页"
    "calculator" -> "🧮 计算"
    "read_document" -> "📄 读取文档"
    "list_presets" -> "预设 · 列出"
    "create_preset" -> "预设 · 新建"
    "update_preset" -> "预设 · 修改"
    "delete_preset" -> "预设 · 删除"
    "apply_preset" -> "预设 · 应用"
    "list_themes" -> "主题 · 列出"
    "set_theme" -> "主题 · 切换"
    "set_dark_mode" -> "主题 · 深浅色"
    "set_accent_color" -> "主题 · 强调色"
    "list_providers_and_models" -> "模型 · 列出"
    "test_model" -> "模型 · 测试"
    "switch_model" -> "模型 · 切换"
    "add_provider" -> "模型 · 添加供应商"
    "set_session_params" -> "会话 · 参数"
    else -> tool
}

private fun agentToolIcon(tool: String) = when {
    tool.contains("search") -> Icons.Default.Search
    tool.contains("preset") -> Icons.Default.Bookmark
    tool.contains("theme") || tool.contains("color") || tool.contains("dark") -> Icons.Default.Palette
    tool.contains("model") || tool.contains("provider") || tool.contains("fetch") || tool.contains("url") -> Icons.Default.Cloud
    tool.contains("session") || tool.contains("param") -> Icons.Default.Tune
    else -> Icons.Default.Info
}

// ═══════════════════════════════════════════════════
//  网页链接内容展示（折叠卡片）
// ═══════════════════════════════════════════════════

@Composable
fun LinkContentCard(
    content: String,
    onViewUrl: (String) -> Unit
) {
    if (content.isBlank()) return
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "  📄 网页内容",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.weight(1f)
            )
            Icon(
                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
        }
        if (expanded) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = content,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════
//  文件预览弹窗
// ═══════════════════════════════════════════════════

@Composable
fun FilePreviewDialog(
    file: AttachedFile?,
    onDismiss: () -> Unit
) {
    if (file == null) return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (file.fileSize > 0) {
                            Text(
                                text = formatFileSize(file.fileSize),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, "关闭", modifier = Modifier.size(18.dp))
                    }
                }
                Divider()
                if (file.isImage) {
                    // 图片预览 — 从 URI 加载原始图片
                    val context = LocalContext.current
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = remember(file.uri) {
                            try {
                                val input = context.contentResolver.openInputStream(Uri.parse(file.uri))
                                input?.use { BitmapFactory.decodeStream(it) }
                            } catch (_: Exception) { null }
                        }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = file.name,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Text("图片加载失败", color = MaterialTheme.colorScheme.error)
                        }
                    }
                } else {
                    // 文本预览 — 只显示前 50KB，避免卡顿
                    val previewContent = remember(file.content) {
                        if (file.content.length > 50000)
                            file.content.take(50000) + "\n\n... (内容过长，已截断)"
                        else file.content
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            text = previewContent,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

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
        // 思考内容（仅思考模式开启时显示）
        if (thinkingMode != ThinkingMode.OFF && message.reasoningContent.isNotEmpty()) {
            var expanded by remember { mutableStateOf(false) }
            val wasReasoningActive = remember { mutableStateOf(isReasoningActive) }

            LaunchedEffect(isReasoningActive) {
                if (isReasoningActive) {
                    expanded = true
                } else if (wasReasoningActive.value) {
                    kotlinx.coroutines.delay(1000)
                    expanded = false
                }
                wasReasoningActive.value = isReasoningActive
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
                        Text("思考过程", fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                            fontWeight = FontWeight.Medium)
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
                    shape = RoundedCornerShape(18.dp),
                    color = if (isUser && appConfig.userBubbleColor.isNotEmpty())
                        try { Color(android.graphics.Color.parseColor(appConfig.userBubbleColor)) }
                        catch (_: Exception) { MaterialTheme.colorScheme.primary }
                    else if (isUser) MaterialTheme.colorScheme.primary
                    else if (appConfig.aiBubbleColor.isNotEmpty())
                        try { Color(android.graphics.Color.parseColor(appConfig.aiBubbleColor)) }
                        catch (_: Exception) { MaterialTheme.colorScheme.surfaceVariant }
                    else MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = if (isUser) 0.dp else 1.dp
                ) {
                    val bubbleColor = if (isUser && appConfig.userBubbleColor.isNotEmpty())
                        try {
                            val c = android.graphics.Color.parseColor(appConfig.userBubbleColor)
                            val lum = (0.299 * android.graphics.Color.red(c) +
                                0.587 * android.graphics.Color.green(c) +
                                0.114 * android.graphics.Color.blue(c)) / 255
                            if (lum > 0.5) Color(0xFF1A1A1A) else Color(0xFFF0F0F0)
                        } catch (_: Exception) { MaterialTheme.colorScheme.onPrimary }
                    else if (isUser) MaterialTheme.colorScheme.onPrimary
                    else if (appConfig.aiBubbleColor.isNotEmpty())
                        try {
                            val c = android.graphics.Color.parseColor(appConfig.aiBubbleColor)
                            val lum = (0.299 * android.graphics.Color.red(c) +
                                0.587 * android.graphics.Color.green(c) +
                                0.114 * android.graphics.Color.blue(c)) / 255
                            if (lum > 0.5) Color(0xFF1A1A1A) else Color(0xFFF0F0F0)
                        } catch (_: Exception) { MaterialTheme.colorScheme.onSurfaceVariant }
                    else MaterialTheme.colorScheme.onSurfaceVariant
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
                            } else if (isReasoningActive) {
                                // 流式生成中：轻量纯文本渲染，避免每 token 重新解析 Markdown/Markwon（完成后一次性渲染）
                                Text(
                                    text = content,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    color = bubbleColor,
                                    fontSize = appConfig.messageFontSize.sp,
                                    lineHeight = (appConfig.messageFontSize + 7).sp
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

@Composable
fun UrlViewerDialog(
    url: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    if (url == null) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = url,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                    }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Send, "浏览器打开", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, "关闭", modifier = Modifier.size(18.dp))
                    }
                }
                Divider()
                AndroidView(
                    factory = { ctx ->
                        android.webkit.WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = android.webkit.WebViewClient()
                            loadUrl(url)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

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

// ═══════════════════════════════════════════════════
//  侧边栏：会话 + 预设 + 温度 + 思考模式
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SessionSidebar(
    prefs: SharedPreferences,
    sessions: List<ChatSession>,
    activeSessionId: String,
    temperature: Float,
    thinkingMode: ThinkingMode,
    maxTokens: Int,
    followupQuestions: Boolean,
    onSessionClick: (String) -> Unit,
    onSessionLongClick: (String) -> Unit,
    onNewSession: () -> Unit,
    onDeleteSession: (String) -> Unit,
    onRenameSession: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onBatchDelete: (List<String>) -> Unit,
    isBatchMode: Boolean,
    batchDeleteIds: Set<String>,
    onExitBatchMode: () -> Unit,
    onTemperatureChange: (Float) -> Unit,
    onThinkingModeChange: (ThinkingMode) -> Unit,
    onMaxTokensChange: (Int) -> Unit,
    onFollowupQuestionsChange: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onClearAll: () -> Unit,
    autoScroll: Boolean,
    onAutoScrollChange: (Boolean) -> Unit,
    includeSystemTime: Boolean,
    onIncludeSystemTimeChange: (Boolean) -> Unit,
    appConfig: AppConfig,
    onThemeChange: (String) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onUserAvatarChange: () -> Unit,
    onAiAvatarChange: () -> Unit,
    onPickBackground: () -> Unit,
    onClearBackground: () -> Unit = {},
    onShowAppearanceSettings: () -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    var sessionsExpanded by remember { mutableStateOf(true) }
    var prefsExpanded by remember { mutableStateOf(true) }
    var contextMenuSessionId by remember { mutableStateOf<String?>(null) }

    // 直接读 sessions.size 保证列表增删时重新计算
    val filteredSessions = remember(sessions.size, searchQuery) {
        if (searchQuery.isBlank()) sessions.toList()
        else sessions.filter { it.title.contains(searchQuery, ignoreCase = true) }
            .sortedByDescending { it.updatedAt }
            .sortedByDescending { it.pinned }
    }
    val pinnedSessions = remember(sessions.size) { sessions.filter { it.pinned } }
    val normalSessions = remember(sessions.size) { sessions.filter { !it.pinned } }

    Column(modifier = Modifier.fillMaxSize()) {
        // ── 批量管理工具栏 ──
        if (isBatchMode) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onExitBatchMode, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Close, "退出多选", modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "已选 ${batchDeleteIds.size} 项",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    TextButton(
                        onClick = { onBatchDelete(batchDeleteIds.toList()) },
                        enabled = batchDeleteIds.isNotEmpty()
                    ) {
                        val delTint = if (batchDeleteIds.isNotEmpty()) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp), tint = delTint)
                        Spacer(Modifier.width(4.dp))
                        Text("删除", color = delTint, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // ── 搜索 + 新建 ──
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.weight(1f).height(40.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text("搜索会话", fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, "清除", modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                        }
                    }
                }
            }
            FilledTonalIconButton(onClick = onNewSession, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Add, "新建", modifier = Modifier.size(20.dp))
            }
        }

        // ═══════════ 会话列表 ═══════════
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            SectionHeader(
                title = "\u4f1a\u8bdd",
                expanded = sessionsExpanded,
                onToggle = { sessionsExpanded = !sessionsExpanded },
                count = filteredSessions.size
            )

            if (sessionsExpanded) {
            if (filteredSessions.isEmpty()) {
                Text(
                    text = "\u6682\u65e0\u4f1a\u8bdd",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            } else {
                // ── 置顶 ──
                if (pinnedSessions.isNotEmpty()) {
                    Text(
                        text = "\u7f6e\u9876",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    pinnedSessions.forEach { session ->
                        SessionItem(
                            session = session,
                            presetName = findRolePresetById(prefs, session.presetId)?.name ?: "",
                            isActive = session.id == activeSessionId,
                            isBatchMode = isBatchMode,
                            isChecked = session.id in batchDeleteIds,
                            showContextMenu = contextMenuSessionId == session.id,
                            onClick = { onSessionClick(session.id) },
                            onLongClick = { onSessionLongClick(session.id) },
                            onToggleContextMenu = { contextMenuSessionId = if (contextMenuSessionId == session.id) null else session.id },
                            onDismissContextMenu = { contextMenuSessionId = null },
                            onRename = { contextMenuSessionId = null; onRenameSession(session.id) },
                            onTogglePin = { contextMenuSessionId = null; onTogglePin(session.id) },
                            onDelete = { contextMenuSessionId = null; onDeleteSession(session.id) }
                        )
                    }
                }

                // ── 普通 ──
                if (normalSessions.isNotEmpty()) {
                    if (pinnedSessions.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                    }
                    normalSessions.forEach { session ->
                        SessionItem(
                            session = session,
                            presetName = findRolePresetById(prefs, session.presetId)?.name ?: "",
                            isActive = session.id == activeSessionId,
                            isBatchMode = isBatchMode,
                            isChecked = session.id in batchDeleteIds,
                            showContextMenu = contextMenuSessionId == session.id,
                            onClick = { onSessionClick(session.id) },
                            onLongClick = { onSessionLongClick(session.id) },
                            onToggleContextMenu = { contextMenuSessionId = if (contextMenuSessionId == session.id) null else session.id },
                            onDismissContextMenu = { contextMenuSessionId = null },
                            onRename = { contextMenuSessionId = null; onRenameSession(session.id) },
                            onTogglePin = { contextMenuSessionId = null; onTogglePin(session.id) },
                            onDelete = { contextMenuSessionId = null; onDeleteSession(session.id) }
                        )
                    }
                }
                }
            }
        }

        Divider()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClearAll() }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Delete, null, modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
            Spacer(Modifier.width(10.dp))
            Text("\u6e05\u7a7a\u6240\u6709\u5bf9\u8bdd", fontSize = 14.sp,
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenSettings() }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Settings, null, modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            Spacer(Modifier.width(10.dp))
            Text("\u8bbe\u7f6e", fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SectionHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    count: Int = -1,
    action: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
            null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.weight(1f)
        )
        if (count >= 0) {
            Text(
                text = "$count",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                modifier = Modifier
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        action?.invoke()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionItem(
    session: ChatSession,
    presetName: String,
    isActive: Boolean,
    isBatchMode: Boolean,
    isChecked: Boolean,
    showContextMenu: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleContextMenu: () -> Unit,
    onDismissContextMenu: () -> Unit,
    onRename: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val msgCount = session.messages.size
    val lastUserMsg = session.messages.findLast { it.role == "user" || it.role == "assistant" }?.content ?: ""
    val preview = lastUserMsg.take(30).replace("\n", " ")
    val timeAgo = formatTimeAgo(session.updatedAt)

    Box {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                ),
            shape = RoundedCornerShape(10.dp),
            color = when {
                isChecked -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                else -> Color.Transparent
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isBatchMode) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .background(
                                if (isChecked) MaterialTheme.colorScheme.primary else Color.Transparent,
                                RoundedCornerShape(4.dp),
                            )
                            .then(
                                if (!isChecked) Modifier.border(
                                    1.5.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    RoundedCornerShape(4.dp)
                                )
                                else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isChecked) {
                            Icon(Icons.Default.Check, null, modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                } else if (session.pinned) {
                    Text(
                        text = "\ud83d\udccc",
                        fontSize = 12.sp,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                }

                Icon(
                    Icons.Default.Chat, null,
                    modifier = Modifier.size(16.dp),
                    tint = if (isActive) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                )
                Spacer(Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = session.title,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                            fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = timeAgo,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (presetName.isNotEmpty()) {
                            Text(
                                text = presetName,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), RoundedCornerShape(3.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = "${msgCount}\u6761\u6d88\u606f",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        )
                        if (preview.isNotEmpty()) {
                            Text(
                                text = " \u00b7 ",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                            )
                            Text(
                                text = preview,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                            )
                        }
                    }
                }

                if (!isBatchMode) {
                    IconButton(
                        onClick = onToggleContextMenu,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            Icons.Default.MoreVert, "\u83dc\u5355",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        )
                    }
                }
            }
        }

        DropdownMenu(
            expanded = showContextMenu,
            onDismissRequest = onDismissContextMenu
        ) {
            DropdownMenuItem(
                text = { Text("\u91cd\u547d\u540d") },
                onClick = onRename,
                leadingIcon = { Icon(Icons.Default.Edit, null, modifier = Modifier.size(18.dp)) }
            )
            DropdownMenuItem(
                text = { Text(if (session.pinned) "\u53d6\u6d88\u7f6e\u9876" else "\u7f6e\u9876") },
                onClick = onTogglePin,
                leadingIcon = {
                    Text(
                        text = "\ud83d\udccc",
                        fontSize = 14.sp,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                }
            )
            DropdownMenuItem(
                text = { Text("\u5220\u9664", color = MaterialTheme.colorScheme.error) },
                onClick = onDelete,
                leadingIcon = {
                    Icon(Icons.Default.Delete, null, modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error)
                }
            )
        }
    }
}

@Composable
private fun PrefSwitchRow(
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

private fun formatTimeAgo(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    return when {
        diff < 60_000 -> "\u521a\u521a"
        diff < 3600_000 -> "${diff / 60_000}\u5206\u949f\u524d"
        diff < 86_400_000 -> "${diff / 3600_000}\u5c0f\u65f6\u524d"
        diff < 604_800_000 -> "${diff / 86_400_000}\u5929\u524d"
        else -> "${diff / 604_800_000}\u5468\u524d"
    }
}

// ═══════════════════════════════════════════════════
//  设置抽屉（API 提供商管理）
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsDrawer(
    providers: List<ApiProvider>,
    providerIndex: Int,
    modelIndex: Int,
    onProviderIndexChange: (Int) -> Unit,
    onModelIndexChange: (Int) -> Unit,
    onUpdateProvider: (Int, ApiProvider) -> Unit,
    onAddProvider: () -> Unit,
    onDeleteProvider: (Int) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val provider = providers.getOrElse(providerIndex) { providers.firstOrNull() ?: ApiProvider("", "") }

    var editName by remember(providerIndex) { mutableStateOf(provider.name) }
    var editBaseUrl by remember(providerIndex) { mutableStateOf(provider.baseUrl) }
    var editApiKey by remember(providerIndex) { mutableStateOf(provider.apiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var editModels by remember(providerIndex) { mutableStateOf(provider.models.joinToString(", ")) }

    var isFetching by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var testResults by remember { mutableStateOf<List<TestResult>>(emptyList()) }
    var testingJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var selectedTestModels by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var modelSearchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) }

    fun syncToProvider() {
        val models = editModels.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        onUpdateProvider(providerIndex, provider.copy(name = editName, baseUrl = editBaseUrl, apiKey = editApiKey, models = models))
    }

    val modelList = editModels.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val filteredModels = if (modelSearchQuery.isEmpty()) modelList else modelList.filter { it.contains(modelSearchQuery, ignoreCase = true) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Cloud, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text("API 设置", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, "关闭") }
        }

        // Provider chips
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text("提供商", fontSize = 11.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                providers.forEachIndexed { index, p ->
                    val selected = index == providerIndex
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.clickable { onProviderIndexChange(index) }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(p.name.ifEmpty { "未命名" }, fontSize = 12.sp,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                    modifier = Modifier.clickable { onAddProvider() }
                ) {
                    Icon(Icons.Default.Add, "添加", modifier = Modifier.padding(8.dp).size(16.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Divider()

        // Tabs
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier.fillMaxWidth(),
            edgePadding = 16.dp,
            divider = {}
        ) {
            listOf("基本配置", "模型管理").forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, fontSize = 13.sp,
                        fontWeight = if (selectedTab == index) FontWeight.SemiBold else FontWeight.Normal) },
                    selectedContentColor = MaterialTheme.colorScheme.primary,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            }
        }

        // Tab content
        when (selectedTab) {
            0 -> {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Info, null,
                                    modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(6.dp))
                                Text("连接信息", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedTextField(
                                value = editName, onValueChange = { editName = it },
                                label = { Text("名称") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                            )
                            OutlinedTextField(
                                value = editBaseUrl, onValueChange = { editBaseUrl = it },
                                label = { Text("Base URL") },
                                placeholder = { Text("https://api.example.com") },
                                modifier = Modifier.fillMaxWidth(), singleLine = true
                            )
                            OutlinedTextField(
                                value = editApiKey, onValueChange = { editApiKey = it },
                                label = { Text("API Key") },
                                modifier = Modifier.fillMaxWidth(), singleLine = true,
                                visualTransformation = if (showApiKey) VisualTransformation.None
                                else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showApiKey = !showApiKey },
                                        modifier = Modifier.size(32.dp)) {
                                        Icon(
                                            if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = null, modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                syncToProvider()
                                Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("保存设置", fontSize = 13.sp)
                        }
                        if (providers.size > 1) {
                            OutlinedButton(
                                onClick = { onDeleteProvider(providerIndex) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEF4444))
                            ) {
                                Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp),
                                    tint = Color(0xFFEF4444))
                                Spacer(Modifier.width(6.dp))
                                Text("删除此提供商", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
            1 -> {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    // Search bar
                    OutlinedTextField(
                        value = modelSearchQuery,
                        onValueChange = { modelSearchQuery = it },
                        placeholder = { Text("搜索模型...", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                        shape = RoundedCornerShape(12.dp),
                        colors = TextFieldDefaults.outlinedTextFieldColors(
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        ),
                        trailingIcon = if (modelSearchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { modelSearchQuery = "" }) {
                                    Icon(Icons.Default.Clear, null, modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null
                    )

                    Spacer(Modifier.height(8.dp))

                    // Action buttons
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                if (editBaseUrl.isBlank() || editApiKey.isBlank()) {
                                    Toast.makeText(context, "请先填写 Base URL 和 API Key", Toast.LENGTH_SHORT).show()
                                    return@FilledTonalButton
                                }
                                syncToProvider()
                                isFetching = true
                                scope.launch {
                                    val result = fetchModels(editBaseUrl, editApiKey)
                                    isFetching = false
                                    result.onSuccess { models ->
                                        editModels = models.distinct().joinToString(", ")
                                        syncToProvider()
                                        Toast.makeText(context, "获取到 ${models.size} 个模型", Toast.LENGTH_SHORT).show()
                                    }.onFailure { e ->
                                        Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !isFetching,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isFetching) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Cloud, null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            Text("获取模型", fontSize = 12.sp)
                        }
                        FilledTonalButton(
                            onClick = {
                                if (editBaseUrl.isBlank() || editApiKey.isBlank()) {
                                    Toast.makeText(context, "请先填写 Base URL 和 API Key", Toast.LENGTH_SHORT).show()
                                    return@FilledTonalButton
                                }
                                if (selectedTestModels.isEmpty()) {
                                    Toast.makeText(context, "请先选择要测试的模型", Toast.LENGTH_SHORT).show()
                                    return@FilledTonalButton
                                }
                                syncToProvider()
                                isTesting = true
                                testResults = emptyList()
                                testingJob = scope.launch {
                                    val toTest = selectedTestModels.sorted()
                                        .filter { it < modelList.size }
                                        .map { modelList[it] }
                                    val semaphore = kotlinx.coroutines.sync.Semaphore(5)
                                    val jobs = toTest.map { name ->
                                        launch {
                                            semaphore.acquire()
                                            try {
                                                val r = testModel(editBaseUrl, editApiKey, name)
                                                testResults = testResults + r
                                            } finally {
                                                semaphore.release()
                                            }
                                        }
                                    }
                                    jobs.forEach { it.join() }
                                    isTesting = false
                                    testingJob = null
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !isTesting && selectedTestModels.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isTesting) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            Text("测试(${selectedTestModels.size})", fontSize = 12.sp)
                        }
                    }

                    if (isTesting) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                testingJob?.cancel()
                                isTesting = false
                                testingJob = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEF4444)),
                            border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f))
                        ) {
                            Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp), tint = Color(0xFFEF4444))
                            Spacer(Modifier.width(4.dp))
                            Text("停止测试", fontSize = 12.sp, color = Color(0xFFEF4444))
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Model count + 全选/反选
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("共 ${modelList.size} 个模型", fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        if (filteredModels.size < modelList.size) {
                            Text(" · 筛选 ${filteredModels.size} 个", fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = {
                                val visibleIdx = filteredModels.mapNotNull { name ->
                                    modelList.indexOf(name).takeIf { it >= 0 }
                                }.toSet()
                                selectedTestModels = selectedTestModels + visibleIdx
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) { Text("全选", fontSize = 11.sp) }
                        TextButton(
                            onClick = {
                                val visibleIdx = filteredModels.mapNotNull { name ->
                                    modelList.indexOf(name).takeIf { it >= 0 }
                                }.toSet()
                                selectedTestModels = (selectedTestModels - visibleIdx) +
                                    (visibleIdx - selectedTestModels)
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) { Text("反选", fontSize = 11.sp) }
                    }

                    // 测试统计摘要
                    if (testResults.isNotEmpty()) {
                        val passCount = testResults.count { it.success }
                        val avgLatency = testResults.filter { it.success }
                            .map { it.latencyMs }.average().takeIf { !it.isNaN() }?.toLong() ?: 0L
                        val failedModels = testResults.filter { !it.success }.map { it.model }
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp)
                            ) {
                                Text(
                                    "成功 $passCount/${testResults.size}" +
                                        (if (passCount > 0) " · 平均 ${avgLatency}ms" else ""),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                    modifier = Modifier.weight(1f).padding(vertical = 6.dp)
                                )
                                if (failedModels.isNotEmpty() && !isTesting) {
                                    TextButton(
                                        onClick = {
                                            isTesting = true
                                            testResults = testResults.filter { it.success }
                                            testingJob = scope.launch {
                                                val semaphore = kotlinx.coroutines.sync.Semaphore(5)
                                                val jobs = failedModels.map { name ->
                                                    launch {
                                                        semaphore.acquire()
                                                        try {
                                                            val r = testModel(editBaseUrl, editApiKey, name)
                                                            testResults = testResults + r
                                                        } finally {
                                                            semaphore.release()
                                                        }
                                                    }
                                                }
                                                jobs.forEach { it.join() }
                                                isTesting = false
                                                testingJob = null
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) { Text("重试失败(${failedModels.size})", fontSize = 11.sp,
                                        color = Color(0xFFEF4444)) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))

                    // Virtual model list
                    Box(modifier = Modifier.weight(1f)) {
                        if (filteredModels.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("暂无模型\n点击「获取模型」从 API 拉取", fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                    textAlign = TextAlign.Center)
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                itemsIndexed(filteredModels) { _, modelName ->
                                    val modelIdx = modelList.indexOf(modelName)
                                    if (modelIdx < 0) return@itemsIndexed
                                    val isSelectedForTest = modelIdx in selectedTestModels
                                    val isChatModel = modelIdx == modelIndex
                                    val testResult = testResults.find { it.model == modelName }

                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = when {
                                            testResult?.success == true -> Color(0xFF10B981).copy(alpha = 0.08f)
                                            testResult?.success == false -> Color(0xFFEF4444).copy(alpha = 0.08f)
                                            isChatModel -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                        },
                                        border = when {
                                            isChatModel -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                            isSelectedForTest -> BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                                            else -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onModelIndexChange(modelIdx)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                                .fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isSelectedForTest || isChatModel,
                                                onCheckedChange = {
                                                    selectedTestModels = if (isSelectedForTest || isChatModel)
                                                        selectedTestModels - modelIdx
                                                    else selectedTestModels + modelIdx
                                                    if (!isChatModel && !isSelectedForTest) {
                                                        // When selecting a new model for test, also set as chat model
                                                        onModelIndexChange(modelIdx)
                                                    }
                                                },
                                                modifier = Modifier.size(20.dp),
                                                colors = CheckboxDefaults.colors(
                                                    checkedColor = MaterialTheme.colorScheme.primary
                                                )
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(modelName, fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = if (isChatModel) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.onSurface)
                                                if (isChatModel) {
                                                    Text("当前使用", fontSize = 10.sp,
                                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                                                }
                                            }
                                            if (testResult != null) {
                                                Spacer(Modifier.width(6.dp))
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(if (testResult.success) "✓ 通过 ${testResult.latencyMs}ms" else "✗ 失败",
                                                        fontSize = 11.sp,
                                                        color = if (testResult.success) Color(0xFF10B981)
                                                        else Color(0xFFEF4444),
                                                        fontWeight = FontWeight.SemiBold)
                                                    Text(testResult.message, fontSize = 9.sp,
                                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                if (isChatModel) Icons.Default.Check
                                                else Icons.Default.KeyboardArrowRight,
                                                null,
                                                modifier = Modifier.size(18.dp),
                                                tint = if (isChatModel) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════
//  外观设置弹窗
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettingsDialog(
    appConfig: AppConfig,
    onConfigChange: (AppConfig) -> Unit,
    onDismiss: () -> Unit,
    onPickUserAvatar: () -> Unit = {},
    onPickAiAvatar: () -> Unit = {},
    onPickBackground: () -> Unit = {},
    onClearBackground: () -> Unit = {}
) {
    val context = LocalContext.current
    var showColorSection by remember { mutableStateOf(true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                                    .then(Modifier.background(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                        RoundedCornerShape(10.dp)
                                    )),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Palette, null,
                                    tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("外观自定义", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    themePresets.find { it.id == appConfig.themeId }?.name ?: "经典紫",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, "关闭",
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                            }
                        }
                    }
                    Divider()
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ═══ Theme Presets ═══
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Palette, null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("主题预设", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            Text("共${themePresets.size}种主题", fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        }
                        Spacer(Modifier.height(12.dp))
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            themePresets.forEach { preset ->
                                val isSelected = preset.id == appConfig.themeId
                                val lightPrimary = try { Color(android.graphics.Color.parseColor(preset.lightPrimary)) }
                                catch (_: Exception) { Color(0xFF7C4DFF) }
                                val lightSurface = try {
                                    val s = preset.lightSurface
                                    if (s.isNotEmpty()) Color(android.graphics.Color.parseColor(s)) else Color(0xFFFFFFFF)
                                } catch (_: Exception) { Color(0xFFFFFFFF) }
                                val darkPrimary = try { Color(android.graphics.Color.parseColor(preset.darkPrimary)) }
                                catch (_: Exception) { Color(0xFFB388FF) }
                                val darkSurface = try {
                                    val s = preset.darkSurface
                                    if (s.isNotEmpty()) Color(android.graphics.Color.parseColor(s)) else Color(0xFF1E1E2E)
                                } catch (_: Exception) { Color(0xFF1E1E2E) }

                                // 根据 darkMode 选择预览色
                                val previewBg = if (appConfig.isDarkMode) darkSurface else lightSurface
                                val accentGrad = if (appConfig.isDarkMode) {
                                    listOf(darkPrimary.copy(alpha = 0.6f), darkPrimary)
                                } else {
                                    listOf(lightPrimary, lightPrimary.copy(alpha = 0.7f))
                                }

                                Card(
                                    modifier = Modifier
                                        .width(100.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            onConfigChange(appConfig.copy(themeId = preset.id))
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected)
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        else
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                    ),
                                    border = if (isSelected)
                                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                    else
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                ) {
                                    Column {
                                        // 预览色块（顶部渐变）
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .background(
                                                    Brush.verticalGradient(accentGrad),
                                                    shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(Icons.Default.Check, null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp))
                                            }
                                        }
                                        // 预览底色
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(20.dp)
                                                .background(previewBg, shape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
                                        )
                                        // 名称
                                        Text(
                                            preset.name,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp, vertical = 5.dp),
                                            maxLines = 1,
                                            textAlign = TextAlign.Center,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ═══ Mode Toggle Card ═══
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Tune, null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("显示模式", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("跟随系统", fontSize = 14.sp)
                                Text("自动匹配系统深色/浅色", fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                            }
                            Switch(
                                checked = appConfig.followSystemTheme,
                                onCheckedChange = { onConfigChange(appConfig.copy(followSystemTheme = it)) }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("暗色模式", fontSize = 14.sp,
                                    color = if (appConfig.followSystemTheme) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f) else MaterialTheme.colorScheme.onSurface)
                                Text("切换深色/浅色主题", fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                            }
                            Switch(
                                checked = appConfig.isDarkMode,
                                enabled = !appConfig.followSystemTheme,
                                onCheckedChange = { onConfigChange(appConfig.copy(isDarkMode = it)) }
                            )
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Spacer(Modifier.height(8.dp))
                            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("动态颜色", fontSize = 14.sp)
                                    Text("使用系统 Material You 配色", fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                                }
                                Switch(
                                    checked = appConfig.useDynamicColor,
                                    onCheckedChange = { onConfigChange(appConfig.copy(useDynamicColor = it)) }
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("显示头像", fontSize = 14.sp)
                                    Text("聊天消息旁显示用户和 AI 头像", fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                                }
                                Switch(
                                    checked = appConfig.showAvatars,
                                    onCheckedChange = { onConfigChange(appConfig.copy(showAvatars = it)) }
                                )
                            }
                        }
                    }
                }

                // ═══ Font Settings Card ═══
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FormatSize, null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("字体与排版", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(12.dp))

                        AppSliderItem("全局缩放", "${(appConfig.fontScale * 100).toInt()}%",
                            appConfig.fontScale, 0.8f..1.5f, 13,
                            { onConfigChange(appConfig.copy(fontScale = it)) })

                        AppSliderItem("消息字号", "${appConfig.messageFontSize.toInt()}sp",
                            appConfig.messageFontSize, 12f..24f, 11,
                            { onConfigChange(appConfig.copy(messageFontSize = it)) })

                        AppSliderItem("代码字号", "${appConfig.codeFontSize.toInt()}sp",
                            appConfig.codeFontSize, 10f..20f, 9,
                            { onConfigChange(appConfig.copy(codeFontSize = it)) })

                        AppSliderItem("表格字号", "${appConfig.tableFontSize.toInt()}sp",
                            appConfig.tableFontSize, 10f..18f, 7,
                            { onConfigChange(appConfig.copy(tableFontSize = it)) })
                    }
                }

                // ═══ Code Block Card ═══
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("</>", fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("代码块主题", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(12.dp))
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val presets = listOf("dark" to "深色", "monokai" to "Monokai", "light" to "浅色", "custom" to "自定义")
                            presets.forEach { (id, name) ->
                                val selected = id == appConfig.codeBlockPreset
                                val colors = codeBlockPresets[id] ?: codeBlockPresets["dark"]!!
                                val bg = try { Color(android.graphics.Color.parseColor(colors.bg)) }
                                catch (_: Exception) { Color(0xFF1A1A2E) }
                                val textCol = try { Color(android.graphics.Color.parseColor(colors.text)) }
                                catch (_: Exception) { Color(0xFFE0E0E0) }
                                val headerCol = try { Color(android.graphics.Color.parseColor(colors.header)) }
                                catch (_: Exception) { Color(0xFF16213E) }

                                Surface(
                                    modifier = Modifier
                                        .width(150.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onConfigChange(appConfig.copy(codeBlockPreset = id))
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = if (selected) 4.dp else 0.dp,
                                    border = if (selected)
                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                    else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(20.dp)
                                                .background(headerCol)
                                                .padding(horizontal = 8.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text("code", fontSize = 9.sp, color = textCol.copy(alpha = 0.6f))
                                            if (selected) {
                                                Icon(Icons.Default.Check, null,
                                                    tint = textCol,
                                                    modifier = Modifier.size(12.dp)
                                                        .align(Alignment.CenterEnd))
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(36.dp)
                                                .background(bg)
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Text("fn main() {\n  println!(\"hi\");\n}",
                                                fontSize = 8.sp,
                                                color = textCol.copy(alpha = 0.8f),
                                                lineHeight = 10.sp,
                                                maxLines = 3)
                                        }
                                        Text(name,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                                    }
                                }
                            }
                        }
                        if (appConfig.codeBlockPreset == "custom") {
                            Spacer(Modifier.height(12.dp))
                            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(Modifier.height(12.dp))
                            AppColorInput("背景色", appConfig.codeBlockBgColor) {
                                onConfigChange(appConfig.copy(codeBlockBgColor = it))
                            }
                            Spacer(Modifier.height(8.dp))
                            AppColorInput("文字色", appConfig.codeBlockTextColor) {
                                onConfigChange(appConfig.copy(codeBlockTextColor = it))
                            }
                            Spacer(Modifier.height(8.dp))
                            AppColorInput("标题栏色", appConfig.codeBlockHeaderColor) {
                                onConfigChange(appConfig.copy(codeBlockHeaderColor = it))
                            }
                        }
                    }
                }

                // ═══ Color Customization Card (collapsible) ═══
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showColorSection = !showColorSection },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("颜色自定义", fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f))
                            Icon(
                                if (showColorSection) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                null,
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (showColorSection) {
                            Spacer(Modifier.height(12.dp))

                            // ═══ 自定义主题配色 ═══
                            val isCustomTheme = appConfig.themeId == "custom"
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("自定义主题配色", fontSize = 13.sp, fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f))
                                if (isCustomTheme) {
                                    Text("已启用", fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary)
                                } else {
                                    TextButton(
                                        onClick = { onConfigChange(appConfig.copy(themeId = "custom")) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) { Text("启用", fontSize = 11.sp) }
                                }
                            }
                            Text("设置主色/辅色/背景，切换到自定义主题后即时生效", fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                            Spacer(Modifier.height(6.dp))
                            Text("主色 Primary", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            AppColorRow(appConfig.customPrimary, {
                                onConfigChange(appConfig.copy(customPrimary = it, themeId = "custom"))
                            }, listOf("#7C4DFF" to "紫", "#1565C0" to "蓝", "#00897B" to "绿", "#FF8F00" to "橙"))
                            AppColorInput("自定义主色", appConfig.customPrimary) {
                                onConfigChange(appConfig.copy(customPrimary = it, themeId = "custom"))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("辅色 Secondary", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            AppColorInput("自定义辅色（留空自动派生）", appConfig.customSecondary) {
                                onConfigChange(appConfig.copy(customSecondary = it, themeId = "custom"))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("背景 Surface", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            AppColorInput("自定义背景色（留空用默认）", appConfig.customSurface) {
                                onConfigChange(appConfig.copy(customSurface = it, themeId = "custom"))
                            }

                            Spacer(Modifier.height(12.dp))
                            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(Modifier.height(12.dp))

                            Text("状态栏颜色", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            Spacer(Modifier.height(6.dp))
                            AppColorRow(appConfig.statusBarColor, {
                                onConfigChange(appConfig.copy(statusBarColor = it))
                            }, listOf("" to "透明", "#FFFFFF" to "白色", "#000000" to "黑色",
                                (themePresets.find { p -> p.id == appConfig.themeId }?.let {
                                    if (appConfig.isDarkMode) it.darkPrimary else it.lightPrimary
                                } ?: "#6650A4") to "主色"))
                            Spacer(Modifier.height(4.dp))
                            AppColorInput("自定义状态栏色", appConfig.statusBarColor) {
                                onConfigChange(appConfig.copy(statusBarColor = it))
                            }

                            Spacer(Modifier.height(12.dp))
                            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(Modifier.height(12.dp))

                            Text("用户消息气泡色", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            Spacer(Modifier.height(6.dp))
                            AppColorRow(appConfig.userBubbleColor, {
                                onConfigChange(appConfig.copy(userBubbleColor = it))
                            }, listOf("" to "默认", "#1976D2" to "蓝色", "#388E3C" to "绿色", "#F57C00" to "橙色"))
                            Spacer(Modifier.height(4.dp))
                            AppColorInput("自定义气泡色", appConfig.userBubbleColor) {
                                onConfigChange(appConfig.copy(userBubbleColor = it))
                            }

                            Spacer(Modifier.height(12.dp))
                            Text("AI 回复气泡色", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            Spacer(Modifier.height(6.dp))
                            AppColorRow(appConfig.aiBubbleColor, {
                                onConfigChange(appConfig.copy(aiBubbleColor = it))
                            }, listOf("" to "默认", "#F3E5F5" to "浅紫", "#E3F2FD" to "浅蓝", "#E8F5E9" to "浅绿"))
                            Spacer(Modifier.height(4.dp))
                            AppColorInput("自定义气泡色", appConfig.aiBubbleColor) {
                                onConfigChange(appConfig.copy(aiBubbleColor = it))
                            }

                            Spacer(Modifier.height(12.dp))
                            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(Modifier.height(12.dp))

                            Text("表格标题行颜色", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            Spacer(Modifier.height(6.dp))
                            AppColorRow(appConfig.tableHeaderColor, {
                                onConfigChange(appConfig.copy(tableHeaderColor = it))
                            }, listOf("" to "默认", "#F5F5F5" to "浅灰", "#FFF8E1" to "浅黄", "#E8EAF6" to "浅蓝"))
                            Spacer(Modifier.height(4.dp))
                            AppColorInput("自定义标题色", appConfig.tableHeaderColor) {
                                onConfigChange(appConfig.copy(tableHeaderColor = it))
                            }

                            Spacer(Modifier.height(12.dp))
                            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(Modifier.height(12.dp))

                            Text("全屏表格背景色", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            Spacer(Modifier.height(6.dp))
                            AppColorRow(appConfig.tableFullscreenBgColor, {
                                onConfigChange(appConfig.copy(tableFullscreenBgColor = it))
                            }, listOf("" to "默认", "#FFFFFF" to "白色", "#FAFAFA" to "浅灰", "#FFFDE7" to "浅黄"))
                            Spacer(Modifier.height(4.dp))
                            AppColorInput("自定义背景色", appConfig.tableFullscreenBgColor) {
                                onConfigChange(appConfig.copy(tableFullscreenBgColor = it))
                            }
                        }
                    }
                }

                // ═══ Avatar & Background Card ═══
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("头像与背景", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("用户头像", fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { onPickUserAvatar() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    val bmp = remember(appConfig.userAvatarPath) {
                                        if (appConfig.userAvatarPath.isNotEmpty())
                                            try { BitmapFactory.decodeFile(appConfig.userAvatarPath) } catch (_: Exception) { null }
                                        else null
                                    }
                                    if (bmp != null) {
                                        Image(bitmap = bmp.asImageBitmap(), contentDescription = null,
                                            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    } else {
                                        Text("👤", fontSize = 24.sp)
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("AI 头像", fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { onPickAiAvatar() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    val bmp = remember(appConfig.aiAvatarPath) {
                                        if (appConfig.aiAvatarPath.isNotEmpty())
                                            try { BitmapFactory.decodeFile(appConfig.aiAvatarPath) } catch (_: Exception) { null }
                                        else null
                                    }
                                    if (bmp != null) {
                                        Image(bitmap = bmp.asImageBitmap(), contentDescription = null,
                                            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    } else {
                                        Text("🤖", fontSize = 24.sp)
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("聊天背景", fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(56.dp, 40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { onPickBackground() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    val bgPath = appConfig.chatBackgroundPath
                                    if (bgPath.isNotEmpty()) {
                                        val bgBmp = remember(bgPath) {
                                            try { BitmapFactory.decodeFile(bgPath) } catch (_: Exception) { null }
                                        }
                                        if (bgBmp != null) {
                                            Image(bitmap = bgBmp.asImageBitmap(), contentDescription = null,
                                                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                        } else Text("🖼", fontSize = 16.sp)
                                    } else Text("🖼", fontSize = 16.sp)
                                }
                                if (appConfig.chatBackgroundPath.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    TextButton(
                                        onClick = onClearBackground,
                                        modifier = Modifier.height(28.dp)
                                    ) { Text("清除", fontSize = 10.sp) }
                                }
                            }
                        }
                    }
                }

                // ═══ Reset Button ═══
                OutlinedButton(
                    onClick = {
                        onConfigChange(AppConfig(
                            themeId = appConfig.themeId,
                            isDarkMode = appConfig.isDarkMode,
                            useDynamicColor = appConfig.useDynamicColor,
                            userAvatarPath = appConfig.userAvatarPath,
                            aiAvatarPath = appConfig.aiAvatarPath,
                            chatBackgroundPath = appConfig.chatBackgroundPath
                        ))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("重置所有外观设置")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun AppSliderItem(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            Text(valueLabel, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AppColorRow(
    currentValue: String,
    onSelect: (String) -> Unit,
    options: List<Pair<String, String>>
) {
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (hex, name) ->
            val selected = hex == currentValue
            val bgColor = if (hex.isEmpty())
                MaterialTheme.colorScheme.surfaceVariant
            else try { Color(android.graphics.Color.parseColor(hex)) }
            catch (_: Exception) { MaterialTheme.colorScheme.surfaceVariant }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.clickable { onSelect(hex) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(bgColor)
                            .then(if (hex.isEmpty()) Modifier.border(
                                1.dp, MaterialTheme.colorScheme.outline, CircleShape
                            ) else Modifier)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        name, fontSize = 12.sp,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AppColorInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    val currentColor = if (value.isNotEmpty())
        try { Color(android.graphics.Color.parseColor(value)) }
        catch (_: Exception) { Color.Gray }
    else Color.Transparent

    Row(
        modifier = Modifier.fillMaxWidth().clickable { showPicker = true },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
        if (value.isNotEmpty()) {
            Text(value, fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            Spacer(Modifier.width(8.dp))
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(currentColor)
                .then(if (value.isEmpty()) Modifier.border(
                    1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp)
                ) else Modifier)
        )
    }

    if (showPicker) {
        ColorPickerDialog(
            currentColor = value,
            onSelect = { onValueChange(it); showPicker = false },
            onDismiss = { showPicker = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ColorPickerDialog(
    currentColor: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val presetColors = listOf(
        "" to "默认",
        "#F44336" to "红", "#E91E63" to "粉", "#9C27B0" to "紫",
        "#673AB7" to "深紫", "#3F51B5" to "靛蓝", "#2196F3" to "蓝",
        "#03A9F4" to "浅蓝", "#00BCD4" to "青", "#009688" to " teal",
        "#4CAF50" to "绿", "#8BC34A" to "浅绿", "#CDDC39" to " lime",
        "#FFEB3B" to "黄", "#FFC107" to "琥珀", "#FF9800" to "橙",
        "#FF5722" to "深橙", "#795548" to "棕", "#9E9E9E" to "灰",
        "#607D8B" to "蓝灰", "#000000" to "黑", "#FFFFFF" to "白"
    )
    var customHex by remember { mutableStateOf(currentColor) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("选择颜色", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presetColors.forEach { (hex, name) ->
                        val selected = hex == currentColor
                        val bg = if (hex.isEmpty()) MaterialTheme.colorScheme.surfaceVariant
                        else try { Color(android.graphics.Color.parseColor(hex)) }
                        catch (_: Exception) { MaterialTheme.colorScheme.surfaceVariant }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { onSelect(hex) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(16.dp).clip(CircleShape).background(bg)
                                        .then(if (hex.isEmpty()) Modifier.border(
                                            1.dp, MaterialTheme.colorScheme.outline, CircleShape
                                        ) else Modifier)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(name, fontSize = 11.sp,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Divider()
                Spacer(Modifier.height(8.dp))
                Text("自定义颜色", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customHex,
                        onValueChange = {
                            customHex = it
                            if (it.isEmpty() || it.matches(Regex("^#[0-9A-Fa-f]{0,6}$"))) {
                                onSelect(it)
                            }
                        },
                        placeholder = { Text("#RRGGBB", fontSize = 12.sp) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp)
                    )
                    Spacer(Modifier.width(8.dp))
                    val preview = try { Color(android.graphics.Color.parseColor(customHex)) }
                    catch (_: Exception) { Color.Transparent }
                    Box(
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)).background(preview)
                            .then(if (customHex.isEmpty()) Modifier.border(
                                1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp)
                            ) else Modifier)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════
//  设置中心弹窗
// ═══════════════════════════════════════════════════

@Composable
fun SettingsHubDialog(
    onDismiss: () -> Unit,
    onOpenApi: () -> Unit,
    onOpenPrefs: () -> Unit,
    onOpenGlobalSessionSettings: () -> Unit = {},
    onOpenMemory: () -> Unit,
    onOpenHelp: () -> Unit = {},
    onOpenPresetManager: () -> Unit = {},
    onOpenWebFetch: () -> Unit = {},
    onOpenSearchConfig: () -> Unit = {},
    onExport: () -> Unit = {},
    onImport: () -> Unit = {},
    onOpenLogs: () -> Unit = {}
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Settings, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("设置", fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "关闭") }
                }
                Divider()
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsEntryButton(Icons.Default.Cloud, "API 设置", "管理提供商、模型、API密钥", onOpenApi)
                    SettingsEntryButton(Icons.Default.Tune, "偏好设置", "温度、思考模式、主题、外观", onOpenPrefs)
                    SettingsEntryButton(Icons.Default.Settings, "全局会话设置", "新会话的默认参数：温度、Token、搜索等", onOpenGlobalSessionSettings)
                    SettingsEntryButton(Icons.Default.Face, "角色预设", "30个内置角色 + 自定义预设，定义 AI 行为风格", onOpenPresetManager)
                    SettingsEntryButton(Icons.Default.Bookmark, "记忆系统", "跨对话记忆，自动注入系统提示词", onOpenMemory)
                    SettingsEntryButton(Icons.Default.Search, "联网搜索配置", "搜索引擎、结果数量", onOpenSearchConfig)
                    SettingsEntryButton(Icons.Default.Refresh, "网页抓取设置", "配置触发词，自动抓取网页内容辅助 AI 回答", onOpenWebFetch)
                    SettingsEntryButton(Icons.Default.Info, "使用教程", "功能说明与操作指南", onOpenHelp)
                    Divider(modifier = Modifier.padding(vertical = 4.dp))
                    SettingsEntryButton(Icons.Default.Save, "导出配置", "将所有设置、对话、预设导出为 JSON 文件", onExport)
                    SettingsEntryButton(Icons.Default.Refresh, "导入配置", "从 JSON 文件恢复设置（将覆盖当前数据）", onImport)
                    SettingsEntryButton(Icons.Default.Info, "日志", "查看请求和响应日志，方便排查错误", onOpenLogs)
                }
            }
        }
    }
}

@Composable
private fun SettingsEntryButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String,
    onClick: () -> Unit
) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            }
            Icon(Icons.Default.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
        }
    }
}

// ═══════════════════════════════════════════════════
//  全局模型搜索弹窗（跨提供商）
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ModelSearchDialog(
    providers: List<ApiProvider>,
    currentProviderIndex: Int,
    currentModelIndex: Int,
    onSelect: (providerIndex: Int, modelIndex: Int) -> Unit,
    onDismiss: () -> Unit
) {
    if (providers.isEmpty()) return
    var search by remember { mutableStateOf("") }
    var selectedProviderIdx by remember { mutableStateOf(currentProviderIndex) }
    val displayProvider = providers.getOrElse(selectedProviderIdx) { providers.first() }
    val filteredModels = remember(displayProvider.models, search) {
        displayProvider.models.filter { it.contains(search, ignoreCase = true) }
    }
    val globalResults = remember(providers, search) {
        if (search.isBlank()) emptyList()
        else providers.flatMapIndexed { pIdx, p ->
            p.models.filter { it.contains(search, ignoreCase = true) }
                .map { Triple(pIdx, p.models.indexOf(it), it) }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize().padding(top = 48.dp),
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("选择模型", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "关闭") }
                }
                OutlinedTextField(value = search, onValueChange = { search = it },
                    placeholder = { Text("搜索所有提供商的模型...", fontSize = 13.sp) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true)
                Spacer(Modifier.height(8.dp))
                FlowRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    providers.forEachIndexed { idx, provider ->
                        val sel = idx == selectedProviderIdx
                        Surface(shape = RoundedCornerShape(16.dp),
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { selectedProviderIdx = idx }) {
                            Text(provider.name, fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp)); Divider()
                LazyColumn(modifier = Modifier.weight(1f)) {
                    if (search.isNotBlank() && globalResults.isNotEmpty()) {
                        item { Text("全局搜索", fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                        items(globalResults) { (pIdx, mIdx, name) ->
                            val isSel = pIdx == currentProviderIndex && mIdx == currentModelIndex
                            Row(modifier = Modifier.fillMaxWidth().clickable { onSelect(pIdx, mIdx); onDismiss() }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                if (isSel) { Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(8.dp)) }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(name, fontSize = 14.sp, fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal)
                                    Text(providers[pIdx].name, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                                }
                            }
                        }
                        item { Divider(modifier = Modifier.padding(vertical = 8.dp)) }
                    }
                    item { Text(displayProvider.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                    items(filteredModels) { model ->
                        val mIdx = displayProvider.models.indexOf(model)
                        val isSel = selectedProviderIdx == currentProviderIndex && mIdx == currentModelIndex
                        Row(modifier = Modifier.fillMaxWidth().clickable { onSelect(selectedProviderIdx, mIdx); onDismiss() }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (isSel) { Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(8.dp)) }
                            Text(model, fontSize = 14.sp, fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════
//  角色预设选择器弹窗
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RolePresetSelectorDialog(
    prefs: SharedPreferences,
    currentPresetId: String,
    onSelect: (String) -> Unit,
    onManage: () -> Unit,
    onEditPreset: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val allPresets = remember { getAllRolePresets(prefs) }
    val customPresetsList = remember { loadCustomPresets(prefs) } // already newest-first
    val categories = allPresets.map { it.category }.distinct()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var showCustomOnly by remember { mutableStateOf(false) }
    var defaultPresetId by remember { mutableStateOf(loadDefaultPresetId(prefs)) }

    val filteredPresets = remember(searchQuery, selectedCategory, showCustomOnly, categories) {
        val base = if (showCustomOnly) customPresetsList else allPresets
        base.filter { preset ->
            (searchQuery.isBlank() || preset.name.contains(searchQuery, ignoreCase = true) ||
                preset.description.contains(searchQuery, ignoreCase = true)) &&
            (selectedCategory == null || preset.category == selectedCategory)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(top = 48.dp),
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Face, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("角色预设", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onManage) {
                        Text("管理", fontSize = 13.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "关闭") }
                }
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(44.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text("搜索预设角色", fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, "清除", modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                // Tab index: 0=自定义, 1=全部, 2+=categories
                val currentTabIndex = when {
                    showCustomOnly -> 0
                    selectedCategory == null -> 1
                    else -> categories.indexOf(selectedCategory) + 2
                }
                ScrollableTabRow(
                    selectedTabIndex = currentTabIndex,
                    modifier = Modifier.fillMaxWidth(),
                    edgePadding = 16.dp,
                    divider = {}
                ) {
                    Tab(
                        selected = showCustomOnly,
                        onClick = { showCustomOnly = true; selectedCategory = null },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Text("自定义", fontSize = 12.sp, modifier = Modifier.padding(vertical = 10.dp),
                            color = if (showCustomOnly) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    }
                    Tab(
                        selected = !showCustomOnly && selectedCategory == null,
                        onClick = { showCustomOnly = false; selectedCategory = null },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Text("全部", fontSize = 12.sp, modifier = Modifier.padding(vertical = 10.dp),
                            color = if (!showCustomOnly && selectedCategory == null) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    }
                    categories.forEach { cat ->
                        Tab(
                            selected = !showCustomOnly && selectedCategory == cat,
                            onClick = { showCustomOnly = false; selectedCategory = cat },
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Text(cat, fontSize = 12.sp, modifier = Modifier.padding(vertical = 10.dp),
                                color = if (!showCustomOnly && selectedCategory == cat) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        }
                    }
                }
                Divider()
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(filteredPresets) { preset ->
                        val isSelected = preset.id == currentPresetId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(preset.id) }
                                .padding(horizontal = 12.dp, vertical = 3.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, null, modifier = Modifier.size(20.dp),
                                            tint = MaterialTheme.colorScheme.onPrimary)
                                    } else {
                                        Text(preset.name.take(1), fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(preset.name, fontSize = 14.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false))
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                        ) {
                                            Text(preset.category, fontSize = 9.sp,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer)
                                        }
                                        if (preset.isBuiltIn) {
                                            Spacer(Modifier.width(4.dp))
                                            Text("内置", fontSize = 9.sp,
                                                color = MaterialTheme.colorScheme.outline,
                                                modifier = Modifier
                                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), RoundedCornerShape(3.dp))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp))
                                        }
                                    }
                                    if (preset.description.isNotEmpty()) {
                                        Text(preset.description, fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 1.dp))
                                    }
                                }
                                Spacer(Modifier.width(4.dp))
                                val isDefault = preset.id == defaultPresetId
                                IconButton(onClick = {
                                    defaultPresetId = if (isDefault) "" else preset.id
                                    saveDefaultPresetId(prefs, defaultPresetId)
                                }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Bookmark, if (isDefault) "取消默认" else "设为默认",
                                        modifier = Modifier.size(16.dp),
                                        tint = if (isDefault) Color(0xFFF59E0B)
                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f))
                                }
                                IconButton(onClick = { onEditPreset(preset.id) },
                                    modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Edit, "编辑预设", modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                                }
                            }
                        }
                    }
                    if (filteredPresets.isEmpty()) {
                        item {
                            Text("没有匹配的预设", fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth().padding(32.dp),
                                textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RolePresetManagerDialog(
    prefs: SharedPreferences,
    initialEditPresetId: String? = null,
    onDismiss: () -> Unit,
    onBackToSelector: () -> Unit
) {
    var customPresets by remember { mutableStateOf(loadCustomPresets(prefs)) }
    var defaultPresetId by remember { mutableStateOf(loadDefaultPresetId(prefs)) }
    var showAddEdit by remember { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<PresetTemplate?>(null) }
    var showCopyBuiltIn by remember { mutableStateOf(false) }
    var deleteConfirmId by remember { mutableStateOf<String?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    // Fields for the inline edit form
    var editName by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf("🔧 工具") }
    var editDescription by remember { mutableStateOf("") }
    var editSystemPrompt by remember { mutableStateOf("") }
    var editOpenings by remember { mutableStateOf(mutableListOf("")) }
    var editOpeningIndex by remember { mutableStateOf(0) }
    var showFullscreenSystemPrompt by remember { mutableStateOf(false) }
    var showFullscreenOpening by remember { mutableStateOf(false) }

    fun persistCustomPresets() {
        saveCustomPresets(prefs, customPresets)
    }

    val importPresetLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                // 获取文件名
                val fileName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
                } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "unknown"

                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null) {
                    val preset = importCharaCard(bytes, fileName)
                    if (preset != null) {
                        customPresets = listOf(preset) + customPresets
                        persistCustomPresets()
                        Toast.makeText(context, "已导入「${preset.name}」", Toast.LENGTH_SHORT).show()
                    } else {
                        importError = "无法解析角色卡文件\n支持格式：JSON（chara_card_v2）或 PNG（嵌入角色数据）"
                    }
                }
            } catch (e: Exception) {
                importError = "导入失败: ${e.message}"
            }
        }
    }

    fun openEditDialog(preset: PresetTemplate?) {
        editingPreset = preset
        if (preset != null) {
            editName = preset.name
            editCategory = preset.category
            editDescription = preset.description
            editSystemPrompt = preset.systemPrompt
            val lines = preset.effectiveOpeningLines()
            editOpenings = lines.toMutableList().ifEmpty { mutableListOf("") }
            editOpeningIndex = 0
        } else {
            editName = ""
            editCategory = "🔧 工具"
            editDescription = ""
            editSystemPrompt = ""
            editOpenings = mutableListOf("")
            editOpeningIndex = 0
        }
        showAddEdit = true
    }

    // Auto-open edit form for a specific preset (from selector's edit button)
    LaunchedEffect(initialEditPresetId) {
        if (initialEditPresetId != null && !showAddEdit) {
            val allPreset = getAllRolePresets(prefs).find { it.id == initialEditPresetId }
            if (allPreset != null) {
                openEditDialog(allPreset)
            }
        }
    }

    fun saveEdit() {
        val presetRef = editingPreset
        if (editName.isNotBlank() && editSystemPrompt.isNotBlank()) {
            val id = presetRef?.id ?: "custom_${System.currentTimeMillis()}"
            val filteredOpenings = editOpenings.map { it.trim() }.filter { it.isNotEmpty() }
            val newPreset = PresetTemplate(
                id = id,
                name = editName.trim(),
                category = editCategory,
                isBuiltIn = presetRef?.isBuiltIn ?: false,
                description = editDescription.trim(),
                systemPrompt = editSystemPrompt.trim(),
                openingLine = filteredOpenings.firstOrNull() ?: "",
                openingLines = filteredOpenings
            )
            if (presetRef != null) {
                val existing = customPresets.find { it.id == presetRef.id }
                if (existing != null) {
                    customPresets = customPresets.map { if (it.id == presetRef.id) newPreset else it }
                } else {
                    // Editing a built-in preset: add as custom override
                    customPresets = listOf(newPreset) + customPresets
                }
            } else {
                customPresets = listOf(newPreset) + customPresets
            }
            persistCustomPresets()
        }
        showAddEdit = false
        editingPreset = null
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(top = 48.dp),
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            color = MaterialTheme.colorScheme.background
        ) {

    // Inline edit form — shown within the same dialog, NOT as a nested dialog
    if (showAddEdit) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    showAddEdit = false
                    editingPreset = null
                }) {
                    Icon(Icons.Default.ArrowBack, "返回")
                }
                Text(
                    if (editingPreset != null) "编辑预设" else "新建预设",
                    fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
            }
            Divider()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = editName, onValueChange = { editName = it },
                    label = { Text("预设名称 *") },
                    modifier = Modifier.weight(1f), singleLine = true
                )
                var categoryExpanded by remember { mutableStateOf(false) }
                val allCategories = builtInRolePresets.map { it.category }.distinct()
                Box(modifier = Modifier.width(120.dp)) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth().height(56.dp).clickable { categoryExpanded = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(editCategory, fontSize = 14.sp,
                                modifier = Modifier.weight(1f))
                            Icon(Icons.Default.KeyboardArrowDown, null,
                                modifier = Modifier.size(18.dp))
                        }
                    }
                    DropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        allCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    editCategory = cat
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = editDescription, onValueChange = { editDescription = it },
                label = { Text("简介") },
                placeholder = { Text("一句话描述此预设的用途") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = editSystemPrompt, onValueChange = { editSystemPrompt = it },
                label = { Text("系统提示词 *") },
                placeholder = { Text("完整的 system prompt，定义 AI 的角色、行为规则、输出格式...") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                maxLines = 15,
                trailingIcon = {
                    IconButton(onClick = { showFullscreenSystemPrompt = true }, modifier = Modifier.size(24.dp)) {
                        Text("⛶", fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                    }
                },
                supportingText = { Text("此内容将作为 system prompt 发送给 AI，支持 Markdown 格式") }
            )

            // 多开场白编辑
            Text("开场白 (选填)", fontSize = 13.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            Text("对话开始时显示的消息，不会发送给 AI", fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
            Row(verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = {
                    if (editOpeningIndex > 0) editOpeningIndex--
                }, enabled = editOpeningIndex > 0, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.KeyboardArrowLeft, "上一个", modifier = Modifier.size(18.dp))
                }
                Text("${editOpeningIndex + 1}/${editOpenings.size}", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(horizontal = 4.dp))
                IconButton(onClick = {
                    if (editOpeningIndex < editOpenings.size - 1) editOpeningIndex++
                }, enabled = editOpeningIndex < editOpenings.size - 1, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.KeyboardArrowRight, "下一个", modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = {
                    editOpenings = editOpenings.toMutableList().also { it.add(editOpeningIndex + 1, "") }
                    editOpeningIndex++
                }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Add, "添加开场白", modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = {
                    if (editOpenings.size > 1) {
                        editOpenings = editOpenings.toMutableList().also { it.removeAt(editOpeningIndex) }
                        if (editOpeningIndex >= editOpenings.size) editOpeningIndex = editOpenings.size - 1
                    } else {
                        editOpenings = mutableListOf("")
                    }
                }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Delete, "删除开场白", modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error)
                }
            }
            if (editOpenings.isNotEmpty()) {
                OutlinedTextField(
                    value = editOpenings.getOrElse(editOpeningIndex) { "" },
                    onValueChange = { newValue ->
                        editOpenings = editOpenings.toMutableList().also {
                            if (editOpeningIndex < it.size) it[editOpeningIndex] = newValue
                        }
                    },
                    placeholder = { Text("输入第 ${editOpeningIndex + 1} 条开场白") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    maxLines = 3,
                    trailingIcon = {
                        IconButton(onClick = { showFullscreenOpening = true }, modifier = Modifier.size(24.dp)) {
                            Text("⛶", fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        }
                    }
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { saveEdit() },
                    enabled = editName.isNotBlank() && editSystemPrompt.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) { Text("保存") }
                OutlinedButton(onClick = {
                    showAddEdit = false
                    editingPreset = null
                }, modifier = Modifier.weight(1f)) {
                    Text("取消")
                }
            }
        }
    } else {
        // Main content — preset list
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackToSelector) {
                    Icon(Icons.Default.ArrowBack, "返回选择器")
                }
                Icon(Icons.Default.Face, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("管理预设", fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, "关闭")
                }
            }
            Divider()
            Spacer(Modifier.height(4.dp))
            Text("内置预设", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            Text("内置预设不可编辑或删除，但你可以复制后修改。",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f))
            TextButton(onClick = { showCopyBuiltIn = true }) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("复制内置预设作为自定义", fontSize = 11.sp)
            }
            TextButton(onClick = { importPresetLauncher.launch(arrayOf("application/json", "image/png")) }) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("从文件导入角色卡 (JSON / PNG)", fontSize = 11.sp)
            }

            Spacer(Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("自定义预设", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.weight(1f))
                IconButton(onClick = { openEditDialog(null) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Add, "新建预设", modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary)
                }
            }

            if (customPresets.isEmpty()) {
                Text("暂无自定义预设，点击下方按钮添加。", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                    modifier = Modifier.padding(vertical = 8.dp))
            }

            customPresets.forEach { preset ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(preset.name, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                ) {
                                    Text(preset.category, fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                            }
                            if (preset.description.isNotEmpty()) {
                                Text(
                                    preset.description.take(60) + if (preset.description.length > 60) "…" else "",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        val isDefault = preset.id == defaultPresetId
                        IconButton(onClick = {
                            defaultPresetId = if (isDefault) "" else preset.id
                            saveDefaultPresetId(prefs, defaultPresetId)
                        }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Bookmark, if (isDefault) "取消默认" else "设为默认",
                                modifier = Modifier.size(18.dp),
                                tint = if (isDefault) Color(0xFFF59E0B)
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                        }
                        IconButton(onClick = { openEditDialog(preset) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Edit, "编辑", modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        }
                        IconButton(onClick = { deleteConfirmId = preset.id }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, "删除", modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            FilledTonalButton(
                onClick = { openEditDialog(null) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("添加自定义预设")
            }
        }
    }

    // Copy built-in presets — use AlertDialog with LazyColumn inside text
    if (showCopyBuiltIn) {
        AlertDialog(
            onDismissRequest = { showCopyBuiltIn = false },
            title = { Text("复制内置预设") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(builtInRolePresets) { builtin ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val newPreset = builtin.copy(
                                        id = "custom_${System.currentTimeMillis()}",
                                        isBuiltIn = false
                                    )
                                    customPresets = listOf(newPreset) + customPresets
                                    persistCustomPresets()
                                    showCopyBuiltIn = false
                                    Toast.makeText(context, "已复制「${builtin.name}」", Toast.LENGTH_SHORT).show()
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(builtin.name, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Text(builtin.description.take(40) + if (builtin.description.length > 40) "…" else "",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                                ) {
                                    Text("复制", fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCopyBuiltIn = false }) { Text("取消") }
            }
        )
    }

    // Delete confirmation — AlertDialog
    if (deleteConfirmId != null) {
        val toDelete = customPresets.find { it.id == deleteConfirmId }
        AlertDialog(
            onDismissRequest = { deleteConfirmId = null },
            title = { Text("删除预设") },
            text = { Text("确定要删除「${toDelete?.name ?: ""}」吗？") },
            confirmButton = {
                TextButton(onClick = {
                    customPresets = customPresets.filter { it.id != deleteConfirmId }
                    persistCustomPresets()
                    deleteConfirmId = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmId = null }) { Text("取消") }
            }
        )
    }

    // Import error — AlertDialog
    if (importError != null) {
        AlertDialog(
            onDismissRequest = { importError = null },
            title = { Text("导入失败") },
            text = { Text(importError!!) },
            confirmButton = {
                TextButton(onClick = { importError = null }) { Text("确定") }
            }
        )
    }

    // 全屏编辑 - 系统提示词
    if (showFullscreenSystemPrompt) {
        FullScreenEditDialog(
            title = "编辑系统提示词",
            initialText = editSystemPrompt,
            maxLength = 20000,
            placeholder = "完整的 system prompt，定义 AI 的角色、行为规则、输出格式...",
            onSave = { editSystemPrompt = it; showFullscreenSystemPrompt = false },
            onDismiss = { showFullscreenSystemPrompt = false }
        )
    }

    // 全屏编辑 - 开场白
    if (showFullscreenOpening) {
        FullScreenEditDialog(
            title = "编辑开场白",
            initialText = editOpenings.getOrElse(editOpeningIndex) { "" },
            maxLength = 20000,
            placeholder = "输入第 ${editOpeningIndex + 1} 条开场白",
            onSave = { newText ->
                editOpenings = editOpenings.toMutableList().also {
                    if (editOpeningIndex < it.size) it[editOpeningIndex] = newText
                }
                showFullscreenOpening = false
            },
            onDismiss = { showFullscreenOpening = false }
        )
    }

        } // Surface
    } // Dialog
}




// ═══════════════════════════════════════════════════
//  记忆系统弹窗
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemorySettingsDialog(
    prefs: SharedPreferences,
    appConfig: AppConfig,
    onConfigChange: (AppConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var enabled by remember { mutableStateOf(appConfig.memoryEnabled) }
    var autoCapture by remember { mutableStateOf(appConfig.memoryAutoCapture) }
    var items by remember { mutableStateOf(loadMemory(prefs)) }
    var newItem by remember { mutableStateOf("") }
    var bulkText by remember { mutableStateOf("") }

    fun persistFlags() {
        onConfigChange(appConfig.copy(memoryEnabled = enabled, memoryAutoCapture = autoCapture))
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Bookmark, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("记忆系统", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { persistFlags(); onDismiss() }) { Icon(Icons.Default.Close, "关闭") }
                }
                Divider()
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("启用记忆系统", fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Switch(checked = enabled, onCheckedChange = { enabled = it; persistFlags() })
                    }
                    Text("开启后，AI 可通过工具主动记住/回忆/忘记用户长期信息；也可在消息中用「记住…」手动添加。记忆会在对话时按需注入。",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    if (enabled) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("自动提炼记忆", fontSize = 14.sp)
                                Text("每轮对话后自动抽取值得长期记住的事实（会产生少量额外请求）", fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            }
                            Switch(checked = autoCapture, onCheckedChange = { autoCapture = it; persistFlags() })
                        }
                        Divider()
                        Text("记忆条目（${items.size}）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = newItem, onValueChange = { newItem = it },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("新增一条记忆…") })
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(onClick = {
                                if (newItem.isNotBlank()) { addMemory(prefs, newItem.trim()); newItem = ""; items = loadMemory(prefs) }
                            }) { Icon(Icons.Default.Add, "添加", modifier = Modifier.size(18.dp)) }
                        }
                        if (items.isEmpty()) {
                            Text("暂无记忆", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        } else {
                            items.forEach { item ->
                                Surface(shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Text(item.content, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { deleteMemory(prefs, item.id); items = loadMemory(prefs) },
                                            modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Close, "删除", modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
                                        }
                                    }
                                }
                            }
                        }
                        Divider()
                        Text("批量导入（每行一条，追加入库）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(value = bulkText, onValueChange = { bulkText = it },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                            placeholder = { Text("每行一条记忆…") })
                        FilledTonalButton(onClick = {
                            bulkText.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach { addMemory(prefs, it) }
                            bulkText = ""; items = loadMemory(prefs)
                        }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Save, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp)); Text("导入")
                        }
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════
//  使用教程弹窗
// ═══════════════════════════════════════════════════

@Composable
fun HelpDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("使用教程", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "关闭") }
                }
                Divider()
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {

                    HelpSection("基础使用", listOf(
                        "打开侧边栏（左上角菜单）可管理会话，支持搜索、置顶、批量删除",
                        "点击顶部栏的角色标签可快速切换预设（30个内置角色）",
                        "下方模型栏可搜索切换模型，支持跨提供商搜索",
                        "输入框左侧附件按钮可添加图片和文件，图片会以缩略图预览"
                    ))

                    HelpSection("图片与文件", listOf(
                        "支持的图片格式：jpg、png、gif、webp、bmp（最大5MB）",
                        "图片自动压缩后发送，视觉模型可识别图片内容",
                        "支持 Office 文件：docx、xlsx、pptx",
                        "文本文件自动识别编码（UTF-8/GBK等），不会乱码",
                        "点击附件栏的缩略图或文件名可预览内容",
                        "编辑消息后重新发送，附件不会丢失"
                    ))

                    HelpSection("角色预设", listOf(
                        "52个内置预设模板：默认、学习类、角色扮演、编程、写作、工具",
                        "每个预设模板包含：角色设定、输出要求、禁止事项等结构化字段",
                        "顶部栏显示当前预设名，点击可搜索切换",
                        "在 设置→角色预设 中可添加、编辑、删除自定义预设",
                        "复制内置预设后，可以自由修改所有字段"
                    ))

                    HelpSection("模型搜索", listOf(
                        "点击模型栏打开搜索窗口",
                        "右上角提供商栏可切换不同提供商",
                        "输入关键词可全局搜索所有提供商的模型",
                        "选中模型后自动切换当前提供商"
                    ))

                    HelpSection("记忆系统", listOf(
                        "在 设置→记忆系统 中开启",
                        "对话中发送包含「记住」「记忆」的消息，内容自动存入记忆",
                        "记忆内容在每次新对话时作为系统提示词注入",
                        "可在记忆设置中手动编辑或清空记忆内容"
                    ))

                    HelpSection("公式与代码", listOf(
                        "支持 LaTeX 公式渲染（双\$块级公式，单\$行内公式）",
                        "代码块支持深色/Monokai/浅色主题切换",
                        "表格支持全屏查看，字号可调整",
                        "在 设置→偏好设置→外观自定义 中调整字体、颜色等"
                    ))

                    HelpSection("搜索与网页", listOf(
                        "输入框旁的搜索开关开启后，会自动搜索相关网页",
                        "搜索结果以卡片形式展示，可展开查看",
                        "消息中的链接会自动抓取网页内容供 AI 参考"
                    ))

                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════
//  全屏编辑弹窗
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenEditDialog(
    title: String,
    initialText: String,
    maxLength: Int = Int.MAX_VALUE,
    placeholder: String = "",
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    val context = LocalContext.current

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 标题栏
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("取消", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                    TextButton(onClick = {
                        if (text.length > maxLength) {
                            Toast.makeText(context, "超出字数限制 ($maxLength)", Toast.LENGTH_SHORT).show()
                        } else {
                            onSave(text)
                        }
                    }) {
                        Text("保存", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
                Divider()
                // 文本编辑区
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= maxLength + 100) text = it },
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = if (placeholder.isNotEmpty()) {{ Text(placeholder) }} else null,
                    textStyle = LocalTextStyle.current.copy(fontSize = 15.sp, lineHeight = 22.sp),
                )
                // 底部字数统计
                Divider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        .navigationBarsPadding()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = "${text.length}/$maxLength",
                        fontSize = 12.sp,
                        color = if (text.length > maxLength) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HelpSection(title: String, items: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary)
        items.forEach { item ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Text("•", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier.width(16.dp))
                Text(item, fontSize = 13.sp, lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f))
            }
        }
    }
}

// ═══════════════════════════════════════════════════
//  会话设置弹窗
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionSettingsDialog(
    settings: SessionSettings,
    onSettingsChange: (SessionSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var ctxLimit by remember { mutableStateOf(settings.contextMessageLimit.toFloat()) }
    var temp by remember { mutableStateOf(settings.temperature) }
    var topP by remember { mutableStateOf(settings.topP) }
    var maxTok by remember { mutableStateOf(settings.maxTokens.toFloat()) }
    var stream by remember { mutableStateOf(settings.streamOutput) }
    var autoReplies by remember { mutableStateOf(settings.autoGenerateReplies) }
    var agentSearch by remember { mutableStateOf(settings.agentSearchEnabled) }
    var agentMaxRounds by remember { mutableStateOf(settings.agentSearchMaxRounds.toFloat()) }
    var agentMode by remember { mutableStateOf(settings.agentModeEnabled) }
    var appControl by remember { mutableStateOf(settings.agentAppControlEnabled) }
    var approvalPolicy by remember { mutableStateOf(settings.agentApprovalPolicy) }
    var incTime by remember { mutableStateOf(settings.includeSystemTime) }
    var userAv by remember { mutableStateOf(settings.userAvatarPath) }
    var aiAv by remember { mutableStateOf(settings.aiAvatarPath) }
    var bgPath by remember { mutableStateOf(settings.chatBackgroundPath) }
    val context = LocalContext.current

    val userAvatarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val path = copyImageToInternal(context, uri, "user_avatar.png")
            if (path.isNotEmpty()) userAv = path
        }
    }
    val aiAvatarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val path = copyImageToInternal(context, uri, "ai_avatar.png")
            if (path.isNotEmpty()) aiAv = path
        }
    }
    val bgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val path = copyImageToInternal(context, uri, "chat_bg.png")
            if (path.isNotEmpty()) bgPath = path
        }
    }

    fun applySettings() {
        onSettingsChange(SessionSettings(
            contextMessageLimit = ctxLimit.toInt(),
            temperature = temp,
            topP = topP,
            maxTokens = maxTok.toInt(),
            streamOutput = stream,
            autoGenerateReplies = autoReplies,
            agentSearchEnabled = agentSearch,
            agentSearchMaxRounds = agentMaxRounds.toInt(),
            agentModeEnabled = agentMode,
            agentAppControlEnabled = appControl,
            agentApprovalPolicy = approvalPolicy,
            includeSystemTime = incTime,
            userAvatarPath = userAv,
            aiAvatarPath = aiAv,
            chatBackgroundPath = bgPath
        ))
    }

    Dialog(onDismissRequest = {
        applySettings()
        onDismiss()
    }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(top = 48.dp),
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Tune, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("会话设置", fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f))
                    IconButton(onClick = { applySettings(); onDismiss() }) {
                        Icon(Icons.Default.Close, "关闭")
                    }
                }
                Divider()
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 上下文消息数量
                    SettingSliderWithInput("上下文消息数 (0=无限制)",
                        value = ctxLimit.toInt().toString(),
                        onValueChange = { ctxLimit = it.toFloat().coerceIn(0f, 1000f) },
                        sliderValue = ctxLimit,
                        onSliderChange = { ctxLimit = it },
                        valueRange = 0f..1000f, steps = 99)
                    // 温度
                    SettingSliderWithInput("温度 (Temperature)",
                        value = String.format("%.2f", temp),
                        onValueChange = { temp = it.toFloatOrNull()?.coerceIn(0f, 2f) ?: temp },
                        sliderValue = temp,
                        onSliderChange = { temp = String.format("%.2f", it).toFloat() },
                        valueRange = 0f..2f, steps = 19)
                    // Top P
                    SettingSliderWithInput("Top P",
                        value = String.format("%.2f", topP),
                        onValueChange = { topP = it.toFloatOrNull()?.coerceIn(0f, 1f) ?: topP },
                        sliderValue = topP,
                        onSliderChange = { topP = String.format("%.2f", it).toFloat() },
                        valueRange = 0f..1f, steps = 9)
                    // 最大输出 token
                    SettingSliderWithInput("最大输出 Token",
                        value = maxTok.toInt().toString(),
                        onValueChange = { maxTok = it.toFloatOrNull()?.coerceIn(256f, 128000f) ?: maxTok },
                        sliderValue = maxTok,
                        onSliderChange = { maxTok = it },
                        valueRange = 256f..128000f, steps = 99)
                    // 流式输出
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()) {
                        Text("流式输出", fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Switch(checked = stream, onCheckedChange = { stream = it })
                    }
                    // 自动生成回复选项
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("自动生成回复选项", fontSize = 14.sp)
                            Text("AI 回答后自动生成 3 个回复建议", fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        }
                        Switch(checked = autoReplies, onCheckedChange = { autoReplies = it })
                    }
                    // 插入当前时间
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("插入当前时间", fontSize = 14.sp)
                            Text("发送消息时自动附带当前时间信息", fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        }
                        Switch(checked = incTime, onCheckedChange = { incTime = it })
                    }
                    Divider()
                    // Agent 能力
                    Text("Agent 能力", fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    // Agent 引擎（原生工具循环：搜索/读网页/计算/读文档 + 应用控制）
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Agent 引擎", fontSize = 14.sp)
                            Text("AI 自主调用工具：联网搜索、读网页、计算、读文档", fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        }
                        Switch(checked = agentMode, onCheckedChange = { agentMode = it })
                    }
                    if (agentMode) {
                        SettingSliderWithInput("最大工具轮数",
                            value = agentMaxRounds.toInt().toString(),
                            onValueChange = { agentMaxRounds = it.toFloatOrNull()?.coerceIn(1f, 20f) ?: agentMaxRounds },
                            sliderValue = agentMaxRounds,
                            onSliderChange = { agentMaxRounds = it },
                            valueRange = 1f..20f, steps = 18)
                        Row(verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("应用控制工具", fontSize = 14.sp)
                                Text("允许 AI 增改预设、切换主题/模型、调整会话参数", fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                            }
                            Switch(checked = appControl, onCheckedChange = { appControl = it })
                        }
                        Text("操作审批", fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()) {
                            listOf("auto" to "全自动", "dangerous" to "危险确认", "all" to "全部确认").forEach { (key, label) ->
                                val selected = approvalPolicy == key
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier.weight(1f).clickable { approvalPolicy = key }
                                ) {
                                    Text(label, fontSize = 12.sp, textAlign = TextAlign.Center,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                                }
                            }
                        }
                        Text("危险确认：写入/删除类操作需你确认；搜索/计算/切主题等可逆操作自动执行", fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f))
                    }
                    Divider()
                    Text("头像与背景", fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    // 头像设置
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        AvatarPicker("用户头像", userAv) { userAvatarLauncher.launch("image/*") }
                        AvatarPicker("AI 头像", aiAv) { aiAvatarLauncher.launch("image/*") }
                    }
                    // 背景图片
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth().clickable { bgLauncher.launch("image/*") }
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, null, modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("聊天背景图片", fontSize = 14.sp, modifier = Modifier.weight(1f))
                            if (bgPath.isNotEmpty()) {
                                Text("已设置", fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Default.Clear, "清除", modifier = Modifier.size(16.dp)
                                    .clickable { bgPath = "" },
                                    tint = MaterialTheme.colorScheme.error)
                            } else {
                                Text("点击设置", fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingSliderWithInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    sliderValue: Float,
    onSliderChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int
) {
    Column {
        Text(label, fontSize = 14.sp)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Slider(
                value = sliderValue,
                onValueChange = { onSliderChange(it); onValueChange(it.toString()) },
                valueRange = valueRange,
                steps = steps,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.width(72.dp)
            ) {
                TextField(
                    value = value,
                    onValueChange = { onValueChange(it) },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    ),
                    colors = TextFieldDefaults.textFieldColors(
                        containerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.height(48.dp)
                )
            }
        }
    }
}

@Composable
private fun AvatarPicker(label: String, path: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier.size(56.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            val bmp = remember(path) {
                if (path.isNotEmpty()) try { BitmapFactory.decodeFile(path) } catch (_: Exception) { null }
                else null
            }
            if (bmp != null) {
                Image(bitmap = bmp.asImageBitmap(), contentDescription = label,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Default.Person, null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
            }
        }
    }
}

// ═══════════════════════════════════════════════════
//  日志查看弹窗
// ═══════════════════════════════════════════════════

@Composable
fun LogViewerDialog(
    prefs: SharedPreferences,
    onDismiss: () -> Unit
) {
    var logs by remember { mutableStateOf(LogStore.logs) }
    var selectedLevel by remember { mutableStateOf<String?>(null) }
    var selectedEntry by remember { mutableStateOf<LogEntry?>(null) }
    // 每次进入组合时刷新日志
    LaunchedEffect(Unit) { logs = LogStore.logs }

    val filteredLogs = if (selectedLevel == null) logs else logs.filter { it.level == selectedLevel }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(top = 48.dp),
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 标题栏
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("日志", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    Text("${filteredLogs.size}/${logs.size} 条", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        modifier = Modifier.weight(1f))
                    Text("清空", fontSize = 13.sp, color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.clickable {
                            LogStore.clear(prefs)
                            logs = emptyList()
                        })
                    Spacer(Modifier.width(12.dp))
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "关闭") }
                }
                // 筛选标签
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(null to "全部", "ERROR" to "错误", "WARN" to "警告", "INFO" to "信息").forEach { (level, label) ->
                        val isSelected = selectedLevel == level
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.clickable { selectedLevel = level }
                        ) {
                            Text(label, fontSize = 12.sp,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Divider()
                // 日志列表
                if (filteredLogs.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("暂无日志", fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        items(filteredLogs.reversed()) { entry ->
                            val levelColor = when (entry.level) {
                                "ERROR" -> MaterialTheme.colorScheme.error
                                "WARN" -> Color(0xFFFF9800)
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                    .clickable { selectedEntry = entry }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(shape = RoundedCornerShape(4.dp), color = levelColor.copy(alpha = 0.15f)) {
                                            Text(entry.level, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                                color = levelColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(entry.tag, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                                        Spacer(Modifier.weight(1f))
                                        Text(java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                                            .format(java.util.Date(entry.timestamp)),
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                                    }
                                    if (entry.request.isNotEmpty()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text("📤 ${entry.request}", fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (entry.response.isNotEmpty()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text("📥 ${entry.response}", fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                            maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (entry.error.isNotEmpty()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text("❌ ${entry.error}", fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                            maxLines = 5, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 日志详情弹窗
    if (selectedEntry != null) {
        val entry = selectedEntry!!
        Dialog(onDismissRequest = { selectedEntry = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier.fillMaxSize().padding(top = 48.dp),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val levelColor = when (entry.level) {
                            "ERROR" -> MaterialTheme.colorScheme.error
                            "WARN" -> Color(0xFFFF9800)
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Surface(shape = RoundedCornerShape(4.dp), color = levelColor.copy(alpha = 0.15f)) {
                            Text(entry.level, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                color = levelColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(entry.tag, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f))
                        Text(java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
                            .format(java.util.Date(entry.timestamp)),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = { selectedEntry = null }) { Icon(Icons.Default.Close, "关闭") }
                    }
                    Divider()
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (entry.request.isNotEmpty()) {
                            DetailSection("📤 请求", entry.request, MaterialTheme.colorScheme.primary)
                        }
                        if (entry.response.isNotEmpty()) {
                            DetailSection("📥 响应", entry.response, MaterialTheme.colorScheme.tertiary)
                        }
                        if (entry.error.isNotEmpty()) {
                            DetailSection("❌ 错误", entry.error, MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailSection(title: String, content: String, color: Color) {
    Column {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = color)
        Spacer(Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(content, fontSize = 12.sp, lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                modifier = Modifier.padding(12.dp))
        }
    }
}
