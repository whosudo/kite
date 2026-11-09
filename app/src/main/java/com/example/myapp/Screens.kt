package com.example.myapp

import com.example.myapp.agent.AgentEngine
import com.example.myapp.agent.AgentEvent
import com.example.myapp.agent.AgentStepData
import com.example.myapp.agent.ApprovalPolicy
import com.example.myapp.agent.RiskLevel
import com.example.myapp.agent.Tool
import com.example.myapp.agent.ToolContext
import com.example.myapp.agent.ToolRegistry
import com.example.myapp.data.PrefsKeys
import com.example.myapp.data.PrefsMemoryRepository
import com.example.myapp.data.PrefsPresetRepository
import com.example.myapp.util.readFileContent
import com.example.myapp.util.sanitizeFileName
import com.example.myapp.ui.chat.AgentSearchResultCard
import com.example.myapp.ui.chat.AgentStepCard
import com.example.myapp.ui.chat.FilePreviewDialog
import com.example.myapp.ui.chat.InputBar
import com.example.myapp.ui.chat.LinkContentCard
import com.example.myapp.ui.chat.MessageBubble
import com.example.myapp.ui.chat.SearchResultsCard
import com.example.myapp.ui.chat.SessionSidebar
import com.example.myapp.ui.chat.UrlViewerDialog
import com.example.myapp.ui.markdown.CodeBlockView
import com.example.myapp.ui.markdown.InlineMarkdownCell
import com.example.myapp.ui.markdown.MarkdownBlock
import com.example.myapp.ui.markdown.MarkdownTable
import com.example.myapp.ui.markdown.MarkdownText
import com.example.myapp.ui.markdown.CodeBlock
import com.example.myapp.ui.markdown.hasCodeBlock
import com.example.myapp.ui.markdown.markwonSetText
import com.example.myapp.ui.markdown.parseMarkdownBlocks
import com.example.myapp.ui.markdown.normalizeLatexDelimiters
import com.example.myapp.ui.settings.AppearanceSettingsDialog
import com.example.myapp.ui.settings.FullScreenEditDialog
import com.example.myapp.ui.settings.HelpDialog
import com.example.myapp.ui.settings.MemorySettingsDialog
import com.example.myapp.ui.settings.ModelSearchDialog
import com.example.myapp.ui.settings.SettingsHubDialog
import com.example.myapp.ui.settings.LogViewerDialog
import com.example.myapp.ui.settings.SessionSettingsDialog
import com.example.myapp.ui.settings.RolePresetManagerDialog
import com.example.myapp.ui.settings.RolePresetSelectorDialog
import com.example.myapp.ui.settings.SearchSettingsDialog
import com.example.myapp.ui.settings.SettingsDrawer
import com.example.myapp.ui.settings.WebFetchSettingsDialog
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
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

