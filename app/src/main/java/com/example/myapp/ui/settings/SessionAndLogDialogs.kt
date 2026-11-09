package com.example.myapp.ui.settings

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myapp.LogEntry
import com.example.myapp.LogStore
import com.example.myapp.SessionSettings
import com.example.myapp.copyImageToInternal
import com.example.myapp.ui.components.CalmBadge
import com.example.myapp.ui.components.CalmCard
import com.example.myapp.ui.components.CalmChip
import com.example.myapp.ui.components.CalmSectionLabel
import com.example.myapp.ui.components.CalmSegmented
import com.example.myapp.ui.components.CalmSwitchRow
import com.example.myapp.ui.components.CalmTone

// ═══════════════════ 会话设置 / 日志查看弹窗 ═══════════════════
//
// 从 Screens.kt 拆出，含：
//   SessionSettingsDialog —— 单次会话参数（温度 / Top P / 上下文数 / Agent 开关 / 审批策略）
//   LogViewerDialog      —— 请求日志查看（读 LogStore 单例）
// 以及只服务这两个弹窗的私有子组件 SettingSliderWithInput / AvatarPicker / DetailSection。
//
// 本文件不依赖 SharedPreferences。日志单例 `LogStore` 是内存环形缓冲，
// 唯一需要落盘的一步（"清空"）由调用方通过 onClearLogs 回调注入。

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
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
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
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CalmSectionLabel("生成参数")
                    CalmCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            // 上下文消息数量（0 显示为「不限」）
                            SettingSliderWithInput("上下文消息数 (0=无限制)",
                                value = if (ctxLimit.toInt() == 0) "不限" else ctxLimit.toInt().toString(),
                                onValueChange = { ctxLimit = it.toFloatOrNull()?.coerceIn(0f, 1000f) ?: ctxLimit },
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
                        }
                    }
                    CalmSectionLabel("行为")
                    CalmCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            // 流式输出
                            CalmSwitchRow("流式输出", stream, { stream = it })
                            // 自动生成回复选项
                            CalmSwitchRow("自动生成回复选项", autoReplies, { autoReplies = it },
                                subtitle = "AI 回答后自动生成 3 个回复建议")
                            // 插入当前时间
                            CalmSwitchRow("插入当前时间", incTime, { incTime = it },
                                subtitle = "发送消息时自动附带当前时间信息")
                        }
                    }
                    CalmSectionLabel("Agent 能力")
                    CalmCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            // Agent 引擎（原生工具循环：搜索/读网页/计算/读文档 + 应用控制）
                            CalmSwitchRow("Agent 引擎", agentMode, { agentMode = it },
                                subtitle = "AI 自主调用工具：联网搜索、读网页、计算、读文档")
                            if (agentMode) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    SettingSliderWithInput("最大工具轮数",
                                        value = agentMaxRounds.toInt().toString(),
                                        onValueChange = { agentMaxRounds = it.toFloatOrNull()?.coerceIn(1f, 20f) ?: agentMaxRounds },
                                        sliderValue = agentMaxRounds,
                                        onSliderChange = { agentMaxRounds = it },
                                        valueRange = 1f..20f, steps = 18)
                                }
                                CalmSwitchRow("应用控制工具", appControl, { appControl = it },
                                    subtitle = "允许 AI 增改预设、切换主题/模型、调整会话参数")
                                Text("操作审批", fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 6.dp))
                                val approvalOptions = listOf("auto" to "全自动", "dangerous" to "危险确认", "all" to "全部确认")
                                CalmSegmented(
                                    options = approvalOptions.map { it.second },
                                    selectedIndex = approvalOptions.indexOfFirst { it.first == approvalPolicy }.coerceAtLeast(0),
                                    onSelect = { approvalPolicy = approvalOptions[it].first },
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                                )
                                Text("危险确认：写入/删除类操作需你确认；搜索/计算/切主题等可逆操作自动执行", fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp))
                            }
                        }
                    }
                    CalmSectionLabel("头像与背景")
                    CalmCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            // 头像设置
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                AvatarPicker("用户头像", userAv) { userAvatarLauncher.launch("image/*") }
                                AvatarPicker("AI 头像", aiAv) { aiAvatarLauncher.launch("image/*") }
                            }
                            // 背景图片
                            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .clickable { bgLauncher.launch("image/*") }
                                .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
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
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

/**
 * CalmSliderRow 同款视觉（标签 + 数值胶囊 + 细轨滑杆），但胶囊保留可编辑输入：
 * 精确数值（如 maxTokens=32768）在 steps=99 的滑杆上不可达，纯展示胶囊会丢功能。
 */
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
    val cs = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 13.sp, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            TextField(
                value = value,
                onValueChange = { onValueChange(it) },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                ),
                shape = RoundedCornerShape(8.dp),
                colors = TextFieldDefaults.textFieldColors(
                    containerColor = cs.surfaceVariant,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.width(76.dp).height(48.dp)
            )
        }
        Slider(
            value = sliderValue,
            onValueChange = { onSliderChange(it); onValueChange(it.toString()) },
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = cs.primary,
                activeTrackColor = cs.primary,
                inactiveTrackColor = cs.surfaceVariant
            ),
            modifier = Modifier.fillMaxWidth()
        )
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
    onClearLogs: () -> Unit,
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
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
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
                            onClearLogs()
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
                        CalmChip(label, selected = selectedLevel == level) { selectedLevel = level }
                    }
                }
                Spacer(Modifier.height(8.dp))
                // 日志列表
                if (filteredLogs.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("暂无日志", fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        items(filteredLogs.reversed()) { entry ->
                            CalmCard(
                                corner = 14.dp,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedEntry = entry }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CalmBadge(entry.level, levelTone(entry.level))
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
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CalmBadge(entry.level, levelTone(entry.level))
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

/** 日志级别 → 语义色（替代原先硬编码的橙色 WARN）。 */
private fun levelTone(level: String): CalmTone = when (level) {
    "ERROR" -> CalmTone.Danger
    "WARN" -> CalmTone.Warning
    else -> CalmTone.Accent
}

@Composable
private fun DetailSection(title: String, content: String, color: Color) {
    Column {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = color)
        Spacer(Modifier.height(6.dp))
        CalmCard(corner = 12.dp, modifier = Modifier.fillMaxWidth()) {
            Text(content, fontSize = 12.sp, lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                modifier = Modifier.padding(12.dp))
        }
    }
}
