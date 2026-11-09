package com.example.myapp.ui.settings

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import com.example.myapp.PresetTemplate
import com.example.myapp.builtInRolePresets
import com.example.myapp.copyImageToInternal
import com.example.myapp.data.PresetRepository
import com.example.myapp.importCharaCard
import com.example.myapp.ui.components.CalmBadge
import com.example.myapp.ui.components.CalmCard
import com.example.myapp.ui.components.CalmChip
import com.example.myapp.ui.components.CalmFilledField
import com.example.myapp.ui.components.CalmSearchField
import com.example.myapp.ui.components.CalmSectionLabel
import com.example.myapp.ui.components.CalmTone
import com.example.myapp.ui.components.calmToneColors

// ═══════════════════════ 角色预设弹窗 ═══════════════════════
//
// 从 Screens.kt 拆出，含两个弹窗：
//   RolePresetSelectorDialog —— 选择/应用预设
//   RolePresetManagerDialog  —— 预设的增删查改 + 导入导出 + 角色卡解析
//
// 两个弹窗都只收 `PresetRepository` 接口、**不碰 SharedPreferences**——
// 因此本文件符合"ui/ 不依赖 Android 持久化 API"的约定，
// 且有结构性不变量测试盯着（见 UiLayeringTest）。

// ═══════════════════════════════════════════════════
//  角色预设选择器弹窗
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RolePresetSelectorDialog(
    presets: PresetRepository,
    currentPresetId: String,
    onSelect: (String) -> Unit,
    onManage: () -> Unit,
    onEditPreset: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val allPresets = remember { presets.all() }
    val customPresetsList = remember { presets.loadCustom() } // already newest-first
    val categories = allPresets.map { it.category }.distinct()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var showCustomOnly by remember { mutableStateOf(false) }
    var defaultPresetId by remember { mutableStateOf(presets.defaultPresetId()) }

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
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CalmSearchField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "搜索预设角色",
                        modifier = Modifier.weight(1f)
                    )
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, "清除", modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                // 分类过滤 chips：自定义 / 全部 / 各分类，横向滑动
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CalmChip("自定义", selected = showCustomOnly,
                        onClick = { showCustomOnly = true; selectedCategory = null })
                    CalmChip("全部", selected = !showCustomOnly && selectedCategory == null,
                        onClick = { showCustomOnly = false; selectedCategory = null })
                    categories.forEach { cat ->
                        CalmChip(cat, selected = !showCustomOnly && selectedCategory == cat,
                            onClick = { showCustomOnly = false; selectedCategory = cat })
                    }
                }
                Spacer(Modifier.height(10.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredPresets) { preset ->
                        PresetGridCard(
                            preset = preset,
                            isSelected = preset.id == currentPresetId,
                            isDefault = preset.id == defaultPresetId,
                            onSelect = { onSelect(preset.id) },
                            onToggleDefault = {
                                defaultPresetId = if (preset.id == defaultPresetId) "" else preset.id
                                presets.setDefaultPresetId(defaultPresetId)
                            },
                            onEdit = { onEditPreset(preset.id) }
                        )
                    }
                    if (filteredPresets.isEmpty()) {
                        item(span = { GridItemSpan(2) }) {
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

/** 选择器双列网格的单个预设卡片：头像 + 名称 + 两行简介 + 徽章；使用中强调描边。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetGridCard(
    preset: PresetTemplate,
    isSelected: Boolean,
    isDefault: Boolean,
    onSelect: () -> Unit,
    onToggleDefault: () -> Unit,
    onEdit: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val cardModifier = Modifier.fillMaxWidth().clip(shape).clickable(onClick = onSelect)
    val content: @Composable () -> Unit = {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PresetAvatar(preset)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onToggleDefault, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Bookmark, if (isDefault) "取消默认" else "设为默认",
                        modifier = Modifier.size(16.dp),
                        tint = if (isDefault) calmToneColors(CalmTone.Warning).second
                        else cs.onSurface.copy(alpha = 0.25f))
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Edit, "编辑预设", modifier = Modifier.size(16.dp),
                        tint = cs.onSurface.copy(alpha = 0.4f))
                }
            }
            Text(preset.name, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 10.dp))
            if (preset.description.isNotEmpty()) {
                Text(preset.description, fontSize = 11.sp, lineHeight = 16.sp,
                    color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp))
            }
            FlowRow(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSelected) CalmBadge("使用中", CalmTone.Accent)
                CalmBadge(preset.category)
                if (preset.isBuiltIn) CalmBadge("内置")
            }
        }
    }
    if (isSelected) {
        Surface(
            modifier = cardModifier,
            shape = shape,
            color = cs.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.5.dp, cs.primary)
        ) { content() }
    } else {
        CalmCard(modifier = cardModifier) { content() }
    }
}

/** 预设头像：avatarPath 图片优先，否则分类 emoji，再否则名称首字；圆角方块软底。 */
@Composable
private fun PresetAvatar(preset: PresetTemplate) {
    val tones = listOf(CalmTone.Accent, CalmTone.Info, CalmTone.Success, CalmTone.Warning, CalmTone.Danger)
    val (bg, fg) = calmToneColors(tones[(preset.category.hashCode() ushr 1) % tones.size])
    val bmp = remember(preset.avatarPath) {
        if (preset.avatarPath.isNotEmpty())
            try { BitmapFactory.decodeFile(preset.avatarPath) } catch (_: Exception) { null }
        else null
    }
    Box(
        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(bg),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(bitmap = bmp.asImageBitmap(), contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            val emoji = preset.category.substringBefore(' ')
            if (emoji != preset.category && emoji.isNotEmpty()) {
                Text(emoji, fontSize = 20.sp)
            } else {
                Text(preset.name.take(1), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = fg)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RolePresetManagerDialog(
    presets: PresetRepository,
    initialEditPresetId: String? = null,
    onDismiss: () -> Unit,
    onBackToSelector: () -> Unit
) {
    var customPresets by remember { mutableStateOf(presets.loadCustom()) }
    var defaultPresetId by remember { mutableStateOf(presets.defaultPresetId()) }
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
    var editAvatarPath by remember { mutableStateOf("") }
    var editBackgroundPath by remember { mutableStateOf("") }
    var showFullscreenSystemPrompt by remember { mutableStateOf(false) }
    var showFullscreenOpening by remember { mutableStateOf(false) }

    fun persistCustomPresets() {
        presets.saveCustom(customPresets)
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

    // 头像/背景选图：复制进应用私有目录，文件名带时间戳保证不同预设互不覆盖。
    // copyImageToInternal 失败时返回空串，此时保持原值不动。
    val avatarPickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val path = copyImageToInternal(
                context, uri, "preset_avatar_${System.currentTimeMillis()}.png"
            )
            if (path.isNotEmpty()) {
                editAvatarPath = path
            } else {
                Toast.makeText(context, "头像图片读取失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val backgroundPickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val path = copyImageToInternal(
                context, uri, "preset_bg_${System.currentTimeMillis()}.png"
            )
            if (path.isNotEmpty()) {
                editBackgroundPath = path
            } else {
                Toast.makeText(context, "背景图片读取失败", Toast.LENGTH_SHORT).show()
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
            editAvatarPath = preset.avatarPath
            editBackgroundPath = preset.backgroundImagePath
            val lines = preset.effectiveOpeningLines()
            editOpenings = lines.toMutableList().ifEmpty { mutableListOf("") }
            editOpeningIndex = 0
        } else {
            editName = ""
            editCategory = "🔧 工具"
            editDescription = ""
            editSystemPrompt = ""
            editAvatarPath = ""
            editBackgroundPath = ""
            editOpenings = mutableListOf("")
            editOpeningIndex = 0
        }
        showAddEdit = true
    }

    // Auto-open edit form for a specific preset (from selector's edit button)
    LaunchedEffect(initialEditPresetId) {
        if (initialEditPresetId != null && !showAddEdit) {
            val allPreset = presets.all().find { it.id == initialEditPresetId }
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
                openingLines = filteredOpenings,
                avatarPath = editAvatarPath,
                backgroundImagePath = editBackgroundPath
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalmFilledField(
                    label = "预设名称 *",
                    value = editName, onValueChange = { editName = it },
                    modifier = Modifier.weight(1f)
                )
                var categoryExpanded by remember { mutableStateOf(false) }
                val allCategories = builtInRolePresets.map { it.category }.distinct()
                Column(modifier = Modifier.width(120.dp)) {
                    Text("分类", fontSize = 12.sp, fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().height(56.dp)
                                .clip(RoundedCornerShape(12.dp)).clickable { categoryExpanded = true }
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
            }

            CalmFilledField(
                label = "简介",
                value = editDescription, onValueChange = { editDescription = it },
                placeholder = "一句话描述此预设的用途"
            )

            // ── 外观：头像与背景（可选） ──
            CalmCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("头像与背景（可选）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // 头像预览：图片 > 分类 emoji > 名称首字
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val avatarBitmap = remember(editAvatarPath) {
                                if (editAvatarPath.isNotEmpty())
                                    try { BitmapFactory.decodeFile(editAvatarPath) } catch (_: Exception) { null }
                                else null
                            }
                            Box(
                                modifier = Modifier.size(56.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (avatarBitmap != null) {
                                    Image(
                                        bitmap = avatarBitmap.asImageBitmap(),
                                        contentDescription = "预设头像预览",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    val emoji = editCategory.substringBefore(' ')
                                    if (emoji != editCategory && emoji.isNotEmpty()) {
                                        Text(emoji, fontSize = 24.sp)
                                    } else {
                                        Text(
                                            editName.take(1).ifEmpty { "?" },
                                            fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Text("头像", fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp))
                            Row {
                                TextButton(
                                    onClick = { avatarPickLauncher.launch("image/*") },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) { Text("选择", fontSize = 11.sp) }
                                if (editAvatarPath.isNotEmpty()) {
                                    TextButton(
                                        onClick = { editAvatarPath = "" },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text("清除", fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                        // 背景预览：图片 > 占位图标
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val backgroundBitmap = remember(editBackgroundPath) {
                                if (editBackgroundPath.isNotEmpty())
                                    try { BitmapFactory.decodeFile(editBackgroundPath) } catch (_: Exception) { null }
                                else null
                            }
                            Box(
                                modifier = Modifier.width(96.dp).height(56.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (backgroundBitmap != null) {
                                    Image(
                                        bitmap = backgroundBitmap.asImageBitmap(),
                                        contentDescription = "聊天背景预览",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.Image, null, modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                                        Text("无", fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                                    }
                                }
                            }
                            Text("背景", fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp))
                            Row {
                                TextButton(
                                    onClick = { backgroundPickLauncher.launch("image/*") },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) { Text("选择", fontSize = 11.sp) }
                                if (editBackgroundPath.isNotEmpty()) {
                                    TextButton(
                                        onClick = { editBackgroundPath = "" },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text("清除", fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        "头像会作为该预设对话里 AI 的默认头像；背景会作为该预设会话的默认聊天背景。",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            Column {
                CalmFilledField(
                    label = "系统提示词 *",
                    value = editSystemPrompt, onValueChange = { editSystemPrompt = it },
                    placeholder = "完整的 system prompt，定义 AI 的角色、行为规则、输出格式...",
                    singleLine = false,
                    modifier = Modifier.heightIn(min = 120.dp),
                    trailing = {
                        IconButton(onClick = { showFullscreenSystemPrompt = true }, modifier = Modifier.size(24.dp)) {
                            Text("⛶", fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        }
                    }
                )
                Text("此内容将作为 system prompt 发送给 AI，支持 Markdown 格式",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp))
            }

            // 多开场白编辑
            CalmSectionLabel("开场白 (选填)")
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
                CalmFilledField(
                    label = "开场白",
                    value = editOpenings.getOrElse(editOpeningIndex) { "" },
                    onValueChange = { newValue ->
                        editOpenings = editOpenings.toMutableList().also {
                            if (editOpeningIndex < it.size) it[editOpeningIndex] = newValue
                        }
                    },
                    placeholder = "输入第 ${editOpeningIndex + 1} 条开场白",
                    singleLine = false,
                    modifier = Modifier.heightIn(min = 40.dp),
                    trailing = {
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
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("保存") }
                OutlinedButton(onClick = {
                    showAddEdit = false
                    editingPreset = null
                }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) {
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
            CalmSectionLabel("内置预设")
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
                CalmSectionLabel("自定义预设", modifier = Modifier.weight(1f))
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
                CalmCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(preset.name, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false))
                                Spacer(Modifier.width(8.dp))
                                CalmBadge(preset.category)
                            }
                            if (preset.description.isNotEmpty()) {
                                Text(
                                    preset.description.take(60) + if (preset.description.length > 60) "…" else "",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                        val isDefault = preset.id == defaultPresetId
                        IconButton(onClick = {
                            defaultPresetId = if (isDefault) "" else preset.id
                            presets.setDefaultPresetId(defaultPresetId)
                        }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Bookmark, if (isDefault) "取消默认" else "设为默认",
                                modifier = Modifier.size(18.dp),
                                tint = if (isDefault) calmToneColors(CalmTone.Warning).second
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
                shape = RoundedCornerShape(14.dp),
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
            shape = RoundedCornerShape(24.dp),
            title = { Text("复制内置预设") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(builtInRolePresets) { builtin ->
                        CalmCard(
                            corner = 16.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    val newPreset = builtin.copy(
                                        id = "custom_${System.currentTimeMillis()}",
                                        isBuiltIn = false
                                    )
                                    customPresets = listOf(newPreset) + customPresets
                                    persistCustomPresets()
                                    showCopyBuiltIn = false
                                    Toast.makeText(context, "已复制「${builtin.name}」", Toast.LENGTH_SHORT).show()
                                }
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
                                CalmBadge("复制", CalmTone.Accent)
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
            shape = RoundedCornerShape(24.dp),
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
            shape = RoundedCornerShape(24.dp),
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




