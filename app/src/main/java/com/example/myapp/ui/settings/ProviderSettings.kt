// 本文件多个子组件各自用到实验性 Material3 / Layout API，
// 逐个函数加 @OptIn 容易漏（漏一个就是编译错误），因此在文件级统一声明。
@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package com.example.myapp.ui.settings

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapp.ApiProtocol
import com.example.myapp.ApiProvider
import com.example.myapp.ModelInfo
import com.example.myapp.ModelMeta
import com.example.myapp.TestResult
import com.example.myapp.fetchModels
import com.example.myapp.metaOf
import com.example.myapp.specFor
import com.example.myapp.testModel
import com.example.myapp.withMeta
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore

// ═══════════════════════════════════════════════════
//  供应商设置（API 提供商管理）
//
//  本文件是从 Screens.kt（已 8441 行）抽出的独立设置模块，
//  原为其中的 `SettingsDrawer`。函数名与参数列表保持逐字不变，
//  因此调用方只需补 import（com.example.myapp.ui.settings.SettingsDrawer）。
//
//  **今后新增供应商相关 UI 请改这里**，不要再往 Screens.kt 里加。
// ═══════════════════════════════════════════════════

private val SuccessGreen = Color(0xFF10B981)
private val DangerRed = Color(0xFFEF4444)

