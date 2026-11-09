package com.example.myapp.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myapp.ApiProvider
import com.example.myapp.AppConfig
import com.example.myapp.ModelMeta
import com.example.myapp.builtInRolePresets
import com.example.myapp.compactContextLabel
import com.example.myapp.data.MemoryRepository
import com.example.myapp.formatTimeAgo
import com.example.myapp.metaOf
import com.example.myapp.selectableModelIndices
import com.example.myapp.ui.components.CalmBadge
import com.example.myapp.ui.components.CalmCard
import com.example.myapp.ui.components.CalmChip
import com.example.myapp.ui.components.CalmSearchField
import com.example.myapp.ui.components.CalmSectionLabel
import com.example.myapp.ui.components.CalmSettingRow
import com.example.myapp.ui.components.CalmSwitchRow
import com.example.myapp.ui.components.CalmTone

// ═══════════════════ 其余设置弹窗 ═══════════════════
//
// 从 Screens.kt 拆出，含 5 个弹窗：
//   SettingsHubDialog    —— 设置中心入口（Calm Paper 分组列表）
//   ModelSearchDialog    —— 跨提供商模型搜索（按提供商分组卡片 + 能力徽章）
//   MemorySettingsDialog —— 记忆系统开关
//   HelpDialog           —— 使用教程
//   FullScreenEditDialog —— 全屏文本编辑（被 RolePresetDialogs 复用，故 internal）
// 以及私有子组件 CalmModelRow / HelpSection 与 categoryTone。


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
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp).padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CalmSectionLabel("连接")
                    CalmCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            CalmSettingRow(Icons.Default.Cloud, CalmTone.Info, "API 设置", onOpenApi,
                                subtitle = "管理提供商、模型、API密钥")
                            CalmSettingRow(Icons.Default.Public, CalmTone.Success, "联网搜索配置", onOpenSearchConfig,
                                subtitle = "搜索引擎、结果数量")
                            CalmSettingRow(Icons.Default.Download, CalmTone.Warning, "网页抓取设置", onOpenWebFetch,
                                subtitle = "配置触发词，自动抓取网页内容辅助 AI 回答")
                        }
                    }
                    CalmSectionLabel("个性化")
                    CalmCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            CalmSettingRow(Icons.Default.Palette, CalmTone.Accent, "偏好设置", onOpenPrefs,
                                subtitle = "温度、思考模式、主题、外观")
                            CalmSettingRow(Icons.Default.Person, CalmTone.Danger, "角色预设", onOpenPresetManager,
                                subtitle = "${builtInRolePresets.size}个内置角色 + 自定义预设，定义 AI 行为风格")
                            CalmSettingRow(Icons.Default.Tune, CalmTone.Info, "全局会话设置", onOpenGlobalSessionSettings,
                                subtitle = "新会话的默认参数：温度、Token、搜索等")
                        }
                    }
                    CalmSectionLabel("数据与智能")
                    CalmCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            CalmSettingRow(Icons.Default.Bookmark, CalmTone.Warning, "记忆系统", onOpenMemory,
                                subtitle = "跨对话记忆，自动注入系统提示词")
                            CalmSettingRow(Icons.Default.Shield, CalmTone.Success, "导出配置", onExport,
                                subtitle = "将所有设置、对话、预设导出为 JSON 文件")
                            CalmSettingRow(Icons.Default.Shield, CalmTone.Success, "导入配置", onImport,
                                subtitle = "从 JSON 文件恢复设置（将覆盖当前数据）")
                            CalmSettingRow(Icons.Default.List, CalmTone.Neutral, "日志", onOpenLogs,
                                subtitle = "查看请求和响应日志，方便排查错误")
                            CalmSettingRow(Icons.Default.Help, CalmTone.Neutral, "使用教程", onOpenHelp,
                                subtitle = "功能说明与操作指南")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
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
    // 只列出启用的模型（置顶在前）。用 (原始下标, 模型id) 承载，避免过滤后下标错位选错模型
    val filteredModels = remember(displayProvider.models, displayProvider.modelMeta, search) {
        displayProvider.selectableModelIndices()
            .filter { it.second.contains(search, ignoreCase = true) }
    }
    val globalResults = remember(providers, search) {
        if (search.isBlank()) emptyList()
        else providers.flatMapIndexed { pIdx, p ->
            p.selectableModelIndices()
                .filter { it.second.contains(search, ignoreCase = true) }
                .map { Triple(pIdx, it.first, it.second) }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize().padding(top = 48.dp),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("选择模型", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "关闭") }
                }
                CalmSearchField(value = search, onValueChange = { search = it },
                    placeholder = "搜索所有提供商的模型...",
                    modifier = Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(10.dp))
                FlowRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    providers.forEachIndexed { idx, provider ->
                        CalmChip(provider.name, selected = idx == selectedProviderIdx) { selectedProviderIdx = idx }
                    }
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.weight(1f)) {
                    if (search.isNotBlank() && globalResults.isNotEmpty()) {
                        item { CalmSectionLabel("全局搜索", Modifier.padding(horizontal = 16.dp)) }
                        globalResults.groupBy { it.first }.forEach { (pIdx, results) ->
                            item {
                                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                                    CalmSectionLabel(providers[pIdx].name)
                                    CalmCard(corner = 18.dp, modifier = Modifier.fillMaxWidth()) {
                                        Column {
                                            results.forEachIndexed { i, (_, mIdx, name) ->
                                                if (i > 0) Divider(
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                                CalmModelRow(
                                                    title = name,
                                                    modelId = name,
                                                    meta = providers[pIdx].metaOf(name),
                                                    subtitle = null,
                                                    selected = pIdx == currentProviderIndex && mIdx == currentModelIndex,
                                                    onClick = { onSelect(pIdx, mIdx); onDismiss() }
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                }
                            }
                        }
                    }
                    item {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                            CalmSectionLabel(displayProvider.name)
                            if (filteredModels.isNotEmpty()) {
                                CalmCard(corner = 18.dp, modifier = Modifier.fillMaxWidth()) {
                                    Column {
                                        filteredModels.forEachIndexed { i, (mIdx, model) ->
                                            if (i > 0) Divider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                            val meta = displayProvider.metaOf(model)
                                            CalmModelRow(
                                                title = meta.title(model),
                                                modelId = model,
                                                meta = meta,
                                                subtitle = null,
                                                selected = selectedProviderIdx == currentProviderIndex && mIdx == currentModelIndex,
                                                onClick = { onSelect(selectedProviderIdx, mIdx); onDismiss() }
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                }
            }
        }
    }
}

/** 模型行：标题 + 能力徽章（未知不显示），选中行 primaryContainer 软底 + 对勾。 */
@Composable
private fun CalmModelRow(
    title: String,
    modelId: String,
    meta: ModelMeta,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth()
        .background(if (selected) cs.primaryContainer.copy(alpha = 0.45f) else Color.Transparent)
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) cs.primary else cs.onSurface)
            // 副标题；无副标题且显示名与 id 不同时，补一行原始模型 id（与旧版 info 行口径一致）
            val secondLine = subtitle ?: modelId.takeIf {
                title != it && meta.displayName.isNotBlank() && meta.displayName != it
            }
            if (secondLine != null) {
                Text(secondLine, fontSize = 10.sp, color = cs.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp))
            }
            if (meta.contextWindow > 0 || meta.supportsVision || meta.supportsReasoning) {
                CalmModelMetaBadges(meta, selected)
            }
        }
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp), tint = cs.primary)
        }
    }
}

