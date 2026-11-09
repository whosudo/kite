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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapp.ApiKeyEntry
import com.example.myapp.ApiProtocol
import com.example.myapp.ApiProvider
import com.example.myapp.KeyRotationPolicy
import com.example.myapp.KeyStat
import com.example.myapp.KeyStats
import com.example.myapp.KeyStatus
import com.example.myapp.KeyStrategy
import com.example.myapp.ModelInfo
import com.example.myapp.ModelMeta
import com.example.myapp.TestResult
import com.example.myapp.ThinkingStyle
import com.example.myapp.compactContextLabel
import com.example.myapp.effectiveKeys
import com.example.myapp.KeyAttempt
import com.example.myapp.fetchModels
import com.example.myapp.fetchModelsAttempt
import com.example.myapp.formatTimeAgo
import com.example.myapp.hasAnyKey
import com.example.myapp.metaOf
import com.example.myapp.newKeyId
import com.example.myapp.pickKey
import com.example.myapp.specFor
import com.example.myapp.testApiKey
import com.example.myapp.testModel
import com.example.myapp.withKeys
import com.example.myapp.withKeyRotation
import com.example.myapp.withMeta
import com.example.myapp.ui.components.CalmBadge
import com.example.myapp.ui.components.CalmCard
import com.example.myapp.ui.components.CalmChip
import com.example.myapp.ui.components.CalmFilledField
import com.example.myapp.ui.components.CalmSectionLabel
import com.example.myapp.ui.components.CalmSegmented
import com.example.myapp.ui.components.CalmTone
import com.example.myapp.ui.components.calmToneColors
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
//
//  结构：3 个 tab ——「基本配置」/「模型管理」/「密钥」。
//  模型与密钥一律**即时落库**（走 onUpdateProvider），只有基本配置那 3 个字段
//  要按「保存设置」。
// ═══════════════════════════════════════════════════


/** 测试并发上限，与抽取前保持一致。 */
private const val TEST_CONCURRENCY = 5

/** 懒体检间隔：距上次体检超过这个时长，进入「密钥」tab 时静默重测一次。 */
private const val KEY_CHECK_INTERVAL_MS = 30 * 60 * 1000L

/** 模型列表的筛选维度。 */
private enum class ModelFilter(val label: String, val key: String) {
    ALL("全部", "all"),
    ENABLED("已启用", "enabled"),
    DISABLED("已停用", "disabled"),
    NO_META("无元数据", "nometa")
}