/** 测试并发上限，与抽取前保持一致。 */
private const val TEST_CONCURRENCY = 5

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

    // ── 基础配置：仅这 4 个字段在「保存设置」时落库 ──
    var editName by remember(providerIndex) { mutableStateOf(provider.name) }
    var editBaseUrl by remember(providerIndex) { mutableStateOf(provider.baseUrl) }
    var editApiKey by remember(providerIndex) { mutableStateOf(provider.apiKey) }
    var editProtocol by remember(providerIndex) { mutableStateOf(provider.protocol) }
    var showApiKey by remember { mutableStateOf(false) }

    // ── 模型管理：模型与元数据一律即时落库，不走「保存设置」 ──
    val modelList = provider.models
    var modelSearchQuery by remember { mutableStateOf("") }
    var isFetching by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var testResults by remember { mutableStateOf<List<TestResult>>(emptyList()) }
    var testingJob by remember { mutableStateOf<Job?>(null) }
    var selectedTestModels by remember { mutableStateOf<Set<String>>(emptySet()) }
    var editingModel by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableStateOf(0) }

    /**
     * 保存基础信息。
     *
     * 关键点：只 copy 这 4 个字段，[ApiProvider.models] 与 [ApiProvider.modelMeta]
     * 原样继承自 provider，因此**不会**冲掉刚刚导入或编辑过的模型；
     * 也绝不再做 `editModels.split(",")` 那种把文本框解析回模型的旧逻辑。
     */
    fun saveBaseInfo() {
        onUpdateProvider(
            providerIndex,
            provider.copy(
                name = editName,
                baseUrl = editBaseUrl,
                apiKey = editApiKey,
                protocol = editProtocol
            )
        )
    }

    fun updateModelMeta(model: String, meta: ModelMeta) {
        onUpdateProvider(providerIndex, provider.withMeta(model, meta))
    }

    fun removeModel(model: String) {
        onUpdateProvider(
            providerIndex,
            provider.copy(
                models = provider.models.filter { it != model },
                modelMeta = provider.modelMeta - model
            )
        )
        selectedTestModels = selectedTestModels - model
        if (editingModel == model) editingModel = null
    }

    /**
     * 合并导入：新拉到的模型追加进列表；**已存在的模型保留其现有元数据，绝不覆盖**
     * （用户手填的 enabled / pinned / displayName 等一律不动）。
     * 新增模型按「接口自报 > 内置规格库」的顺序补全元数据。
     */
    fun mergeFetchedModels(fetched: List<ModelInfo>) {
        val keptCount = provider.models.size
        val nextModels = provider.models.toMutableList()
        val nextMeta = provider.modelMeta.toMutableMap()
        var added = 0
        for (info in fetched) {
            val id = info.id.trim()
            if (id.isEmpty() || id in nextModels) continue
            nextModels.add(id)
            added++
            val spec = specFor(id)
            // 规格库的 displayName 恒为空串，所以显示名只可能来自接口自报；
            // 取不到就留空，ModelMeta.title() 会自动回退成模型 id。
            val meta = ModelMeta(
                displayName = info.displayName?.takeIf { it.isNotBlank() }.orEmpty(),
                contextWindow = info.reportedContextWindow ?: spec?.contextWindow ?: 0,
                maxOutputTokens = spec?.maxOutputTokens ?: 0,
                supportsVision = spec?.supportsVision ?: false,
                supportsReasoning = spec?.supportsReasoning ?: false
            )
            // 等于默认值就不落库，与 ApiProvider.withMeta 的精简策略保持一致。
            if (meta != ModelMeta()) nextMeta[id] = meta
        }
        onUpdateProvider(providerIndex, provider.copy(models = nextModels, modelMeta = nextMeta))
        Toast.makeText(context, "新增 $added 个，已保留 $keptCount 个原有配置", Toast.LENGTH_SHORT).show()
    }

    fun startTesting(targets: List<String>) {
        if (targets.isEmpty()) return
        isTesting = true
        testingJob = scope.launch {
            val semaphore = Semaphore(TEST_CONCURRENCY)
            val jobs = targets.map { name ->
                launch {
                    semaphore.acquire()
                    try {
                        val result = testModel(editBaseUrl, editApiKey, name, editProtocol)
                        testResults = testResults + result
                    } finally {
                        semaphore.release()
                    }
                }
            }
            jobs.forEach { it.join() }
            isTesting = false
            testingJob = null
        }
    }

    val filteredModels = if (modelSearchQuery.isEmpty()) modelList
    else modelList.filter { it.contains(modelSearchQuery, ignoreCase = true) }

    // 勾选集合按模型 id 保存；过滤掉已被删除的 id，避免索引错位导致测错模型。
    val activeTestSelection = selectedTestModels.filter { it in modelList }.toSet()

    Column(modifier = Modifier.fillMaxSize()) {
        ProviderTopBar(onClose = onClose)

        ProviderChips(
            providers = providers,
            providerIndex = providerIndex,
            onProviderIndexChange = onProviderIndexChange,
            onAddProvider = onAddProvider
        )

        Spacer(Modifier.height(12.dp))
        Divider()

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
                    text = {
                        Text(
                            title, fontSize = 13.sp,
                            fontWeight = if (selectedTab == index) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    selectedContentColor = MaterialTheme.colorScheme.primary,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            }
        }

        when (selectedTab) {
            0 -> BasicConfigTab(
                editName = editName,
                onNameChange = { editName = it },
                editBaseUrl = editBaseUrl,
                onBaseUrlChange = { editBaseUrl = it },
                editApiKey = editApiKey,
                onApiKeyChange = { editApiKey = it },
                showApiKey = showApiKey,
                onToggleApiKeyVisible = { showApiKey = !showApiKey },
                editProtocol = editProtocol,
                onProtocolChange = { editProtocol = it },
                canDelete = providers.size > 1,
                onSave = {
                    saveBaseInfo()
                    Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
                },
                onDelete = { onDeleteProvider(providerIndex) }
            )

            1 -> Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                ModelSearchField(query = modelSearchQuery, onQueryChange = { modelSearchQuery = it })

                Spacer(Modifier.height(8.dp))

                ModelActionBar(
                    isFetching = isFetching,
                    isTesting = isTesting,
                    selectedCount = activeTestSelection.size,
                    onFetch = {
                        if (editBaseUrl.isBlank() || editApiKey.isBlank()) {
                            Toast.makeText(context, "请先填写 Base URL 和 API Key", Toast.LENGTH_SHORT).show()
                        } else {
                            isFetching = true
                            scope.launch {
                                val result = fetchModels(editBaseUrl, editApiKey, editProtocol)
                                isFetching = false
                                result
                                    .onSuccess { infos -> mergeFetchedModels(infos) }
                                    .onFailure { e ->
                                        Toast.makeText(
                                            context,
                                            e.message ?: "获取模型失败",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                            }
                        }
                    },
                    onTest = {
                        if (editBaseUrl.isBlank() || editApiKey.isBlank()) {
                            Toast.makeText(context, "请先填写 Base URL 和 API Key", Toast.LENGTH_SHORT).show()
                        } else if (activeTestSelection.isEmpty()) {
                            Toast.makeText(context, "请先选择要测试的模型", Toast.LENGTH_SHORT).show()
                        } else {
                            testResults = emptyList()
                            startTesting(modelList.filter { it in activeTestSelection })
                        }
                    },
                    onStop = {
                        testingJob?.cancel()
                        isTesting = false
                        testingJob = null
                    }
                )

                Spacer(Modifier.height(8.dp))

                ModelListHeader(
                    totalCount = modelList.size,
                    filteredCount = filteredModels.size,
                    onSelectAll = { selectedTestModels = activeTestSelection + filteredModels },
                    onInvertSelection = {
                        val visible = filteredModels.toSet()
                        selectedTestModels = (activeTestSelection - visible) + (visible - activeTestSelection)
                    }
                )

                TestSummaryBar(
                    testResults = testResults,
                    isTesting = isTesting,
                    onRetryFailed = { failed ->
                        testResults = testResults.filter { it.success }
                        startTesting(failed)
                    }
                )

                Spacer(Modifier.height(6.dp))

                Box(modifier = Modifier.weight(1f)) {
                    if (filteredModels.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                "暂无模型\n点击「获取模型」从 API 拉取", fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            itemsIndexed(filteredModels, key = { _, name -> name }) { _, modelName ->
                                val modelIdx = modelList.indexOf(modelName)
                                ModelRow(
                                    modelName = modelName,
                                    meta = provider.metaOf(modelName),
                                    testResult = testResults.find { it.model == modelName },
                                    checkedForTest = modelName in activeTestSelection,
                                    isChatModel = modelIdx == modelIndex,
                                    onToggleTest = {
                                        val isSelectedForTest = modelName in activeTestSelection
                                        if (isSelectedForTest) {
                                            selectedTestModels = activeTestSelection - modelName
                                        } else {
                                            selectedTestModels = activeTestSelection + modelName
                                            // 抽取前的行为：首次勾选测试时顺带把该模型设为当前模型；停用的模型不抢。
                                            if (modelIdx >= 0 && modelIdx != modelIndex &&
                                                provider.metaOf(modelName).enabled
                                            ) {
                                                onModelIndexChange(modelIdx)
                                            }
                                        }
                                    },
                                    onSelectAsChat = { if (modelIdx >= 0) onModelIndexChange(modelIdx) },
                                    onToggleEnabled = { checked ->
                                        updateModelMeta(modelName, provider.metaOf(modelName).copy(enabled = checked))
                                    },
                                    onTogglePinned = {
                                        val meta = provider.metaOf(modelName)
                                        updateModelMeta(modelName, meta.copy(pinned = !meta.pinned))
                                    },
                                    onEdit = { editingModel = modelName },
                                    onDelete = { removeModel(modelName) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingModel?.let { modelName ->
        val editingIndex = modelList.indexOf(modelName)
        // 模型可能在弹窗打开期间被删掉，这里兜底避免写回已不存在的模型。
        if (editingIndex >= 0) {
            ModelEditDialog(
                modelId = modelName,
                initialMeta = provider.metaOf(modelName),
                onDismiss = { editingModel = null },
                onConfirm = { meta ->
                    updateModelMeta(modelName, meta)
                    editingModel = null
                }
            )
        }
    }
}

// ─── 顶部标题栏 ──────────────────────────────────────

@Composable
private fun ProviderTopBar(onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Cloud, null,
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text("API 设置", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        IconButton(onClick = onClose) { Icon(Icons.Default.Close, "关闭") }
    }
}

// ─── 提供商 chips ────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderChips(
    providers: List<ApiProvider>,
    providerIndex: Int,
    onProviderIndexChange: (Int) -> Unit,
    onAddProvider: () -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(
            "提供商", fontSize = 11.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            providers.forEachIndexed { index, p ->
                ProviderChip(
                    name = p.name,
                    selected = index == providerIndex,
                    onClick = { onProviderIndexChange(index) }
                )
            }
            AddProviderChip(onClick = onAddProvider)
        }
    }
}

@Composable
private fun ProviderChip(name: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                name.ifEmpty { "未命名" }, fontSize = 12.sp,
                color = if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AddProviderChip(onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
        modifier = Modifier.clickable { onClick() }
    ) {
        Icon(
            Icons.Default.Add, "添加",
            modifier = Modifier.padding(8.dp).size(16.dp),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

// ─── Tab 1：基本配置 ─────────────────────────────────

@Composable
private fun BasicConfigTab(
    editName: String,
    onNameChange: (String) -> Unit,
    editBaseUrl: String,
    onBaseUrlChange: (String) -> Unit,
    editApiKey: String,
    onApiKeyChange: (String) -> Unit,
    showApiKey: Boolean,
    onToggleApiKeyVisible: () -> Unit,
    editProtocol: ApiProtocol,
    onProtocolChange: (ApiProtocol) -> Unit,
    canDelete: Boolean,
    onSave: () -> Unit,
    onDelete: () -> Unit
) {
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
                    Icon(
                        Icons.Default.Info, null,
                        modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("连接信息", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedTextField(
                    value = editName, onValueChange = onNameChange,
                    label = { Text("名称") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = editBaseUrl, onValueChange = onBaseUrlChange,
                    label = { Text("Base URL") },
                    placeholder = { Text("https://api.example.com") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = editApiKey, onValueChange = onApiKeyChange,
                    label = { Text("API Key") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = onToggleApiKeyVisible, modifier = Modifier.size(32.dp)) {
                            Icon(
                                if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null, modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                )
                ProtocolSelector(protocol = editProtocol, onProtocolChange = onProtocolChange)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = onSave,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("保存设置", fontSize = 13.sp)
            }
            if (canDelete) {
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed)
                ) {
                    Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp), tint = DangerRed)
                    Spacer(Modifier.width(6.dp))
                    Text("删除此提供商", fontSize = 13.sp)
                }
            }
        }
    }
}

/** API 协议选择。用 OutlinedButton + DropdownMenu（项目里已有同款写法）以避免老版本 Compose 的实验性 API。 */
@Composable
private fun ProtocolSelector(protocol: ApiProtocol, onProtocolChange: (ApiProtocol) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            "API 协议", fontSize = 11.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
        Spacer(Modifier.height(6.dp))
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth().testTag("protocol-selector"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    protocol.label, fontSize = 13.sp,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Start
                )
                Icon(Icons.Default.KeyboardArrowDown, null, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                ApiProtocol.values().forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(option.label, fontSize = 13.sp)
                                Text(
                                    option.hint, fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                )
                            }
                        },
                        onClick = {
                            onProtocolChange(option)
                            expanded = false
                        }
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            protocol.hint, fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
    }
}

// ─── Tab 2：模型管理 ─────────────────────────────────

@Composable
private fun ModelSearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("搜索模型...", fontSize = 13.sp) },
        leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
        shape = RoundedCornerShape(12.dp),
        colors = TextFieldDefaults.outlinedTextFieldColors(
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        ),
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Clear, null, modifier = Modifier.size(18.dp))
                }
            }
        } else null
    )
}