internal fun copyImageToInternal(context: android.content.Context, uri: Uri, filename: String): String {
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

internal fun formatFileSize(bytes: Long): String = when {
    bytes < 1024 -> "${bytes}B"
    bytes < 1024 * 1024 -> "${bytes / 1024}KB"
    else -> String.format("%.1fMB", bytes / (1024.0 * 1024.0))
}

internal fun fileTypeEmoji(ext: String): String = when (ext.lowercase()) {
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

    // 角色预设的读写入口。收口成一个实例，既避免每处各建一个，
    // 也让"读预设"在调用点看起来是查询而不是碰 Android 存储。
    val presets = remember(prefs) { PrefsPresetRepository(prefs) }

    // 长期记忆的读写入口，理由同上
    val memory = remember(prefs) { PrefsMemoryRepository(prefs) }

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
    // 预设修订号：只用来让侧边栏的 presetId→名称映射失效，不作为业务状态
    var presetsRevision by remember { mutableStateOf(0) }
    var pendingEditPresetId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteSessionId by remember { mutableStateOf<String?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var autoScroll by remember { mutableStateOf(prefs.getBoolean(PrefsKeys.AUTO_SCROLL, true)) }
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
    //
    // 解析顺序必须是 find(activeSessionId) → firstOrNull()，**与 sendMessage 里完全一致**。
    // 曾经这里在组合期用 `.also { sessions.add(it) }` 兜底新建会话，既违反 Compose
    // 「组合期不做副作用」的约定，又没把 activeSessionId 同步成新会话的 id，
    // 于是 UI 绑定的实例与发送路径 `sessions.find { it.id == activeSessionId }` 命中的实例分叉：
    // 消息写进了落盘的那份，界面读的那份不更新，用户看到「回复凭空消失，重启 App 才出现」。
    //（2026-11-09 无头模拟器实测复现，对照组见 AuditVerificationTest.newP1_…）
    val resolvedSession = sessions.find { it.id == activeSessionId } ?: sessions.firstOrNull()

    // 删光会话 / activeSessionId 失效时的兜底：**在 effect 里建会话并同步 id**，
    // 绝不在组合期改状态。建好后 activeSessionId 立刻指向它，
    // sendMessage 的 find 才能命中同一个实例（否则发送静默 return）。
    LaunchedEffect(resolvedSession == null) {
        if (resolvedSession == null) {
            val ds = loadDefaultSessionSettings(prefs)
            val fresh = ChatSession(
                id = generateId(), title = "新对话",
                temperature = ds.temperature, maxTokens = ds.maxTokens,
                sessionSettings = ds
            )
            sessions.add(fresh)
            activeSessionId = fresh.id
            vm.saveAll()
        }
    }

    // UI 侧统一用这个非空引用：正常情况下就是 resolvedSession；
    // 兜底会话建好前的那一帧用一个稳定的空占位对象，避免 40 多处调用点改可空。
    // 占位对象**不加入 sessions**，因此它的任何修改都不会被落盘，effect 跑完即被真实会话替换。
    val activeSession = resolvedSession ?: remember {
        ChatSession(id = "", title = "新对话")
    }

    // 非 Agent 流式路径的回调由 OkHttp 读循环在 Dispatchers.IO 上触发
    //（streamChat 整体包在 withContext(Dispatchers.IO) 里），而回调里要写的是 Compose 状态。
    // 统一用主线程 Handler 转一下：Agent 路径的每个事件分支都用 withContext(Main) 包了，
    // 只有这条非 Agent 路径漏了——违反 Compose 线程模型，
    // 可能出现 UI 不刷新或组合期并发读写 SnapshotStateList 的诡异问题。
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }

    val displayTarget = resolveSendTarget(providers, providerIndex, modelIndex)
    val displayProvider = displayTarget.provider
    val displayModelRaw = displayTarget.model
    val displayModel = displayProvider.metaOf(displayModelRaw).title(displayModelRaw)

    // ── 持久化（委托给 ViewModel + PrefsRepository）──

    fun saveAll() = vm.saveAll()
    // ── 配置类状态的统一入口：改内存态 + 立即落盘 ──
    // 调用方只管传新值，不再需要各自记得"配对 saveXxx"；漏配的后果是重启后静默丢失。
    fun updateSearchConfig(new: SearchConfig) {
        searchConfig = new
        saveSearchConfig(prefs, new)
    }

    fun updateWebFetchConfig(new: WebFetchConfig) {
        webFetchConfig = new
        saveWebFetchConfig(prefs, new)
    }

    // ── 发消息（用 sessionId 查找，避免协程捕获旧引用）──

    fun stopStreaming() = vm.stopStreaming()

    fun sendMessage() {
        if (isStreaming) {
            stopStreaming()
            return
        }

        val textInput = input.trim()
        if (textInput.isEmpty() && attachedFiles.isEmpty()) return

        // 构建附件数据（纯逻辑已抽到 OutboundMessage.kt，可 JVM 单测）
        val payload = buildOutboundPayload(attachedFiles, textInput)
        val msgAttachments = payload.attachments
        val textForApi = payload.textForApi

        val freshProviders = loadProviders(prefs)
        val target = resolveSendTarget(freshProviders, loadSelectedProviderIndex(prefs), loadSelectedModelIndex(prefs))
        val prov = target.provider
        val model = target.model

        validateSendTarget(prov, model)?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            return
        }
        // 提前告知：模型被登记为「不支持图片」时本条图片不会发出（能力未登记则一律放行，不误伤）
        val pendingMeta = prov.metaOf(model)
        if (shouldWarnVisionStripped(attachedFiles, pendingMeta)) {
            Toast.makeText(context, "当前模型未标注支持图片，本条消息的图片将不会发送", Toast.LENGTH_LONG).show()
        }

        val sessionId = activeSessionId
        // 与 UI 侧的 activeSession 解析顺序保持一致：find(activeSessionId) → firstOrNull()。
        // 曾经这里是 `?: return`，删光会话后 activeSessionId 指向一个不在列表里的 id，
        // 用户输入并点发送后**什么都不会发生**（无气泡、无报错、输入框内容保留）。
        val session = sessions.find { it.id == sessionId } ?: sessions.firstOrNull() ?: return
        if (session.id != sessionId) {
            // activeSessionId 失效：纠正成真正要写入的会话，避免下次又找不到
            activeSessionId = session.id
        }

        followupQuestionsMap = emptyMap()

        session.messages.add(ChatMessage(role = "user", content = textInput, attachments = msgAttachments))
        session.messages.add(ChatMessage(role = "assistant", content = ""))
        session.updatedAt = System.currentTimeMillis()
        autoTitleFor(textInput, session.messages.size, session.title)?.let { session.title = it }
        input = ""
        attachedFiles = emptyList()
        isStreaming = true
        saveAll()

        // 记忆系统：关键词触发，写入结构化记忆库（去重）
        if (appConfig.memoryEnabled) {
            extractMemoryCommand(textInput)?.let { addMemory(prefs, it) }
        }

        val memBlock = if (appConfig.memoryEnabled) buildMemoryPrompt(prefs) else ""
        val systemPrompt = assembleSystemPrompt(
            presetPrompt = presets.byId(session.presetId)?.buildSystemPrompt() ?: "",
            includeSystemTime = session.includeSystemTime,
            memoryBlock = memBlock
        )
        val ss = session.sessionSettings
        val temperature = ss.temperature
        val thinkingMode = session.thinkingMode
        val maxTokens = ss.maxTokens
        val topP = ss.topP
        val contextLimit = ss.contextMessageLimit
        val currentSearchConfig = searchConfig
        val currentWebFetchConfig = webFetchConfig

        streamingJob = vm.launchStreaming {
            var wasCancelled = false
            try {
                var userMessageContent = textForApi

                if (currentSearchConfig.enabled) {
                    val results = searchWeb(textInput, currentSearchConfig)
                    val searchCtx = buildSearchContext(results, textForApi)
                    if (searchCtx != null) {
                        userMessageContent = searchCtx.apiContent
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            session.messages.add(
                                session.messages.lastIndex,
                                ChatMessage(role = "search", content = searchCtx.displayMessage)
                            )
                        }
                    }
                }

                val urls = extractUrls(textInput)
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
                    val linkCtx = buildFetchedLinkContext(fetchedLinks, userMessageContent)
                    if (linkCtx != null) {
                        userMessageContent = linkCtx.apiContent
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            session.messages.add(
                                session.messages.lastIndex,
                                ChatMessage(role = "link", content = linkCtx.displayMessage)
                            )
                        }
                    }
                }

                if (currentWebFetchConfig.enabled && currentWebFetchConfig.rules.isNotEmpty()) {
                    val matched = matchWebFetchRules(currentWebFetchConfig.rules, textInput)
                    val allUrls = matched.urls
                    if (matched.rules.isNotEmpty() && allUrls.isNotEmpty()) {
                        val triggerLabel = matched.rules.first().trigger
                        val statusMsg = "🌐 检测到触发词「$triggerLabel」，正在抓取 ${allUrls.size} 个网页..."
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            session.messages.add(
                                session.messages.lastIndex,
                                ChatMessage(role = "status", content = statusMsg)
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
                        val ruleCtx = buildFetchedLinkContext(fetchedContent, userMessageContent)
                        if (ruleCtx != null) {
                            userMessageContent = ruleCtx.apiContent
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                session.messages.add(
                                    session.messages.lastIndex,
                                    ChatMessage(role = "link", content = ruleCtx.displayMessage)
                                )
                            }
                        }
                        val errorMsg = buildFetchErrorStatus(ruleErrors)
                        if (errorMsg != null) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                session.messages.add(
                                    session.messages.lastIndex,
                                    ChatMessage(role = "status", content = errorMsg)
                                )
                            }
                        }
                    }
                }

                // 装配出站消息（纯逻辑已抽到 OutboundMessages.kt，可 JVM 单测）
                val outbound = buildOutboundMessages(
                    allMessages = session.messages,
                    userContent = userMessageContent,
                    contextLimit = contextLimit,
                    modelMeta = prov.metaOf(model)
                )
                val visionBlocked = outbound.visionStripped
                val outboundMessages = outbound.messages
                if (visionBlocked) {
                    LogStore.add(LogEntry(level = "WARN", tag = "sendMessage",
                        request = "模型 $model 未标注支持图片，已剔除图片附件"), prefs)
                }

                // Agent 引擎：手动联网搜索关闭且会话启用 Agent 模式时，走原生 function-calling 多轮循环。
                // 三种协议都已支持工具调用（工具定义与 tool_use / function_call 的映射在 ApiProtocols.kt），
                // 因此这里不再按协议降级。
                val useAgent = shouldUseAgent(ss.agentModeEnabled, currentSearchConfig.enabled)

                if (useAgent) {
                    LogStore.add(LogEntry(level = "INFO", tag = "sendMessage", request = "使用 Agent 引擎 (appControl=${ss.agentAppControlEnabled}, policy=${ss.agentApprovalPolicy})"), prefs)
                    val stepMsgIds = HashMap<String, String>()
                    val onEvent: suspend (AgentEvent) -> Unit = { ev ->
                        when (ev) {
                            is AgentEvent.Delta -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                val s = sessions.find { it.id == sessionId }
                                val last = s?.messages?.lastOrNull()
                                if (s != null && last != null && shouldAppendStreamChunk(last)) {
                                    s.messages[s.messages.lastIndex] = last.appendStreamChunk(ev.content, ev.reasoning)
                                    if (shouldStartThinkingTimer(thinkingStartTime, ev.reasoning)) {
                                        thinkingStartTime = System.currentTimeMillis()
                                    }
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
                                if (s != null && last != null && shouldFillFailedBubble(last)) {
                                    s.messages[s.messages.lastIndex] = last.copy(content = "⚠️ ${ev.message}")
                                }
                            }
                            is AgentEvent.RoundStarted -> if (ev.round > 1) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                // 新一轮开始意味着上一轮以工具调用结束，其正文只是「前言」。
                                // 清空已累积正文，保证最终气泡只保留最后一轮（无工具调用）的干净 Markdown 回答。
                                val s = sessions.find { it.id == sessionId }
                                val last = s?.messages?.lastOrNull()
                                if (s != null && last != null && shouldClearBodyOnNewRound(ev.round, last)) {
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
                            prefs = prefs, store = vm, sessionId = sessionId,
                            searchConfig = currentSearchConfig,
                            getAppConfig = { appConfig },
                            applyAppConfig = { newCfg -> onAppConfigChange(newCfg) }
                        )
                        val engine = AgentEngine(
                            provider = prov, model = model,
                            tools = ToolRegistry.buildTools(ss.agentAppControlEnabled, appConfig.memoryEnabled),
                            ctx = toolCtx,
                            approvalPolicy = ApprovalPolicy.fromKey(ss.agentApprovalPolicy),
                            maxRounds = ss.agentSearchMaxRounds,
                            prefs = prefs
                        )
                        val engineResult = engine.run(
                            systemPrompt = systemPrompt, history = outboundMessages,
                            temperature = temperature, topP = topP, maxTokens = prov.clampMaxTokens(model, maxTokens),
                            thinkingMode = thinkingMode,
                            onEvent = onEvent, confirm = confirm
                        )
                        if (engineResult.error.isEmpty()) {
                            val s = sessions.find { it.id == sessionId }
                            val last = s?.messages?.lastOrNull()
                            if (s != null && last != null && last.role == "assistant") {
                                val stats = resolveTokenStats(
                                    total = engineResult.totalTokens,
                                    prompt = engineResult.promptTokens,
                                    completion = engineResult.completionTokens
                                )
                                s.messages[s.messages.lastIndex] = last.copy(
                                    promptTokens = stats.prompt,
                                    completionTokens = stats.completion,
                                    totalTokens = stats.total,
                                    tokensEstimated = !stats.hasReal,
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
                        if (s != null && last != null && shouldFillFailedBubble(last)) {
                            s.messages[s.messages.lastIndex] = last.copy(content = "⚠️ Agent 错误: ${e.message}")
                        }
                    }
                } else {
                // 「流式输出」开关（SessionSettings.streamOutput）真正生效：
                // 关闭时不在每个 chunk 到达时往气泡里追加，而是攒到流结束一次性写入，
                // 用户看到的效果就是「回答一次性出现」。
                // 曾经这个字段完全是死的：UI 能存、能导出、能导入，发送路径却从不读它，
                // 关掉开关后回答照样逐字流出（2026-11-09 审核，见 docs/bug-audit-2026-11-09.md）。
                val streamToUi = ss.streamOutput
                val pendingContent = StringBuilder()
                val pendingReasoning = StringBuilder()
                val streamResult = streamChatWithRotation(
                    provider = prov,
                    model = model,
                    messages = outboundMessages,
                    systemPrompt = systemPrompt,
                    temperature = temperature,
                    topP = topP,
                    thinkingMode = thinkingMode,
                    maxTokens = prov.clampMaxTokens(model, maxTokens),
                    onChunk = { content, reasoning ->
                        if (!streamToUi) {
                            // 非流式：先攒着，流结束后一次性写入（见下方的 flush）
                            pendingContent.append(content)
                            pendingReasoning.append(reasoning)
                            // 思考计时仍要更新，否则界面上看不到「正在思考」
                            if (shouldStartThinkingTimer(thinkingStartTime, reasoning)) {
                                mainHandler.post { thinkingStartTime = System.currentTimeMillis() }
                            }
                        } else {
                            // 切回主线程再写 Compose 状态（本回调在 Dispatchers.IO 上触发）
                            mainHandler.post {
                                val s = sessions.find { it.id == sessionId } ?: return@post
                                val last = s.messages.lastOrNull()
                                if (last != null && shouldAppendStreamChunk(last)) {
                                    s.messages[s.messages.lastIndex] = last.appendStreamChunk(content, reasoning)
                                }
                                if (shouldStartThinkingTimer(thinkingStartTime, reasoning)) {
                                    thinkingStartTime = System.currentTimeMillis()
                                }
                                vm.saveAllDebounced()
                            }
                        }
                    },
                    onError = { error ->
                        mainHandler.post {
                            val s = sessions.find { it.id == sessionId }
                            if (s != null) {
                                val last = s.messages.lastOrNull()
                                if (last != null && shouldFillFailedBubble(last)) {
                                    s.messages[s.messages.lastIndex] = last.copy(content = "⚠️ $error")
                                }
                            }
                            isStreaming = false
                            streamingJob = null
                            saveAll()
                        }
                    },
                    prefs = prefs
                )
                // 非流式模式：把攒下来的正文一次性写入。
                // 必须放在这里而不是 onChunk 里，且正常结束与被取消都要走——否则内容白丢。
                if (!streamToUi && pendingContent.isNotEmpty()) {
                    val s = sessions.find { it.id == sessionId }
                    val last = s?.messages?.lastOrNull()
                    if (s != null && last != null && shouldAppendStreamChunk(last)) {
                        s.messages[s.messages.lastIndex] = last.appendStreamChunk(
                            pendingContent.toString(), pendingReasoning.toString()
                        )
                    }
                }
                // 写入 token 用量与停止原因到最终 AI 消息（服务端无 usage 时估算兜底）
                if (streamResult.error.isEmpty()) {
                    val s = sessions.find { it.id == sessionId }
                    val last = s?.messages?.lastOrNull()
                    if (s != null && last != null && last.role == "assistant") {
                        val stats = resolveTokenStats(
                            total = streamResult.totalTokens,
                            prompt = streamResult.promptTokens,
                            completion = streamResult.completionTokens,
                            promptEst = estimatePromptTokens(systemPrompt, outboundMessages),
                            completionEst = estimateCompletionTokens(last)
                        )
                        s.messages[s.messages.lastIndex] = last.copy(
                            promptTokens = stats.prompt,
                            completionTokens = stats.completion,
                            totalTokens = stats.total,
                            tokensEstimated = !stats.hasReal,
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
                val last = currentS?.messages?.lastOrNull()
                val partialAnswer = last != null && last.role == "assistant" &&
                    last.content.isNotBlank() && !last.content.endsWith(STREAM_INTERRUPTED_MARK)
                if (currentS != null && last != null && shouldRemoveTrailingEmptyAssistant(last)) {
                    // 一点内容都没生成：直接抹掉占位气泡（不留下一个空气泡）
                    currentS.messages.removeAt(currentS.messages.lastIndex)
                } else if (currentS != null && last != null && partialAnswer) {
                    // 已经生成了一部分：明确告知“不完整”，不要让用户以为回答本来就这么短。
                    // 曾经这里什么都不做，回答静默截断在当前位置（2026-11-09 审核发现）。
                    val mark = if (vm.lastStopWasUser) "\n\n⏹ 已停止生成" else "\n\n⏹ 已中断"
                    currentS.messages[currentS.messages.lastIndex] = last.copy(content = last.content + mark)
                }
            }

            saveAll()

            val currentS = sessions.find { it.id == sessionId }
            val shouldGenerateFollowup = currentS != null && shouldGenerateFollowup(
                currentS.followupQuestions,
                currentS.sessionSettings.autoGenerateReplies
            )
            if (!wasCancelled && currentS != null && shouldGenerateFollowup) {
                val lastAi = currentS.messages.lastOrNull { it.role == "assistant" }
                if (lastAi != null && lastAi.content.isNotBlank()) {
                    val questions = generateQuestions(
                        baseUrl = prov.baseUrl,
                        apiKey = prov.pickKey(),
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
                if (shouldAutoTitle(userMsgs.size, aiMsgs.size)) {
                    val generated = generateTitle(
                        baseUrl = prov.baseUrl,
                        apiKey = prov.pickKey(),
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
            if (!wasCancelled && currentS != null) {
                val lastUser = currentS.messages.lastOrNull { it.role == "user" }?.content ?: ""
                val lastAi = currentS.messages.lastOrNull { it.role == "assistant" }?.content ?: ""
                if (shouldCaptureMemory(appConfig.memoryEnabled, appConfig.memoryAutoCapture, lastUser, lastAi)) {
                    scope.launch {
                        try {
                            val existing = loadMemory(prefs).joinToString("；") { it.content }
                            val sys = "你是记忆提炼器。从对话中找出【值得长期记住的用户事实】（偏好、身份、目标、长期项目、稳定习惯等），忽略一次性/临时信息。" +
                                "只输出 JSON 字符串数组，如 [\"喜欢简洁回答\"]；没有则输出 []。每条不超过 40 字，不要与已知记忆重复。"
                            val usr = "已知记忆：${existing.ifBlank { "（无）" }}\n\n【用户】$lastUser\n【AI】${lastAi.take(1500)}\n\n提炼："
                            val raw = chatOnce(prov.baseUrl, prov.pickKey(), model, sys, usr, 0.2f, 300)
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
        val session = activeSession
        val lastAi = session.messages.lastOrNull { it.role == "assistant" } ?: return
        val lastAiIndex = session.messages.indexOf(lastAi)
        if (lastAiIndex < 0) return
        // 找到该 AI 消息之前的用户消息
        val userMsg = session.messages.getOrNull(lastAiIndex - 1)
        if (userMsg == null || userMsg.role != "user") return

        isStreaming = true
        val sessionId = session.id

        streamingJob = vm.launchStreaming {
            try {
                // 与发送路径共用同一条兜底链（resolveSendTarget）。
                // 差别仅在不弹提示：重新生成失败时静默放弃，不打断用户。
                val target = resolveSendTarget(providers, providerIndex, modelIndex)
                val prov = target.provider
                val model = target.model
                if (model.isEmpty() || !prov.hasAnyKey()) return@launchStreaming

                val memBlock = if (appConfig.memoryEnabled) buildMemoryPrompt(prefs) else ""
                val systemPrompt = assembleSystemPrompt(
                    presetPrompt = presets.byId(session.presetId)?.buildSystemPrompt() ?: "",
                    includeSystemTime = session.includeSystemTime,
                    memoryBlock = memBlock
                )

                val messagesToSend = buildRegenerateMessages(session.messages, lastAiIndex)
                    ?: return@launchStreaming

                val ss = session.sessionSettings
                streamChatWithRotation(
                    provider = prov, model = model,
                    messages = messagesToSend, systemPrompt = systemPrompt,
                    temperature = ss.temperature, topP = ss.topP,
                    thinkingMode = session.thinkingMode,
                    maxTokens = prov.clampMaxTokens(model, ss.maxTokens),
                    onChunk = { content, reasoning ->
                        val s = sessions.find { it.id == sessionId } ?: return@streamChatWithRotation
                        val last = s.messages.lastOrNull()
                        if (last != null && shouldAppendStreamChunk(last)) {
                            s.messages[s.messages.lastIndex] = last.appendStreamChunk(content, reasoning)
                        }
                    },
                    onError = { error ->
                        val s = sessions.find { it.id == sessionId }
                        if (s != null) {
                            val last = s.messages.lastOrNull()
                            if (last != null && shouldFillFailedBubble(last)) {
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
                if (last != null && shouldPushAlternative(last)) {
                    s.messages[s.messages.lastIndex] = last.pushAlternative(clearContent = false)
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

    LaunchedEffect(activeSession.id) {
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
                    val target = activeSession.messages.lastIndex
                    // 流式期间用瞬时滚动：animateScrollToItem 每帧都在追一个移动的目标，
                    // 会持续排队动画，体感是「文字出来了但视图还在慢慢滑」。
                    if (isStreaming) listState.scrollToItem(target)
                    else listState.animateScrollToItem(target)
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
                    sessions.clear()
                    val newSession = buildNewSession(prefs, activeS)
                    openingLineForNewSession(prefs, newSession.presetId)?.let {
                        newSession.messages.add(it)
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
            onConfigChange = { updateSearchConfig(it) },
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
            onConfigChange = { updateWebFetchConfig(it) },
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
        LogViewerDialog(onClearLogs = { LogStore.clear(prefs) }, onDismiss = { showLogs = false })
    }

    if (showSessionSettings) {
        SessionSettingsDialog(
            settings = activeSession.sessionSettings,
            onSettingsChange = { newSettings ->
                activeSession.sessionSettings = newSettings
                activeSession.includeSystemTime = newSettings.includeSystemTime
                // Agent 开关是「跨会话偏好」，同步写全局，新建会话才能沿用
                saveAgentModeEnabled(prefs, newSettings.agentModeEnabled)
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
            memory = memory,
            appConfig = appConfig,
            onConfigChange = { newConfig ->
                onAppConfigChange(newConfig)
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
            presets = presets,
            currentPresetId = activeSession.presetId,
            onSelect = { presetId ->
                activeSession.presetId = presetId
                // 管理开场白：按 manageOpeningLine 的决策表调整（空会话补上、
                // 旧开场白替换、用户已开口或真实对话一律不动）
                val opening = presets.byId(presetId)?.effectiveOpeningLines()?.randomOrNull()
                val adjusted = manageOpeningLine(activeSession.messages, opening)
                if (adjusted !== activeSession.messages) {
                    activeSession.messages.clear()
                    activeSession.messages.addAll(adjusted)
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
            presets = presets,
            initialEditPresetId = pendingEditPresetId,
            onDismiss = {
                showPresetManager = false
                pendingEditPresetId = null
                presetsRevision++   // 预设可能被改过，让侧边栏的名称映射失效
            },
            onBackToSelector = {
                showPresetManager = false
                pendingEditPresetId = null
                showPresetSelector = true
                presetsRevision++
            }
        )
    }

    // ── 侧边栏用的 presetId → 预设名映射 ──
    //
    // 这里**必须**是映射而不是每次现查：侧边栏逐行渲染会话，若在每行里查预设，
    // 每行都会反序列化整个自定义预设 JSON + 拼 56 个内置预设 + 线性查找。
    // N 个会话 = 每帧 N 次 JSON 解析。
    //
    // 失效信号（presetsRevision）：预设只有两个来源会变——
    //   · UI：预设管理器关闭时自增（见上面两个回调）
    //   · agent：create/update/delete_preset 工具直接写存储，不经过 Compose 状态，
    //     因此靠"抽屉打开时自增"兜住（见下方 LaunchedEffect）
    // 已知取舍：抽屉**开着**时 agent 恰好改了预设，要等下次开抽屉才刷新。
    // 这比"每行查一次存储"划算得多，且实际几乎遇不到。
    val presetNames = remember(presetsRevision) {
        presets.all().associate { it.id to it.name }
    }
    // 预设完整对象：聊天背景/头像回退要用，不能每帧去 byId（那会反复解析 JSON）
    val presetById = remember(presetsRevision) {
        presets.all().associateBy { it.id }
    }

    LaunchedEffect(drawerState.isOpen, showPresetSelector, showPresetManager) {
        if (drawerState.isOpen || showPresetSelector || showPresetManager) presetsRevision++
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.width(280.dp)) {
                SessionSidebar(
                    presetNames = presetNames,
                    sessions = sessions,
                    activeSessionId = activeSessionId,
                    onSessionClick = { id ->
                        if (isBatchMode) {
                            batchDeleteIds = if (batchDeleteIds.contains(id))
                                batchDeleteIds - id
                            else
                                batchDeleteIds + id
                        } else {
                            activeSessionId = id
                            saveAll()
                            scope.launch { drawerState.close() }
                        }
                    },
                    onSessionLongClick = { id ->
                        isBatchMode = true
                        batchDeleteIds = setOf(id)
                    },
                    onNewSession = {
                        val activeS = sessions.find { it.id == activeSessionId }
                        val new = buildNewSession(prefs, activeS)
                        openingLineForNewSession(prefs, new.presetId)?.let {
                            new.messages.add(it)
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
                    onOpenSettings = { showSettingsHub = true },
                    onClearAll = { showClearAllDialog = true },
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
                            // 模型列表可能在设置里被增删，而 modelIndex 是**下标**：
                            // 删掉排在前面的模型会让下标整体前移，若不重映射，当前模型会被静默换成别的。
                            // 所以按 id 重新定位；id 已不存在则退到最后一个有效下标。
                            val prevModelId = providers.getOrNull(index)?.models?.getOrNull(modelIndex)
                            providers[index] = provider
                            if (index == providerIndex) {
                                modelIndex = remapModelIndex(prevModelId, modelIndex, provider.models)
                            }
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
                },
                onDismiss = { showAppearanceSettings = false },
                onPickUserAvatar = { userAvatarLauncher.launch("image/*") },
                onPickAiAvatar = { aiAvatarLauncher.launch("image/*") },
                onPickBackground = { backgroundLauncher.launch("image/*") },
                onClearBackground = {
                    onAppConfigChange(appConfig.copy(chatBackgroundPath = ""))
                }
            )
        }

        Box(modifier = Modifier.fillMaxSize()) {
            val sessionBg = activeSession.sessionSettings.chatBackgroundPath
                .ifEmpty { presetById[activeSession.presetId]?.backgroundImagePath ?: "" }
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
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            FlowRow(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // 模型胶囊：绿点=已配置密钥，点击打开模型搜索（替代旧版灰色横条）
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier
                                        .widthIn(max = 180.dp)
                                        .clip(CircleShape)
                                        .clickable { showModelSearch = true }
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .padding(horizontal = 9.dp, vertical = 3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .background(
                                                if (displayProvider.hasAnyKey()) Color(0xFF16A34A) else MaterialTheme.colorScheme.error,
                                                CircleShape
                                            )
                                    )
                                    Text(
                                        text = displayModel.ifEmpty { "选择模型" },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val nextMode = nextThinkingMode(activeSession.thinkingMode)
                                Text(
                                    text = "思考${activeSession.thinkingMode.label}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            activeSession.thinkingMode = nextMode
                                            saveAll()
                                        }
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                                        .padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                                val presetName = presetById[activeSession.presetId]?.name ?: "角色"
                                Text(
                                    text = presetName,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { showPresetSelector = true }
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                                // Agent 开关：会话级设置，但会把「上次选择」写到全局偏好，
                                // 新会话沿用，避免一新建对话又变回开启。
                                val agentOn = activeSession.sessionSettings.agentModeEnabled
                                Text(
                                    text = if (agentOn) "Agent 开" else "Agent 关",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (agentOn) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            val next = !agentOn
                                            activeSession.sessionSettings =
                                                activeSession.sessionSettings.copy(agentModeEnabled = next)
                                            saveAgentModeEnabled(prefs, next)
                                            saveAll()
                                        }
                                        .background(
                                            if (agentOn) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .padding(horizontal = 9.dp, vertical = 3.dp)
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
                            Icon(Icons.Default.Tune, contentDescription = "会话设置")
                        }
                        // 新对话按钮
                        IconButton(onClick = {
                            val activeS = sessions.find { it.id == activeSessionId }
                            val new = buildNewSession(prefs, activeS)
                            openingLineForNewSession(prefs, new.presetId)?.let {
                                new.messages.add(it)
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
            containerColor = if (sessionBg.isNotEmpty()) Color.Transparent
            else MaterialTheme.colorScheme.background
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // 模型搜索弹窗（入口在标题下的模型胶囊）
                if (showModelSearch) {
                    ModelSearchDialog(
                        providers = providers,
                        currentProviderIndex = providerIndex,
                        currentModelIndex = modelIndex,
                        onSelect = { pIdx, mIdx ->
                            providerIndex = pIdx
                            modelIndex = mIdx
                            // 两者都已在 vm.writeAll() 里，直调顶层 save 是重复
                            saveAll()
                            showModelSearch = false
                        },
                        onDismiss = { showModelSearch = false }
                    )
                }

                // API Key 警告（多密钥：任意一条非空即视为已配置）
                if (!displayProvider.hasAnyKey()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Icon(Icons.Default.Warning, null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "未配置 API Key，请到 菜单 → 设置 → API 设置 → 密钥 添加",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                // 消息列表
                if (activeSession.messages.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 32.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.AutoAwesome, null,
                                    modifier = Modifier.size(30.dp),
                                    tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(20.dp))
                            Text("有什么可以帮你？", fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(6.dp))
                            Text("随时提问，或试试下面的灵感", fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                            Spacer(Modifier.height(24.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                listOf("解释量子纠缠", "写一首秋天的诗", "规划周末旅行", "审查一段代码").forEach { s ->
                                    Text(
                                        text = "✦ $s",
                                        fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .padding(vertical = 4.dp)
                                            .clip(CircleShape)
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), CircleShape)
                                            .background(MaterialTheme.colorScheme.surface)
                                            .clickable { input = s }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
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
                                val openingNav = resolveOpeningNav(
                                    messages = activeSession.messages,
                                    msgIndex = msgIdx,
                                    presetId = activeSession.presetId,
                                    presets = presets
                                )
                                val presetOpenings = openingNav.presetOpenings
                                val showOpeningNav = openingNav.showNav
                                val openingCurrentIdx = openingNav.currentIndex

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
                                        aiAvatarPath = activeSession.sessionSettings.aiAvatarPath
                                            .ifEmpty { appConfig.aiAvatarPath }
                                            .ifEmpty { presetById[activeSession.presetId]?.avatarPath ?: "" },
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
                                                        if (prov != null && model.isNotEmpty() && prov.hasAnyKey()) {
                                                            val questions = generateQuestions(
                                                                baseUrl = prov.baseUrl, apiKey = prov.pickKey(),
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
                                                    // 把当前回复存入备选数组，并清空正文给新回复腾位置
                                                    activeSession.messages[idx] = msg.pushAlternative(clearContent = true)
                                                    saveAll()
                                                    regenerateLastResponse()
                                                }
                                            }
                                        } else null,
                                        onSwitchAlt = if (msg.role == "assistant" && msg.alternativeContents.size > 1) { targetIdx ->
                                            val idx = activeSession.messages.indexOf(msg)
                                            if (idx >= 0) {
                                                msg.switchAlternative(targetIdx)?.let { switched ->
                                                    activeSession.messages[idx] = switched
                                                    saveAll()
                                                }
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
                            // key 必须稳定且唯一。曾经用 `it.uri.ifEmpty { it.name }`，
                            // 而编辑消息重新发送时附件被重建为 uri=""（Screens.kt 的 onEdit），
                            // 于是两个同名附件的 key 都退化成文件名 →
                            // `IllegalArgumentException: Key "IMG_0001.JPG" was already used`，应用当场崩溃。
                            // 2026-11-09 无头模拟器实测复现，见 AuditVerificationTest.p14_…。
                            // 现在用 itemsIndexed 拿下标兜底，保证任何情况下都不重复。
                            itemsIndexed(
                                attachedFiles,
                                key = { idx, f -> f.uri.ifEmpty { f.name + "#" + idx } }
                            ) { _, file ->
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

                // 仅显示消息数（token 统计已移除）
                val msgCount = activeSession.messages.size
                if (msgCount > 0) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("$msgCount 条消息",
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
                        updateSearchConfig(searchConfig.copy(enabled = !searchConfig.enabled))
                    },
                    onAttachFile = { filePickerLauncher.launch(arrayOf("*/*")) },
                    onAttachImage = { filePickerLauncher.launch(arrayOf("image/*")) },
                    onFullscreen = { showFullscreenInput = true },
                    sendButtonStyle = appConfig.sendButtonStyle
                )
            }
        }
        }
    }
}