/** 模型列表的排序维度。 */
private enum class ModelSort(val label: String, val key: String) {
    PINNED("置顶优先", "pinned"),
    NAME("名称", "name"),
    CONTEXT("上下文窗口", "context")
}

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

    // 撤销 / 批量这类**异步**操作必须读「当前最新」的 provider：
    // 回调里捕获的 provider 是本次组合的快照，若直接用它，撤销时会把
    // 这期间发生的其他改动（比如又删了一个模型）整体覆盖掉。
    val latestProvider = rememberUpdatedState(provider)

    var selectedTab by remember { mutableStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    // ── 基础配置：仅这 3 个字段在「保存设置」时落库 ──
    var editName by remember(providerIndex) { mutableStateOf(provider.name) }
    var editBaseUrl by remember(providerIndex) { mutableStateOf(provider.baseUrl) }
    var editProtocol by remember(providerIndex) { mutableStateOf(provider.protocol) }
    // 思考参数方言：大多数情况 AUTO 就够，遇到「开关不生效」的网关再手动指定
    var editThinkingStyle by remember(providerIndex) { mutableStateOf(provider.thinkingStyle) }

    // ── 模型管理：模型与元数据一律即时落库，不走「保存设置」 ──
    val modelList = provider.models
    var modelSearchQuery by remember { mutableStateOf("") }
    var isFetching by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var testResults by remember { mutableStateOf<List<TestResult>>(emptyList()) }
    var testingJob by remember { mutableStateOf<Job?>(null) }
    var selectedTestModels by remember { mutableStateOf<Set<String>>(emptySet()) }
    var editingModel by remember { mutableStateOf<String?>(null) }
    var selectMode by remember { mutableStateOf(false) }
    var modelFilter by remember { mutableStateOf(ModelFilter.ALL) }
    var modelSort by remember { mutableStateOf(ModelSort.PINNED) }
    var pendingDeleteModel by remember { mutableStateOf<String?>(null) }
    var pendingBatchDelete by remember { mutableStateOf(false) }

    // ── 密钥：状态存 KeyStats（独立落盘），界面靠 keyTick 手动触发刷新 ──
    val keyEntries = provider.effectiveKeys()
    var keyTesting by remember { mutableStateOf(false) }
    var keyProgress by remember { mutableStateOf(0 to 0) }
    var keyTick by remember { mutableStateOf(0) }
    var keyTestJob by remember { mutableStateOf<Job?>(null) }
    var editingKey by remember { mutableStateOf<ApiKeyEntry?>(null) }
    var addingKey by remember { mutableStateOf(false) }
    // 新增密钥的 id 必须**在打开弹窗时生成一次**：若写成 `ApiKeyEntry(id = newKeyId())`
    // 直接传进弹窗，每次重组都会换一个新 id，弹窗里的 remember(id) 就会把已输入的内容清掉。
    var addingKeyId by remember { mutableStateOf("") }
    var pendingDeleteKey by remember { mutableStateOf<ApiKeyEntry?>(null) }

    /**
     * 保存基础信息。
     *
     * 关键点：只 copy 这 4 个字段，[ApiProvider.models]、[ApiProvider.modelMeta]、
     * [ApiProvider.keys] / [ApiProvider.apiKey] 全部原样继承自 provider，因此**不会**
     * 冲掉刚刚导入或编辑过的模型，也不会把多密钥的镜像字段写坏。
     */
    fun saveBaseInfo() {
        onUpdateProvider(
            providerIndex,
            provider.copy(
                name = editName,
                baseUrl = editBaseUrl,
                protocol = editProtocol,
                thinkingStyle = editThinkingStyle
            )
        )
    }

    fun updateModelMeta(model: String, meta: ModelMeta) {
        onUpdateProvider(providerIndex, provider.withMeta(model, meta))
    }

    /** 从当前生效的密钥列表出发写回（避免 `keys` 为空时把旧单密钥挤掉）。 */
    fun applyKeys(next: List<ApiKeyEntry>) {
        onUpdateProvider(providerIndex, latestProvider.value.withKeys(next))
    }

    /** 恢复一批「(原始下标, 模型 id)」及其元数据，用于 Snackbar 撤销。 */
    fun restoreModels(entries: List<Pair<Int, String>>, metas: Map<String, ModelMeta>) {
        val cur = latestProvider.value
        val next = cur.models.toMutableList()
        entries.sortedBy { it.first }.forEach { (idx, model) ->
            if (model !in next) next.add(idx.coerceIn(0, next.size), model)
        }
        var nextMeta = cur.modelMeta
        metas.forEach { (k, v) -> if (v != ModelMeta()) nextMeta = nextMeta + (k to v) }
        onUpdateProvider(providerIndex, cur.copy(models = next, modelMeta = nextMeta))
    }

    /** 删除一个模型（含元数据），并给出带「撤销」的 Snackbar。 */
    fun removeModelWithUndo(model: String) {
        val before = latestProvider.value
        val displayName = before.metaOf(model).title(model)
        val index = before.models.indexOf(model)
        if (index < 0) return
        val meta = before.modelMeta[model]
        onUpdateProvider(
            providerIndex,
            before.copy(
                models = before.models.filter { it != model },
                modelMeta = before.modelMeta - model
            )
        )
        selectedTestModels = selectedTestModels - model
        if (editingModel == model) editingModel = null
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "已删除 $displayName",
                actionLabel = "撤销",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                restoreModels(listOf(index to model), if (meta != null) mapOf(model to meta) else emptyMap())
            }
        }
    }

    /** 批量删除（同样可撤销）。 */
    fun removeModelsWithUndo(models: List<String>) {
        val before = latestProvider.value
        val entries = models.mapNotNull { m -> before.models.indexOf(m).takeIf { it >= 0 }?.let { it to m } }
        if (entries.isEmpty()) return
        val metas = entries.mapNotNull { (_, m) -> before.modelMeta[m]?.let { m to it } }.toMap()
        val removed = entries.map { it.second }.toSet()
        onUpdateProvider(
            providerIndex,
            before.copy(
                models = before.models.filter { it !in removed },
                modelMeta = before.modelMeta.filterKeys { it !in removed }
            )
        )
        selectedTestModels = selectedTestModels - removed
        if (editingModel in removed) editingModel = null
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "已删除 ${entries.size} 个模型",
                actionLabel = "撤销",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) restoreModels(entries, metas)
        }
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

    /** 模型连通性测试（并发 [TEST_CONCURRENCY]；每条都走密钥轮换，坏 key 会自动换下一条）。 */
    fun startTesting(targets: List<String>) {
        if (targets.isEmpty()) return
        if (!provider.hasAnyKey()) {
            Toast.makeText(context, "请先添加 API Key", Toast.LENGTH_SHORT).show()
            return
        }
        isTesting = true
        testingJob = scope.launch {
            val semaphore = Semaphore(TEST_CONCURRENCY)
            val jobs = targets.map { name ->
                launch {
                    semaphore.acquire()
                    try {
                        // testModel 只回 success/message（没有状态码），所以失败一律按"瞬时故障"处理：
                        // 换下一条 key 重试，但不会把 key 判成永久失效（那是密钥页「测试全部」的职责）。
                        val attempt = withKeyRotation(provider) { key ->
                            val started = System.currentTimeMillis()
                            val r = testModel(editBaseUrl, key, name, editProtocol)
                            KeyAttempt(
                                payload = r,
                                success = r.success,
                                httpCode = if (r.success) 200 else 0,
                                error = if (r.success) "" else r.message,
                                latencyMs = if (r.latencyMs > 0) r.latencyMs else System.currentTimeMillis() - started
                            )
                        }
                        testResults = testResults + (attempt.payload ?: TestResult(name, false, attempt.error))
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

    /**
     * 密钥体检。逐个串行跑（避免一次开太多连接），每条结果都按
     * [KeyRotationPolicy.onChecked] 落进 [KeyStats]。
     *
     * @param silent 懒体检：不弹提示、不阻塞任何 UI。
     */
    fun testKeys(targets: List<ApiKeyEntry>, silent: Boolean) {
        if (targets.isEmpty() || keyTesting) return
        keyTesting = true
        keyProgress = 0 to targets.size
        keyTestJob = scope.launch {
            var ok = 0
            var done = 0
            for (entry in targets) {
                val attempt = testApiKey(provider.baseUrl, entry.key, provider.protocol)
                KeyStats.put(
                    entry.id,
                    KeyRotationPolicy.onChecked(
                        KeyStats.of(entry.id), attempt.success, attempt.error,
                        attempt.latencyMs, System.currentTimeMillis(),
                        httpCode = attempt.httpCode
                    )
                )
                if (attempt.success) ok++
                done++
                keyProgress = done to targets.size
                // KeyStats 不是 Compose 状态，改完手动触发一次重组
                keyTick++
            }
            keyTesting = false
            keyTestJob = null
            if (!silent) {
                snackbarHostState.showSnackbar("测试完成：$ok/${targets.size} 个可用")
            }
        }
    }

    // 勾选集合按模型 id 保存；过滤掉已被删除的 id，避免索引错位导致测错模型。
    val activeTestSelection = selectedTestModels.filter { it in modelList }.toSet()

    val visibleModels = modelList.filter { model ->
        (modelSearchQuery.isBlank() || model.contains(modelSearchQuery.trim(), ignoreCase = true)) &&
            when (modelFilter) {
                ModelFilter.ALL -> true
                ModelFilter.ENABLED -> provider.metaOf(model).enabled
                ModelFilter.DISABLED -> !provider.metaOf(model).enabled
                ModelFilter.NO_META -> !provider.metaOf(model).isKnown()
            }
    }
    val sortedModels = when (modelSort) {
        ModelSort.PINNED -> visibleModels.sortedByDescending { if (provider.metaOf(it).pinned) 1 else 0 }
        ModelSort.NAME -> visibleModels.sortedBy { it.lowercase() }
        ModelSort.CONTEXT -> visibleModels.sortedByDescending { provider.metaOf(it).contextWindow }
    }

    // 按「当前使用 / 已启用 / 已停用」分组。组标题带数量，避免与行内的
    // 「已停用」徽章撞成同名节点（文案精确匹配的测试会因此变成多节点）。
    val currentModelName = modelList.getOrNull(modelIndex)?.takeIf { provider.metaOf(it).enabled }
    val modelGroups = mutableListOf<Pair<String, List<String>>>()
    if (currentModelName != null && currentModelName in sortedModels) {
        modelGroups.add("当前使用" to listOf(currentModelName))
    }
    val enabledGroup = sortedModels.filter { it != currentModelName && provider.metaOf(it).enabled }
    if (enabledGroup.isNotEmpty()) modelGroups.add("已启用" to enabledGroup)
    val disabledGroup = sortedModels.filter { !provider.metaOf(it).enabled }
    if (disabledGroup.isNotEmpty()) modelGroups.add("已停用" to disabledGroup)

    // 基本配置 tab 的密钥摘要
    val keySummary = if (!provider.hasAnyKey()) {
        "未配置密钥"
    } else {
        val stats = keyEntries.map { KeyStats.of(it.id) }
        val usable = stats.count { KeyRotationPolicy.isUsable(it, System.currentTimeMillis()) }
        "已配置 ${stats.size} 个密钥 · $usable 个可用"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ProviderTopBar(onClose = onClose)

            ProviderChips(
                providers = providers,
                providerIndex = providerIndex,
                onProviderIndexChange = onProviderIndexChange,
                onAddProvider = onAddProvider
            )

            Spacer(Modifier.height(12.dp))

            TaggedSegmented(
                options = listOf("基本配置", "模型管理", "密钥"),
                selectedIndex = selectedTab,
                tags = List(3) { "tab-$it" },
                onSelect = { selectedTab = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )

            Spacer(Modifier.height(12.dp))

            when (selectedTab) {
                0 -> BasicConfigTab(
                    editName = editName,
                    onNameChange = { editName = it },
                    editBaseUrl = editBaseUrl,
                    onBaseUrlChange = { editBaseUrl = it },
                    editProtocol = editProtocol,
                    onProtocolChange = { editProtocol = it },
                    editThinkingStyle = editThinkingStyle,
                    onThinkingStyleChange = { editThinkingStyle = it },
                    keySummary = keySummary,
                    onManageKeys = { selectedTab = 2 },
                    canDelete = providers.size > 1,
                    onSave = {
                        saveBaseInfo()
                        Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
                    },
                    onDelete = { onDeleteProvider(providerIndex) }
                )

                1 -> Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(10.dp))

                    if (selectMode) {
                        // 多选模式：顶部换成「已选 N 项 / 全选 / 取消」
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "已选 ${activeTestSelection.size} 项",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("model-selected-count")
                            )
                            Spacer(Modifier.weight(1f))
                            TextButton(
                                onClick = { selectedTestModels = activeTestSelection + visibleModels },
                                modifier = Modifier.testTag("model-select-all"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) { Text("全选", fontSize = 12.sp) }
                            TextButton(
                                onClick = {
                                    selectMode = false
                                    selectedTestModels = emptySet()
                                },
                                modifier = Modifier.testTag("model-select-cancel"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) { Text("取消", fontSize = 12.sp) }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                ModelSearchField(query = modelSearchQuery, onQueryChange = { modelSearchQuery = it })
                            }
                            Spacer(Modifier.width(6.dp))
                            OutlinedButton(
                                onClick = {
                                    if (editBaseUrl.isBlank() || !provider.hasAnyKey()) {
                                        Toast.makeText(context, "请先填写 Base URL 和 API Key", Toast.LENGTH_SHORT).show()
                                    } else {
                                        isFetching = true
                                        scope.launch {
                                            // 走密钥轮换：第一条 key 若是坏的（401/429/5xx），自动换下一条重试。
                                            // 只用 pickKey() 会固定在第一条"看起来可用"的 key 上失败——实测踩过：
                                            // 「坏 key 在前、好 key 在后」时点获取模型一直 401，一个模型都拉不到。
                                            val attempt = withKeyRotation(provider) { key ->
                                                fetchModelsAttempt(editBaseUrl, key, editProtocol)
                                            }
                                            isFetching = false
                                            val infos = attempt.payload
                                            if (attempt.success && infos != null) {
                                                mergeFetchedModels(infos)
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    attempt.error.ifBlank { "获取模型失败" },
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                    }
                                },
                                enabled = !isFetching,
                                modifier = Modifier.height(38.dp).testTag("model-fetch"),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                            ) {
                                if (isFetching) {
                                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Cloud, null, modifier = Modifier.size(15.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("获取模型", fontSize = 12.sp)
                            }
                            TextButton(
                                onClick = { selectMode = true },
                                modifier = Modifier.testTag("model-select-mode"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) { Text("选择", fontSize = 12.sp) }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    ModelFilterBar(
                        filter = modelFilter,
                        sort = modelSort,
                        onFilterChange = { modelFilter = it },
                        onSortChange = { modelSort = it }
                    )

                    if (selectMode) {
                        Spacer(Modifier.height(6.dp))
                        ModelSelectionBar(
                            selectedCount = activeTestSelection.size,
                            isTesting = isTesting,
                            onTest = {
                                testResults = emptyList()
                                startTesting(modelList.filter { it in activeTestSelection })
                            },
                            onEnable = {
                                activeTestSelection.forEach { m ->
                                    updateModelMeta(m, provider.metaOf(m).copy(enabled = true))
                                }
                            },
                            onDisable = {
                                activeTestSelection.forEach { m ->
                                    updateModelMeta(m, provider.metaOf(m).copy(enabled = false))
                                }
                            },
                            onRemove = { if (activeTestSelection.isNotEmpty()) pendingBatchDelete = true }
                        )
                    }

                    TestSummaryBar(
                        testResults = testResults,
                        isTesting = isTesting,
                        onStop = {
                            testingJob?.cancel()
                            isTesting = false
                            testingJob = null
                        },
                        onRetryFailed = { failed ->
                            testResults = testResults.filter { it.success }
                            startTesting(failed)
                        }
                    )

                    Spacer(Modifier.height(4.dp))

                    Box(modifier = Modifier.weight(1f)) {
                        if (sortedModels.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    if (modelList.isEmpty()) "暂无模型\n点击「获取模型」从 API 拉取"
                                    else "没有符合筛选条件的模型",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                contentPadding = PaddingValues(bottom = 12.dp)
                            ) {
                                modelGroups.forEach { (title, models) ->
                                    item(key = "group:$title") { ModelGroupHeader(title = title, count = models.size) }
                                    items(models, key = { it }) { modelName ->
                                        val modelIdx = modelList.indexOf(modelName)
                                        ModelRow(
                                            modelName = modelName,
                                            meta = provider.metaOf(modelName),
                                            testResult = testResults.find { it.model == modelName },
                                            selectMode = selectMode,
                                            selectedForTest = modelName in activeTestSelection,
                                            isChatModel = modelIdx == modelIndex,
                                            onToggleSelect = {
                                                selectedTestModels =
                                                    if (modelName in activeTestSelection) activeTestSelection - modelName
                                                    else activeTestSelection + modelName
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
                                            onDelete = { pendingDeleteModel = modelName }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> KeysTab(
                    provider = provider,
                    tick = keyTick,
                    testing = keyTesting,
                    progress = keyProgress,
                    onTestAll = { testKeys(keyEntries, silent = false) },
                    onAdd = {
                        addingKeyId = newKeyId()
                        addingKey = true
                    },
                    onEdit = { entry -> editingKey = entry },
                    onToggle = { entry, enabled ->
                        applyKeys(keyEntries.map { if (it.id == entry.id) it.copy(enabled = enabled) else it })
                    },
                    onDelete = { entry -> pendingDeleteKey = entry },
                    onTestOne = { entry -> testKeys(listOf(entry), silent = false) },
                    onStrategy = { strategy ->
                        onUpdateProvider(providerIndex, latestProvider.value.copy(keyStrategy = strategy))
                    }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    // ── 懒体检：进入「密钥」tab 时，若距上次体检超过 30 分钟就静默测一遍 ──
    //
    // 两个刻意的限制：
    // 1. 只在**确实存在多密钥列表**（provider.keys 非空）时才跑。只有镜像 apiKey 的
    //    老数据/测试夹具不该在切 tab 时凭空发网络请求。
    // 2. 只以 selectedTab 为 key，所以「进入 tab」才触发；添加/删除密钥不会顺手发请求。
    LaunchedEffect(selectedTab) {
        if (selectedTab != 2) return@LaunchedEffect
        if (keyTesting) return@LaunchedEffect
        if (provider.keys.isEmpty() || !provider.hasAnyKey()) return@LaunchedEffect
        val checked = keyEntries.maxOfOrNull { KeyStats.of(it.id).lastCheckedAt } ?: 0L
        val now = System.currentTimeMillis()
        if (checked > 0L && now - checked < KEY_CHECK_INTERVAL_MS) return@LaunchedEffect
        testKeys(keyEntries, silent = true)
    }

    // ── 二次确认弹窗（删除模型 / 批量删除 / 删除密钥）──

    pendingDeleteModel?.let { model ->
        ConfirmDialog(
            title = "移除模型",
            message = "确定要移除「${provider.metaOf(model).title(model)}」吗？它的能力元数据也会一并删除。",
            confirmLabel = "移除",
            confirmTag = "model-delete-confirm",
            onConfirm = {
                pendingDeleteModel = null
                removeModelWithUndo(model)
            },
            onDismiss = { pendingDeleteModel = null }
        )
    }

    if (pendingBatchDelete) {
        val targets = activeTestSelection.toList()
        ConfirmDialog(
            title = "批量移除",
            message = "确定要移除选中的 ${targets.size} 个模型吗？",
            confirmLabel = "移除",
            confirmTag = "model-batch-delete-confirm",
            onConfirm = {
                pendingBatchDelete = false
                removeModelsWithUndo(targets)
            },
            onDismiss = { pendingBatchDelete = false }
        )
    }

    pendingDeleteKey?.let { entry ->
        val index = keyEntries.indexOfFirst { it.id == entry.id }
        ConfirmDialog(
            title = "删除密钥",
            message = "确定要删除「${entry.displayName(if (index >= 0) index else 0)}」吗？删除后无法找回。",
            confirmLabel = "删除",
            confirmTag = "key-delete-confirm",
            onConfirm = {
                pendingDeleteKey = null
                KeyStats.clear(entry.id)
                applyKeys(keyEntries.filter { it.id != entry.id })
            },
            onDismiss = { pendingDeleteKey = null }
        )
    }

    if (addingKey) {
        KeyEditDialog(
            title = "添加密钥",
            initial = ApiKeyEntry(id = addingKeyId),
            onDismiss = { addingKey = false },
            onConfirm = { label, key ->
                // 从 effectiveKeys() 出发：老数据（只有单个 apiKey）在添加第二条时
                // 不该被挤掉，仍以原 id 保留在列表里。
                applyKeys(keyEntries + ApiKeyEntry(id = addingKeyId, key = key, label = label, enabled = true))
                addingKey = false
            }
        )
    }

    editingKey?.let { entry ->
        KeyEditDialog(
            title = "编辑密钥",
            initial = entry,
            onDismiss = { editingKey = null },
            onConfirm = { label, key ->
                applyKeys(keyEntries.map { if (it.id == entry.id) it.copy(label = label, key = key) else it })
                editingKey = null
            }
        )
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
        CalmSectionLabel("提供商")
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
    CalmChip(text = name.ifEmpty { "未命名" }, selected = selected, onClick = onClick)
}

@Composable
private fun AddProviderChip(onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.clickable { onClick() }
    ) {
        Icon(
            Icons.Default.Add, "添加",
            modifier = Modifier.padding(7.dp).size(16.dp),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

/**
 * 逐项带 testTag 的分段控件：视觉由共享 CalmSegmented 提供，
 * 但它不暴露逐项 Modifier，而 tab-$index / key-strategy-* 是 instrumented 测试的硬依赖，
 * 故在其上叠一层**分区完全一致**的透明点击层承接 tag（3dp 内边距 + 2dp 间距 + 等权重）。
 * 点击行为与底层相同，文案节点仍由 CalmSegmented 渲染。
 */
@Composable
private fun TaggedSegmented(
    options: List<String>,
    selectedIndex: Int,
    tags: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        CalmSegmented(
            options = options,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.matchParentSize().padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            options.forEachIndexed { index, _ ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag(tags[index])
                        .clickable { onSelect(index) }
                )
            }
        }
    }
}

// ─── 通用小控件 ──────────────────────────────────────

/** 二次确认弹窗：删除这类不可逆操作统一走它。 */
@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    confirmTag: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = { Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = { Text(message, fontSize = 13.sp) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag(confirmTag)) {
                Text(confirmLabel, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** 相对时间见 DisplayFormat.kt 的 formatTimeAgo（原先这里有一份带空格的私有实现，
 *  与 SessionSidebar 的无空格版不一致，已合并）。 */

/** 状态 → 语义色调；具体颜色一律经 calmToneColors 从当前主题派生，不再硬编码。 */
private fun keyStatusTone(status: KeyStatus): CalmTone = when (status) {
    KeyStatus.OK -> CalmTone.Success
    KeyStatus.COOLING -> CalmTone.Warning
    KeyStatus.INVALID -> CalmTone.Danger
    KeyStatus.UNKNOWN -> CalmTone.Neutral
}

// ─── Tab 1：基本配置 ─────────────────────────────────

@Composable
private fun BasicConfigTab(
    editName: String,
    onNameChange: (String) -> Unit,
    editBaseUrl: String,
    onBaseUrlChange: (String) -> Unit,
    editProtocol: ApiProtocol,
    onProtocolChange: (ApiProtocol) -> Unit,
    editThinkingStyle: ThinkingStyle,
    onThinkingStyleChange: (ThinkingStyle) -> Unit,
    keySummary: String,
    onManageKeys: () -> Unit,
    canDelete: Boolean,
    onSave: () -> Unit,
    onDelete: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CalmCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Info, null,
                            modifier = Modifier.size(16.dp), tint = cs.primary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("连接信息", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    CalmFilledField(
                        label = "名称",
                        value = editName,
                        onValueChange = onNameChange
                    )
                    CalmFilledField(
                        label = "Base URL",
                        value = editBaseUrl,
                        onValueChange = onBaseUrlChange,
                        placeholder = "https://api.example.com"
                    )

                    // 密钥改到独立 tab 管理，这里只留一行只读摘要 + 跳转入口。
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "API 密钥", fontSize = 12.sp, fontWeight = FontWeight.Medium,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(cs.surfaceVariant)
                                .padding(start = 13.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                keySummary, fontSize = 13.sp,
                                color = cs.onSurface.copy(alpha = 0.85f),
                                modifier = Modifier.weight(1f).testTag("api-key-summary")
                            )
                            OutlinedButton(
                                onClick = onManageKeys,
                                modifier = Modifier.testTag("api-key-manage"),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, cs.outlineVariant),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.primary),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                            ) { Text("管理密钥", fontSize = 12.sp) }
                        }
                    }

                    ProtocolSelector(protocol = editProtocol, onProtocolChange = onProtocolChange)
                    ThinkingStyleSelector(
                        style = editThinkingStyle,
                        onStyleChange = onThinkingStyleChange
                    )
                }
            }

            if (canDelete) {
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, cs.error.copy(alpha = 0.4f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error)
                ) {
                    Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp), tint = cs.error)
                    Spacer(Modifier.width(6.dp))
                    Text("删除此提供商", fontSize = 13.sp)
                }
            }

            // 滚动区底部给悬浮保存按钮让位，避免最后一块内容被盖住
            Spacer(Modifier.height(64.dp))
        }

        // 保存按钮底部悬浮全宽主色：不用滚到底就能保存（视觉稿第 7 屏）
        Button(
            onClick = onSave,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
        ) {
            Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("保存设置", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** API 协议选择。用 OutlinedButton + DropdownMenu（项目里已有同款写法）以避免老版本 Compose 的实验性 API。 */
@Composable
private fun ProtocolSelector(protocol: ApiProtocol, onProtocolChange: (ApiProtocol) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            "API 协议", fontSize = 12.sp, fontWeight = FontWeight.Medium,
            color = cs.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth().testTag("protocol-selector"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, cs.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.primary)
            ) {
                Text(
                    protocol.label, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Start
                )
                Icon(
                    Icons.Default.KeyboardArrowDown, null,
                    modifier = Modifier.size(18.dp), tint = cs.onSurfaceVariant
                )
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
            protocol.hint, fontSize = 11.sp,
            color = cs.onSurfaceVariant.copy(alpha = 0.8f)
        )
    }
}

/**
 * 思考参数方言选择。
 *
 * 关闭思考时各家参数名不同（DeepSeek 用 `thinking.type`、千问用 `enable_thinking`、
 * OpenAI 用 `reasoning_effort`），猜错时服务端通常静默忽略而不是报错，
 * 表现就是「关了还在思考」。AUTO 能覆盖大多数，遇到不生效的网关再在这里手动指定。
 */
@Composable
private fun ThinkingStyleSelector(style: ThinkingStyle, onStyleChange: (ThinkingStyle) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            "思考参数", fontSize = 12.sp, fontWeight = FontWeight.Medium,
            color = cs.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth().testTag("thinking-style-selector"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, cs.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.primary)
            ) {
                Text(
                    style.label, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Start
                )
                Icon(
                    Icons.Default.KeyboardArrowDown, null,
                    modifier = Modifier.size(18.dp), tint = cs.onSurfaceVariant
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                ThinkingStyle.values().forEach { option ->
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
                            onStyleChange(option)
                            expanded = false
                        }
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            style.hint, fontSize = 11.sp,
            color = cs.onSurfaceVariant.copy(alpha = 0.8f)
        )
    }
}

// ─── Tab 2：模型管理 ─────────────────────────────────

/** 紧凑搜索框：38dp 高，与「获取模型」同处一行。 */
@Composable
private fun ModelSearchField(query: String, onQueryChange: (String) -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().height(38.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, null, modifier = Modifier.size(15.dp), tint = muted)
            Spacer(Modifier.width(6.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f).testTag("model-search")
            ) { innerTextField ->
                if (query.isEmpty()) Text("搜索模型…", fontSize = 12.sp, color = muted)
                innerTextField()
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Default.Clear, "清空",
                    modifier = Modifier.size(15.dp).clickable { onQueryChange("") },
                    tint = muted
                )
            }
        }
    }
}

/** 筛选 + 排序一行 chips（横向可滚动，只占一行高度）。 */
@Composable
private fun ModelFilterBar(
    filter: ModelFilter,
    sort: ModelSort,
    onFilterChange: (ModelFilter) -> Unit,
    onSortChange: (ModelSort) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ModelFilter.values().forEach { option ->
            FilterChip(
                selected = filter == option,
                onClick = { onFilterChange(option) },
                label = { Text(option.label, fontSize = 11.sp) },
                modifier = Modifier.testTag("model-filter-${option.key}")
            )
        }
        Spacer(
            Modifier.padding(horizontal = 2.dp).width(1.dp).height(16.dp)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        )
        ModelSort.values().forEach { option ->
            FilterChip(
                selected = sort == option,
                onClick = { onSortChange(option) },
                label = { Text(option.label, fontSize = 11.sp) },
                modifier = Modifier.testTag("model-sort-${option.key}")
            )
        }
    }
}

/** 多选模式的底部操作条：测试选中 / 批量启用 / 批量停用 / 批量移除。 */
@Composable
private fun ModelSelectionBar(
    selectedCount: Int,
    isTesting: Boolean,
    onTest: () -> Unit,
    onEnable: () -> Unit,
    onDisable: () -> Unit,
    onRemove: () -> Unit
) {
    val hasSelection = selectedCount > 0
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SelectionAction(
                label = if (isTesting) "测试中" else "测试($selectedCount)",
                icon = Icons.Default.PlayArrow,
                enabled = hasSelection && !isTesting,
                tag = "model-test-selected",
                modifier = Modifier.weight(1f),
                onClick = onTest
            )
            SelectionAction(
                label = "启用",
                icon = Icons.Default.Check,
                enabled = hasSelection,
                tag = "model-batch-enable",
                modifier = Modifier.weight(1f),
                onClick = onEnable
            )
            SelectionAction(
                label = "停用",
                icon = Icons.Default.Close,
                enabled = hasSelection,
                tag = "model-batch-disable",
                modifier = Modifier.weight(1f),
                onClick = onDisable
            )
            SelectionAction(
                label = "移除",
                icon = Icons.Default.Delete,
                enabled = hasSelection,
                tag = "model-batch-remove",
                modifier = Modifier.weight(1f),
                danger = true,
                onClick = onRemove
            )
        }
    }
}

@Composable
private fun SelectionAction(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
        danger -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.testTag(tag),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp)
    ) {
        Icon(icon, null, modifier = Modifier.size(15.dp), tint = tint)
        Spacer(Modifier.width(3.dp))
        Text(label, fontSize = 11.sp, color = tint, maxLines = 1)
    }
}

/** 分组标题。数量并入同一个文本节点，避免与行内「已停用」徽章同名。 */
@Composable
private fun ModelGroupHeader(title: String, count: Int) {
    CalmSectionLabel(
        text = "$title · $count",
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
    )
}

@Composable
private fun TestSummaryBar(
    testResults: List<TestResult>,
    isTesting: Boolean,
    onStop: () -> Unit,
    onRetryFailed: (List<String>) -> Unit
) {
    if (testResults.isEmpty() && !isTesting) return

    val passCount = testResults.count { it.success }
    val avgLatency = testResults.filter { it.success }
        .map { it.latencyMs }.average().takeIf { !it.isNaN() }?.toLong() ?: 0L
    val failedModels = testResults.filter { !it.success }.map { it.model }

    Spacer(Modifier.height(4.dp))
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = 4.dp)
        ) {
            if (isTesting) {
                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(6.dp))
            }
            Text(
                if (testResults.isEmpty()) "测试中…"
                else "成功 $passCount/${testResults.size}" +
                    (if (passCount > 0) " · 平均 ${avgLatency}ms" else ""),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                modifier = Modifier.weight(1f).padding(vertical = 6.dp)
            )
            if (isTesting) {
                TextButton(
                    onClick = onStop,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) { Text("停止", fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
            } else if (failedModels.isNotEmpty()) {
                TextButton(
                    onClick = { onRetryFailed(failedModels) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("重试失败(${failedModels.size})", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** 上下文窗口短格式见 DisplayFormat.kt 的 compactContextLabel（原先这里有一份浮点版，
 *  与 Models.kt 的整数截断版舍入不同，已合并保留更精确的那套）。 */

/**
 * 模型行的徽章区（紧凑版，服务于 64dp 行高）。
 *
 * 只在确实知道能力时才显示徽章：上下文窗口 > 0 才显示窗口；
 * 视觉 / 推理各自为真才显示。**三项都未知时不显示任何徽章**
 * （未知不等于不支持，所以不写"纯文本"之类的字样）。
 * 停用的模型在此处用灰色徽章标「已停用」。
 */
@Composable
private fun ModelMetaBadges(meta: ModelMeta, enabled: Boolean) {
    val contextLabel = compactContextLabel(meta.contextWindow)
    val hasBadge = contextLabel.isNotEmpty() || meta.supportsVision || meta.supportsReasoning
    if (!hasBadge && enabled) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(top = 2.dp)
    ) {
        if (contextLabel.isNotEmpty()) CalmBadge(contextLabel, CalmTone.Neutral)
        if (meta.supportsVision) CalmBadge("视觉", CalmTone.Info)
        if (meta.supportsReasoning) CalmBadge("推理", CalmTone.Warning)
        if (!enabled) CalmBadge("已停用", CalmTone.Neutral)
    }
}

/**
 * 单行模型（目标行高 64dp）。
 *
 * 布局：[3dp 竖色条] → [多选模式的 Checkbox] → [紧凑启用开关] → [标题/副标题/徽章]
 * → [测试结果] → [⋮ 溢出菜单]。
 *
 * 停用不再用整行 alpha 表达（那样连徽章都看不清），改成左侧灰色竖条 + 标题变灰；
 * 「当前使用」也不单独占一行，而是并进徽章行 + 浅色底 + 主色竖条。
 */
@Composable
private fun ModelRow(
    modelName: String,
    meta: ModelMeta,
    testResult: TestResult?,
    selectMode: Boolean,
    selectedForTest: Boolean,
    isChatModel: Boolean,
    onToggleSelect: () -> Unit,
    onSelectAsChat: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onTogglePinned: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val showAsCurrent = isChatModel && meta.enabled
    val cs = MaterialTheme.colorScheme
    val muted = cs.onSurface.copy(alpha = 0.45f)
    val (successBg, successFg) = calmToneColors(CalmTone.Success)
    val (dangerBg, dangerFg) = calmToneColors(CalmTone.Danger)
    val barColor = when {
        showAsCurrent -> cs.primary
        meta.enabled -> successFg.copy(alpha = 0.7f)
        else -> cs.outline.copy(alpha = 0.6f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            testResult?.success == true -> successBg
            testResult?.success == false -> dangerBg
            showAsCurrent -> cs.primaryContainer.copy(alpha = 0.4f)
            else -> cs.surface
        },
        border = if (showAsCurrent) BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f))
        else BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                when {
                    selectMode -> onToggleSelect()
                    meta.enabled -> onSelectAsChat()
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 左侧 3dp 竖色条：当前使用 = 主色，启用 = 绿，停用 = 灰
            Spacer(
                Modifier
                    .width(3.dp)
                    .height(40.dp)
                    .drawBehind { drawRect(color = barColor) }
            )
            Spacer(Modifier.width(7.dp))

            if (selectMode) {
                Checkbox(
                    checked = selectedForTest,
                    onCheckedChange = { onToggleSelect() },
                    modifier = Modifier.size(22.dp).testTag("model-check-$modelName"),
                    colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                )
                Spacer(Modifier.width(2.dp))
            }

            // 紧凑开关：视觉缩小，但保留 Material 的 48dp 触摸目标
            Switch(
                checked = meta.enabled,
                onCheckedChange = onToggleEnabled,
                modifier = Modifier.scale(0.7f).testTag("model-enabled-$modelName")
            )
            Spacer(Modifier.width(6.dp))

            Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        meta.title(modelName), fontSize = 13.sp,
                        fontWeight = if (showAsCurrent) FontWeight.SemiBold else FontWeight.Medium,
                        color = when {
                            !meta.enabled -> muted
                            showAsCurrent -> cs.primary
                            else -> cs.onSurface
                        },
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    // 置顶状态在行内一眼可见，不只藏在 ⋮ 菜单里
                    if (meta.pinned) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Filled.PushPin, null,
                            modifier = Modifier.size(12.dp),
                            tint = cs.primary.copy(alpha = 0.8f)
                        )
                    }
                }
                if (meta.displayName.isNotBlank() && meta.displayName != modelName) {
                    Text(
                        modelName, fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ModelMetaBadges(meta = meta, enabled = meta.enabled)
                    if (showAsCurrent) {
                        Spacer(Modifier.width(4.dp))
                        Box(Modifier.padding(top = 2.dp)) { CalmBadge("当前使用", CalmTone.Accent) }
                    }
                }
            }

            if (testResult != null) {
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.width(76.dp)
                ) {
                    Text(
                        if (testResult.success) "✓ 通过 ${testResult.latencyMs}ms" else "✗ 失败",
                        fontSize = 10.sp,
                        color = if (testResult.success) successFg else dangerFg,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        testResult.message, fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }

            ModelOverflowMenu(
                modelName = modelName,
                pinned = meta.pinned,
                onTogglePinned = onTogglePinned,
                onEdit = onEdit,
                onDelete = onDelete
            )
        }
    }
}

/** 模型行的 ⋮ 菜单：二级操作全部收在这里。 */
@Composable
private fun ModelOverflowMenu(
    modelName: String,
    pinned: Boolean,
    onTogglePinned: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    Box {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(30.dp).testTag("model-menu-$modelName")
        ) {
            Icon(Icons.Default.MoreVert, "更多", modifier = Modifier.size(18.dp), tint = muted)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, null,
                            modifier = Modifier.size(15.dp),
                            tint = if (pinned) MaterialTheme.colorScheme.primary else muted
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (pinned) "取消置顶" else "置顶", fontSize = 13.sp)
                    }
                },
                onClick = {
                    expanded = false
                    onTogglePinned()
                },
                modifier = Modifier.testTag("model-menu-pin-$modelName")
            )
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Edit, null, modifier = Modifier.size(15.dp), tint = muted)
                        Spacer(Modifier.width(8.dp))
                        Text("编辑", fontSize = 13.sp)
                    }
                },
                onClick = {
                    expanded = false
                    onEdit()
                },
                modifier = Modifier.testTag("model-menu-edit-$modelName")
            )
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Delete, null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("移除", fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                    }
                },
                onClick = {
                    expanded = false
                    onDelete()
                },
                modifier = Modifier.testTag("model-menu-delete-$modelName")
            )
        }
    }
}