@Composable
private fun ModelActionBar(
    isFetching: Boolean,
    isTesting: Boolean,
    selectedCount: Int,
    onFetch: () -> Unit,
    onTest: () -> Unit,
    onStop: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = onFetch,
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
                onClick = onTest,
                modifier = Modifier.weight(1f),
                enabled = !isTesting && selectedCount > 0,
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text("测试($selectedCount)", fontSize = 12.sp)
            }
        }

        if (isTesting) {
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onStop,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp), tint = DangerRed)
                Spacer(Modifier.width(4.dp))
                Text("停止测试", fontSize = 12.sp, color = DangerRed)
            }
        }
    }
}

@Composable
private fun ModelListHeader(
    totalCount: Int,
    filteredCount: Int,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "共 $totalCount 个模型", fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        )
        if (filteredCount < totalCount) {
            Text(
                " · 筛选 $filteredCount 个", fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            )
        }
        Spacer(Modifier.weight(1f))
        TextButton(
            onClick = onSelectAll,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) { Text("全选", fontSize = 11.sp) }
        TextButton(
            onClick = onInvertSelection,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) { Text("反选", fontSize = 11.sp) }
    }
}

@Composable
private fun TestSummaryBar(
    testResults: List<TestResult>,
    isTesting: Boolean,
    onRetryFailed: (List<String>) -> Unit
) {
    if (testResults.isEmpty()) return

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
                    onClick = { onRetryFailed(failedModels) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("重试失败(${failedModels.size})", fontSize = 11.sp, color = DangerRed)
                }
            }
        }
    }
}

