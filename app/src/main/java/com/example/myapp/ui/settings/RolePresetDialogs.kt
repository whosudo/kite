package com.example.myapp.ui.settings

import android.content.SharedPreferences
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myapp.PresetTemplate
import com.example.myapp.builtInRolePresets
import com.example.myapp.getAllRolePresets
import com.example.myapp.importCharaCard
import com.example.myapp.loadCustomPresets
import com.example.myapp.loadDefaultPresetId
import com.example.myapp.saveCustomPresets
import com.example.myapp.saveDefaultPresetId

// ═══════════════════════ 角色预设弹窗 ═══════════════════════
//
// 从 Screens.kt 拆出，含两个弹窗：
//   RolePresetSelectorDialog —— 选择/应用预设
//   RolePresetManagerDialog  —— 预设的增删查改 + 导入导出 + 角色卡解析
//
// 注意：两者都直接拿 SharedPreferences 走顶层 load/save 函数，尚未经过 repository 层
// （那是第 3 层的事）。因此这一层目前**不符合**"ui/settings 不碰持久化"的约定，属于已知的
// 过渡状态——先把体积降下来，再逐层把 prefs 换成 repository。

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