// ─── Tab 3：密钥 ─────────────────────────────────────

/**
 * 密钥管理页：摘要行 + 测试全部 / 添加密钥 + 轮换策略 + 每条密钥一行（状态点 / 备注名 /
 * 掩码 / 延迟与最后使用 / ⋮ 菜单）。
 *
 * [tick] 只是为了让 [KeyStats] 这种非 Compose 状态在体检后触发一次重组。
 */
@Composable
private fun KeysTab(
    provider: ApiProvider,
    tick: Int,
    testing: Boolean,
    progress: Pair<Int, Int>,
    onTestAll: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (ApiKeyEntry) -> Unit,
    onToggle: (ApiKeyEntry, Boolean) -> Unit,
    onDelete: (ApiKeyEntry) -> Unit,
    onTestOne: (ApiKeyEntry) -> Unit,
    onStrategy: (KeyStrategy) -> Unit
) {
    val keys = provider.effectiveKeys()
    val now = System.currentTimeMillis()
    val cs = MaterialTheme.colorScheme
    val muted = cs.onSurfaceVariant
    // 读一下 tick：KeyStats 变化后靠它触发重组（值本身不参与渲染）
    val summary = if (tick >= 0) KeyStats.summaryOf(provider, now) else ""
    val stats = keys.map { KeyStats.of(it.id) }
    val usable = stats.count { KeyRotationPolicy.isUsable(it, now) }
    val invalid = stats.count { it.status == KeyStatus.INVALID }
    val strategies = KeyStrategy.values()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 顶部状态摘要：数量 + 语义徽章 + 测试全部（视觉稿第 8 屏）
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("${keys.size} 个密钥", fontSize = 12.sp, color = muted)
                if (keys.isNotEmpty()) {
                    CalmBadge("$usable 可用", CalmTone.Success)
                    if (invalid > 0) CalmBadge("$invalid 失败", CalmTone.Danger)
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = onTestAll,
                    enabled = !testing && keys.isNotEmpty(),
                    modifier = Modifier.height(34.dp).testTag("key-test-all"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.onSurfaceVariant),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    if (testing) {
                        CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(4.dp))
                        Text("${progress.first}/${progress.second}", fontSize = 12.sp)
                    } else {
                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("测试全部", fontSize = 12.sp)
                    }
                }
            }

            Text(
                summary, fontSize = 11.sp, color = muted.copy(alpha = 0.8f),
                modifier = Modifier.testTag("key-summary")
            )

            // 轮换策略：卡片 + 分段控件
            CalmCard(modifier = Modifier.fillMaxWidth().testTag("key-strategy")) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("轮换策略", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = muted)
                    Spacer(Modifier.height(8.dp))
                    TaggedSegmented(
                        options = strategies.map { it.label },
                        selectedIndex = strategies.indexOf(provider.keyStrategy).coerceAtLeast(0),
                        tags = strategies.map { "key-strategy-${it.name.lowercase().replace("_", "")}" },
                        onSelect = { onStrategy(strategies[it]) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(provider.keyStrategy.hint, fontSize = 11.sp, color = muted.copy(alpha = 0.8f))
                }
            }

            if (keys.isEmpty()) {
                CalmCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("还没有密钥，点下方按钮添加", fontSize = 13.sp, color = muted)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "添加多条密钥后，请求会按上面的策略自动轮换：某条失败（401/403/429/5xx）时自动换下一条重试。",
                            fontSize = 11.sp, color = muted.copy(alpha = 0.8f)
                        )
                    }
                }
            } else {
                keys.forEachIndexed { index, entry ->
                    KeyRow(
                        entry = entry,
                        index = index,
                        stat = KeyStats.of(entry.id),
                        testing = testing,
                        now = now,
                        onEdit = { onEdit(entry) },
                        onToggle = { enabled -> onToggle(entry, enabled) },
                        onTest = { onTestOne(entry) },
                        onDelete = { onDelete(entry) }
                    )
                }
            }

            // 滚动区底部给固定的「添加密钥」按钮让位
            Spacer(Modifier.height(64.dp))
        }

        Button(
            onClick = onAdd,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .height(48.dp)
                .testTag("key-add"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
        ) {
            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("添加密钥", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun KeyRow(
    entry: ApiKeyEntry,
    index: Int,
    stat: KeyStat,
    testing: Boolean,
    now: Long,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val muted = cs.onSurfaceVariant
    val statusTone = if (entry.enabled) keyStatusTone(stat.status) else CalmTone.Neutral
    val statusColor = calmToneColors(statusTone).second
    val (errorBg, errorFg) = calmToneColors(CalmTone.Danger)

    val detail = buildList {
        if (stat.latencyMs > 0) add("${stat.latencyMs}ms")
        if (stat.lastCheckedAt > 0) add("体检 ${formatTimeAgo(stat.lastCheckedAt, now)}")
        if (stat.lastUsedAt > 0) add("最后使用 ${formatTimeAgo(stat.lastUsedAt, now)}")
        if (stat.status == KeyStatus.COOLING && stat.cooldownUntil > now) {
            add("冷却 ${formatTimeAgo(stat.cooldownUntil, now)}")
        }
        if (stat.successCount > 0 || stat.failCount > 0) {
            add("成功 ${stat.successCount} / 失败 ${stat.failCount}")
        }
    }.joinToString(" · ")

    CalmCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        entry.displayName(index), fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (entry.enabled) cs.onSurface else muted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    CalmBadge(if (entry.enabled) stat.status.label else "已停用", statusTone)
                }
                KeyOverflowMenu(
                    entry = entry,
                    testing = testing,
                    onEditLabel = onEdit,
                    onEditKey = onEdit,
                    onToggle = { onToggle(!entry.enabled) },
                    onTest = onTest,
                    onDelete = onDelete
                )
            }
            Text(
                entry.masked(), fontSize = 12.sp, color = muted,
                fontFamily = FontFamily.Monospace,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
            )
            if (detail.isNotEmpty()) {
                Text(
                    detail, fontSize = 11.sp,
                    color = muted.copy(alpha = 0.8f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (stat.lastError.isNotBlank()) {
                // 错误收进软红圆角容器、自然换行，不再裸红字溢出
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, end = 10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(errorBg)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.Warning, null,
                        modifier = Modifier.size(13.dp).padding(top = 1.dp),
                        tint = errorFg
                    )
                    Text(stat.lastError, fontSize = 11.sp, color = errorFg)
                }
            }
        }
    }
}

