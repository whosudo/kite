package com.example.myapp.ui.settings

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myapp.AppConfig
import com.example.myapp.PRESET_NAME_FULL
import com.example.myapp.PRESET_NAME_HIDE
import com.example.myapp.codeBlockPresets
import com.example.myapp.sendButtonStyles
import com.example.myapp.themePresets
import com.example.myapp.ui.components.CalmSegmented
import com.example.myapp.ui.components.SendButtonIcon

// ═══════════════════════ 外观设置弹窗 ═══════════════════════
//
// 从 Screens.kt 拆出。只拿 appConfig + 两个回调（改配置 / 选图），
// 不碰会话状态、不碰 SharedPreferences——选图这类需要 Activity 能力的操作由调用方给 lambda。
//
// 内含 4 个私有子组件：AppSliderItem / AppColorRow / AppColorInput / ColorPickerDialog，
// 它们只服务于本弹窗，故不提升为公共 atoms。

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

                // ═══ Send Button ═══
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Send, null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("发送按钮", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(12.dp))
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            sendButtonStyles.forEach { option ->
                                val isSelected = option.id == appConfig.sendButtonStyle
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onConfigChange(appConfig.copy(sendButtonStyle = option.id))
                                        }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(48.dp),
                                        shape = CircleShape,
                                        color = if (isSelected)
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        else
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        border = BorderStroke(
                                            if (isSelected) 2.dp else 1.dp,
                                            if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        )
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            SendButtonIcon(
                                                style = option.id,
                                                isStreaming = false,
                                                tint = if (isSelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        option.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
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

                // ═══ 界面信息（预设名显示）═══
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("界面信息", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("预设名称过长时会挤掉旁边的信息，可按需要截断或隐藏",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        Spacer(Modifier.height(14.dp))

                        PresetNameOption(
                            title = "主界面顶栏",
                            subtitle = "选「不显示」时顶栏只剩模型名与思考强度",
                            value = appConfig.topBarPresetNameChars,
                            onChange = { onConfigChange(appConfig.copy(topBarPresetNameChars = it)) }
                        )
                        Spacer(Modifier.height(14.dp))
                        PresetNameOption(
                            title = "侧边栏会话",
                            subtitle = "选「不显示」时只剩会话标题、消息数与摘要",
                            value = appConfig.sidebarPresetNameChars,
                            onChange = { onConfigChange(appConfig.copy(sidebarPresetNameChars = it)) }
                        )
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


// ═══════════════ 预设名显示档位 ═══════════════

/**
 * 预设名显示档位：不显示 / 前3字 / 前5字 / 前8字 / 全部。
 *
 * 用单个 Int 表达三种语义（见 `presetNameForDisplay`），
 * 所以这里只需要一个下标映射，不需要「开关 + 字数」两套控件。
 */
private val PRESET_NAME_OPTIONS = listOf(
    "不显示" to PRESET_NAME_HIDE,
    "前3字" to 3,
    "前5字" to 5,
    "前8字" to 8,
    "全部" to PRESET_NAME_FULL
)

@Composable
private fun PresetNameOption(
    title: String,
    subtitle: String,
    value: Int,
    onChange: (Int) -> Unit
) {
    val selected = PRESET_NAME_OPTIONS.indexOfFirst { it.second == value }
        // 旧配置里存了非档位值（例如手改 JSON 成 6）：退到「前5字」，不崩也不显示空选中
        .let { if (it >= 0) it else 2 }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(title, fontSize = 14.sp)
        Text(subtitle, fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
        Spacer(Modifier.height(8.dp))
        CalmSegmented(
            options = PRESET_NAME_OPTIONS.map { it.first },
            selectedIndex = selected,
            onSelect = { onChange(PRESET_NAME_OPTIONS[it].second) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