/** 上下文窗口短格式：1024 进制，>=1M 显示 1M，否则显示 NK。 */
private fun formatContextWindow(tokens: Int): String {
    if (tokens <= 0) return ""
    val oneM = 1024 * 1024
    return if (tokens >= oneM) {
        val m = tokens.toDouble() / oneM
        if (m % 1.0 == 0.0) "${m.toInt()}M" else String.format("%.1fM", m)
    } else {
        val k = tokens.toDouble() / 1024
        if (k % 1.0 == 0.0) "${k.toInt()}K" else String.format("%.0fK", k)
    }
}

/** 小圆角徽章（10sp）。 */
@Composable
private fun MetaBadge(text: String, tint: Color) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = tint.copy(alpha = 0.12f)
    ) {
        Text(
            text,
            fontSize = 10.sp,
            color = tint,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

/**
 * 模型行的徽章区。
 *
 * 只在确实知道能力时才显示徽章：上下文窗口 > 0 才显示窗口；
 * 视觉 / 推理各自为真才显示。**三项都未知时不显示任何徽章**
 * （未知不等于不支持，所以不写"纯文本"之类的字样）。
 * 停用的模型在此处用灰字标「已停用」。
 */
@Composable
private fun ModelMetaBadges(meta: ModelMeta, enabled: Boolean) {
    val muting = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    val contextLabel = formatContextWindow(meta.contextWindow)
    val hasBadge = contextLabel.isNotEmpty() || meta.supportsVision || meta.supportsReasoning
    if (!hasBadge && enabled) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(top = 3.dp)
    ) {
        if (contextLabel.isNotEmpty()) MetaBadge(contextLabel, MaterialTheme.colorScheme.primary)
        if (meta.supportsVision) MetaBadge("视觉", SuccessGreen)
        if (meta.supportsReasoning) MetaBadge("推理", MaterialTheme.colorScheme.tertiary)
        if (!enabled) Text("已停用", fontSize = 10.sp, color = muting)
    }
}

/**
 * 单行模型。
 *
 * 首行：勾选框（参与批量测试）/ 标题与徽章 / 测试结果 / 当前使用的箭头或对勾。
 * 次行右对齐：置顶、编辑、删除与启用开关（放在次行是为了窄屏上不把标题挤没）。
 */
@Composable
private fun ModelRow(
    modelName: String,
    meta: ModelMeta,
    testResult: TestResult?,
    checkedForTest: Boolean,
    isChatModel: Boolean,
    onToggleTest: () -> Unit,
    onSelectAsChat: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onTogglePinned: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    // 停用的模型不显示为「当前使用」，整行降低不透明度。
    val showAsCurrent = isChatModel && meta.enabled
    val rowAlpha = if (meta.enabled) 1f else 0.45f
    val mutedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = when {
            testResult?.success == true -> SuccessGreen.copy(alpha = 0.08f)
            testResult?.success == false -> DangerRed.copy(alpha = 0.08f)
            showAsCurrent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        },
        border = when {
            showAsCurrent -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            checkedForTest -> BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
            else -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (meta.enabled) onSelectAsChat() }
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .alpha(rowAlpha)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = checkedForTest,
                    onCheckedChange = { onToggleTest() },
                    modifier = Modifier.size(20.dp),
                    colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        meta.title(modelName), fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (showAsCurrent) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    if (meta.displayName.isNotBlank() && meta.displayName != modelName) {
                        Text(
                            modelName, fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    ModelMetaBadges(meta = meta, enabled = meta.enabled)
                    if (showAsCurrent) {
                        Text(
                            "当前使用", fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        )
                    }
                }
                if (testResult != null) {
                    Spacer(Modifier.width(6.dp))
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.widthIn(max = 96.dp)
                    ) {
                        Text(
                            if (testResult.success) "✓ 通过 ${testResult.latencyMs}ms" else "✗ 失败",
                            fontSize = 11.sp,
                            color = if (testResult.success) SuccessGreen else DangerRed,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            testResult.message, fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    if (showAsCurrent) Icons.Default.Check else Icons.Default.KeyboardArrowRight,
                    null,
                    modifier = Modifier.size(18.dp),
                    tint = if (showAsCurrent) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onTogglePinned, modifier = Modifier.size(30.dp)) {
                    Icon(
                        if (meta.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (meta.pinned) "取消置顶" else "置顶",
                        modifier = Modifier.size(16.dp),
                        tint = if (meta.pinned) MaterialTheme.colorScheme.primary else mutedColor
                    )
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(30.dp).testTag("model-edit-$modelName")) {
                    Icon(
                        Icons.Default.Edit, contentDescription = "编辑",
                        modifier = Modifier.size(16.dp), tint = mutedColor
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Default.Delete, contentDescription = "移除",
                        modifier = Modifier.size(16.dp), tint = mutedColor
                    )
                }
                Switch(
                    checked = meta.enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("model-enabled-$modelName")
                )
            }
        }
    }
}

// ─── 单模型编辑弹窗 ──────────────────────────────────

@Composable
private fun ModelEditDialog(
    modelId: String,
    initialMeta: ModelMeta,
    onDismiss: () -> Unit,
    onConfirm: (ModelMeta) -> Unit
) {
    val context = LocalContext.current
    var displayName by remember(modelId) { mutableStateOf(initialMeta.displayName) }
    var contextWindowText by remember(modelId) {
        mutableStateOf(if (initialMeta.contextWindow > 0) initialMeta.contextWindow.toString() else "")
    }
    var maxOutputText by remember(modelId) {
        mutableStateOf(if (initialMeta.maxOutputTokens > 0) initialMeta.maxOutputTokens.toString() else "")
    }
    var supportsVision by remember(modelId) { mutableStateOf(initialMeta.supportsVision) }
    var supportsReasoning by remember(modelId) { mutableStateOf(initialMeta.supportsReasoning) }
    var enabled by remember(modelId) { mutableStateOf(initialMeta.enabled) }
    var pinned by remember(modelId) { mutableStateOf(initialMeta.pinned) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("编辑模型", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    modelId, fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = displayName, onValueChange = { displayName = it },
                    label = { Text("显示名称") },
                    placeholder = { Text(modelId) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = contextWindowText,
                    onValueChange = { input -> contextWindowText = input.filter { it.isDigit() } },
                    label = { Text("上下文窗口 (tokens)") },
                    placeholder = { Text("留空 = 未知") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = maxOutputText,
                    onValueChange = { input -> maxOutputText = input.filter { it.isDigit() } },
                    label = { Text("最大输出 token") },
                    placeholder = { Text("留空 = 未知") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                // 注意：tag 是最后一个参数，因此这里必须用命名参数传 onCheckedChange，
                // 否则尾随 lambda 语法不成立（Kotlin 只允许最后一个「函数类型」参数吃尾随 lambda）。
                CheckRow("支持图片", supportsVision, onCheckedChange = { supportsVision = it }, tag = "check-vision")
                CheckRow("推理模型", supportsReasoning, onCheckedChange = { supportsReasoning = it }, tag = "check-reasoning")
                CheckRow("启用（出现在模型选择器）", enabled, onCheckedChange = { enabled = it }, tag = "check-enabled")
                CheckRow("置顶", pinned, onCheckedChange = { pinned = it }, tag = "check-pinned")

                OutlinedButton(
                    onClick = {
                        val spec = specFor(modelId)
                        if (spec == null) {
                            Toast.makeText(
                                context,
                                "内置规格库没有收录该模型，请手动填写",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            if (spec.displayName.isNotBlank()) displayName = spec.displayName
                            contextWindowText =
                                if (spec.contextWindow > 0) spec.contextWindow.toString() else ""
                            maxOutputText =
                                if (spec.maxOutputTokens > 0) spec.maxOutputTokens.toString() else ""
                            supportsVision = spec.supportsVision
                            supportsReasoning = spec.supportsReasoning
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("从内置规格库重填", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        ModelMeta(
                            displayName = displayName.trim(),
                            contextWindow = contextWindowText.toIntOrNull() ?: 0,
                            maxOutputTokens = maxOutputText.toIntOrNull() ?: 0,
                            supportsVision = supportsVision,
                            supportsReasoning = supportsReasoning,
                            enabled = enabled,
                            pinned = pinned
                        )
                    )
                }
            ) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, tag: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.size(20.dp).testTag(tag),
            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
        )
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 13.sp)
    }
}