/** 单条密钥的 ⋮ 菜单。 */
@Composable
private fun KeyOverflowMenu(
    entry: ApiKeyEntry,
    testing: Boolean,
    onEditLabel: () -> Unit,
    onEditKey: () -> Unit,
    onToggle: () -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    Box {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(30.dp).testTag("key-menu-${entry.id}")
        ) {
            Icon(Icons.Default.MoreVert, "更多", modifier = Modifier.size(18.dp), tint = muted)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("编辑备注", fontSize = 13.sp) },
                onClick = {
                    expanded = false
                    onEditLabel()
                },
                modifier = Modifier.testTag("key-menu-label-${entry.id}")
            )
            DropdownMenuItem(
                text = { Text("改密钥内容", fontSize = 13.sp) },
                onClick = {
                    expanded = false
                    onEditKey()
                },
                modifier = Modifier.testTag("key-menu-key-${entry.id}")
            )
            DropdownMenuItem(
                text = { Text("测试这一条", fontSize = 13.sp) },
                enabled = !testing,
                onClick = {
                    expanded = false
                    onTest()
                },
                modifier = Modifier.testTag("key-menu-test-${entry.id}")
            )
            DropdownMenuItem(
                text = { Text(if (entry.enabled) "停用" else "启用", fontSize = 13.sp) },
                onClick = {
                    expanded = false
                    onToggle()
                },
                modifier = Modifier.testTag("key-menu-toggle-${entry.id}")
            )
            DropdownMenuItem(
                text = { Text("删除", fontSize = 13.sp, color = MaterialTheme.colorScheme.error) },
                onClick = {
                    expanded = false
                    onDelete()
                },
                modifier = Modifier.testTag("key-menu-delete-${entry.id}")
            )
        }
    }
}