@Composable
private fun CalmModelMetaBadges(meta: ModelMeta, selected: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(top = 5.dp)) {
        if (meta.contextWindow > 0) {
            CalmBadge(compactContextLabel(meta.contextWindow),
                if (selected) CalmTone.Accent else CalmTone.Neutral)
        }
        if (meta.supportsVision) CalmBadge("视觉", CalmTone.Info)
        if (meta.supportsReasoning) CalmBadge("推理", CalmTone.Warning)
    }
}

// ═══════════════════════════════════════════════════
//  记忆系统弹窗
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemorySettingsDialog(
    memory: MemoryRepository,
    appConfig: AppConfig,
    onConfigChange: (AppConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var enabled by remember { mutableStateOf(appConfig.memoryEnabled) }
    var autoCapture by remember { mutableStateOf(appConfig.memoryAutoCapture) }
    var items by remember { mutableStateOf(memory.load()) }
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
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp).padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // 顶部统计卡（只展示现有数据：条数 + 自动提炼状态）
                    CalmCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(items.size.toString(), fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary)
                                Text("条记忆", fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 2.dp))
                            }
                            Spacer(Modifier.width(1.dp).height(32.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant))
                            Column(modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (autoCapture) "开" else "关", fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                    color = if (autoCapture) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("自动提炼", fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                    }
                    CalmCard(modifier = Modifier.fillMaxWidth()) {
                        CalmSwitchRow("启用记忆系统", enabled, { enabled = it; persistFlags() })
                    }
                    Text("开启后，AI 可通过工具主动记住/回忆/忘记用户长期信息；也可在消息中用「记住…」手动添加。记忆会在对话时按需注入。",
                        fontSize = 11.5.sp, lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp))
                    if (enabled) {
                        CalmCard(modifier = Modifier.fillMaxWidth()) {
                            CalmSwitchRow("自动提炼记忆", autoCapture, { autoCapture = it; persistFlags() },
                                subtitle = "每轮对话后自动抽取值得长期记住的事实（会产生少量额外请求）")
                        }
                        // 快捷新增
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CalmSearchField(value = newItem, onValueChange = { newItem = it },
                                placeholder = "新增一条记忆…", modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            FilledIconButton(onClick = {
                                if (newItem.isNotBlank()) { memory.add(newItem.trim()); newItem = ""; items = memory.load() }
                            }, shape = RoundedCornerShape(13.dp)) {
                                Icon(Icons.Default.Add, "添加", modifier = Modifier.size(18.dp))
                            }
                        }
                        CalmSectionLabel("记忆条目（${items.size}）")
                        if (items.isEmpty()) {
                            Text("暂无记忆", fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            items.forEach { item ->
                                CalmCard(corner = 16.dp, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)) {
                                        Text(item.content, fontSize = 13.sp, lineHeight = 20.sp,
                                            modifier = Modifier.padding(end = 12.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                                            if (item.category.isNotBlank()) {
                                                CalmBadge(item.category, categoryTone(item.category))
                                                Spacer(Modifier.width(8.dp))
                                            }
                                            Text(formatTimeAgo(item.createdAt), fontSize = 10.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(Modifier.weight(1f))
                                            IconButton(onClick = { memory.delete(item.id); items = memory.load() },
                                                modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.Close, "删除", modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        // 批量导入
                        CalmCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("批量导入（每行一条，追加入库）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(8.dp))
                                TextField(value = bulkText, onValueChange = { bulkText = it },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                                    placeholder = { Text("每行一条记忆…", fontSize = 13.sp) },
                                    shape = RoundedCornerShape(12.dp),
                                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                                    colors = TextFieldDefaults.textFieldColors(
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent,
                                        disabledIndicatorColor = Color.Transparent,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                                    ))
                                Spacer(Modifier.height(10.dp))
                                FilledTonalButton(onClick = {
                                    bulkText.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach { memory.add(it) }
                                    bulkText = ""; items = memory.load()
                                }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                                    Icon(Icons.Default.Save, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp)); Text("导入")
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

/** 记忆分类 → 徽章色相（未收录的分类走中性色）。 */
private fun categoryTone(category: String): CalmTone = when (category) {
    "身份" -> CalmTone.Accent
    "偏好" -> CalmTone.Info
    "环境" -> CalmTone.Warning
    else -> CalmTone.Neutral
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
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp).padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {

                    HelpSection("基础使用", listOf(
                        "打开侧边栏（左上角菜单）可管理会话，支持搜索、置顶、批量删除",
                        "点击顶部栏的角色标签可快速切换预设（${builtInRolePresets.size}个内置角色）",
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
                        "${builtInRolePresets.size}个内置预设模板：默认、学习类、角色扮演、编程、写作、工具",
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
internal fun FullScreenEditDialog(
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
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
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
                    shape = RoundedCornerShape(12.dp),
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
    CalmCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary)
            items.forEach { item ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Text("•", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(16.dp))
                    Text(item, fontSize = 13.sp, lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f))
                }
            }
        }
    }
}