/**
 * 添加 / 编辑密钥弹窗。备注名 + 密钥内容两个输入框，密钥默认打码并带显示切换；
 * 保存时 trim，**空密钥不允许保存**。
 */
@Composable
private fun KeyEditDialog(
    title: String,
    initial: ApiKeyEntry,
    onDismiss: () -> Unit,
    onConfirm: (label: String, key: String) -> Unit
) {
    var label by remember(initial.id) { mutableStateOf(initial.label) }
    var keyText by remember(initial.id) { mutableStateOf(initial.key) }
    var visible by remember(initial.id) { mutableStateOf(false) }
    var showError by remember(initial.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = {
            Column {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    "密钥只保存在本机；多条密钥可按策略自动轮换",
                    fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
                // 错误提示放在**标题区**而不是下面的滚动内容区：内容区高度受限时会把最后一行裁掉，
                // 用户就只看到输入框变红、看不到原因（实测踩到过：控件树里节点存在但不可见）。
                if (showError) {
                    Text(
                        "密钥不能为空",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp).testTag("key-dialog-error")
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = label, onValueChange = { label = it },
                    label = { Text("备注名") },
                    placeholder = { Text("例如：主号 / 备用") },
                    modifier = Modifier.fillMaxWidth().testTag("key-dialog-label"),
                    singleLine = true
                )
                OutlinedTextField(
                    value = keyText,
                    onValueChange = {
                        keyText = it
                        if (showError && it.isNotBlank()) showError = false
                    },
                    label = { Text("API Key") },
                    placeholder = { Text("sk-...") },
                    modifier = Modifier.fillMaxWidth().testTag("key-dialog-key"),
                    singleLine = true,
                    isError = showError,
                    visualTransformation = if (visible) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { visible = !visible },
                            modifier = Modifier.size(32.dp).testTag("key-dialog-toggle")
                        ) {
                            Icon(
                                if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (visible) "隐藏密钥" else "显示密钥",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val k = keyText.trim()
                    if (k.isEmpty()) showError = true else onConfirm(label.trim(), k)
                },
                modifier = Modifier.testTag("key-dialog-save")
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("key-dialog-cancel")) { Text("取消") }
        }
    )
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
