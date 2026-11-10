package com.example.myapp.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapp.ChatSession
import com.example.myapp.formatTimeAgo
import com.example.myapp.presetNameForDisplay
import com.example.myapp.searchSessions
// ═══════════════════════ 会话侧边栏 ═══════════════════════
//
// 从 Screens.kt 拆出。含 SessionSidebar + 其私有子组件 SectionHeader / SessionItem /
// formatTimeAgo——后三者只服务本栏，故不提升为公共 atoms。
//
// **已知待办**：SessionSidebar 有 36 个参数（其中 20+ 个是 lambda），应打成
// SidebarState + SidebarActions 两个 data class。本次先原样搬迁（行为零变化），
// 参数打包留到第 3 层——一次只做一类改动，便于回归时定位。

// ═══════════════════════════════════════════════════
//  侧边栏：会话 + 预设 + 温度 + 思考模式
// ═══════════════════════════════════════════════════

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SessionSidebar(
    presetNames: Map<String, String>,
    sessions: List<ChatSession>,
    activeSessionId: String,
    /** 预设名显示字数：0 = 不显示，-1 = 全部，N = 前 N 字。见 [presetNameForDisplay]。 */
    presetNameMaxChars: Int = 5,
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
    onOpenSettings: () -> Unit,
    onClearAll: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var searchQuery by remember { mutableStateOf("") }
    var sessionsExpanded by remember { mutableStateOf(true) }
    var prefsExpanded by remember { mutableStateOf(true) }
    var contextMenuSessionId by remember { mutableStateOf<String?>(null) }

    // 列表规模很小（几十条），每次组合直接计算，**不要**用 remember(sessions.size, ...)：
    // 那个 key 在标题/消息内容变化时不会重算，是「搜索失效」的根因之一。
    val searchResults = searchSessions(sessions, searchQuery)
    val pinnedResults = searchResults.filter { it.session.pinned }
    val normalResults = searchResults.filter { !it.session.pinned }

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
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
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
            FilledTonalIconButton(
                onClick = onNewSession,
                modifier = Modifier.size(40.dp),
                colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Default.Add, "新建", modifier = Modifier.size(20.dp))
            }
        }

        // ═══════════ 会话列表 ═══════════
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            SectionHeader(
                title = "\u4f1a\u8bdd",
                expanded = sessionsExpanded,
                onToggle = { sessionsExpanded = !sessionsExpanded },
                count = searchResults.size
            )

            if (sessionsExpanded) {
                if (searchResults.isEmpty()) {
                    Text(
                        text = if (sessions.isEmpty()) "暂无会话"
                        else "没有匹配「$searchQuery」的会话",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                } else {
                    // ── 置顶（分组基于过滤后的结果，不是未过滤的会话）──
                    if (pinnedResults.isNotEmpty()) {
                        Text(
                            text = "\u7f6e\u9876",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        pinnedResults.forEach { result ->
                            val session = result.session
                            SessionItem(
                                session = session,
                                presetName = presetNames[session.presetId] ?: "",
                                presetNameMaxChars = presetNameMaxChars,
                                snippet = result.snippet,
                                isActive = session.id == activeSessionId,
                                isBatchMode = isBatchMode,
                                isChecked = session.id in batchDeleteIds,
                                showContextMenu = contextMenuSessionId == session.id,
                                onClick = { onSessionClick(session.id) },
                                onLongClick = { onSessionLongClick(session.id) },
                                onToggleContextMenu = {
                                    contextMenuSessionId =
                                        if (contextMenuSessionId == session.id) null else session.id
                                },
                                onDismissContextMenu = { contextMenuSessionId = null },
                                onRename = { contextMenuSessionId = null; onRenameSession(session.id) },
                                onTogglePin = { contextMenuSessionId = null; onTogglePin(session.id) },
                                onDelete = { contextMenuSessionId = null; onDeleteSession(session.id) }
                            )
                        }
                    }

                    // ── 普通 ──
                    if (normalResults.isNotEmpty()) {
                        if (pinnedResults.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                        }
                        normalResults.forEach { result ->
                            val session = result.session
                            SessionItem(
                                session = session,
                                presetName = presetNames[session.presetId] ?: "",
                                presetNameMaxChars = presetNameMaxChars,
                                snippet = result.snippet,
                                isActive = session.id == activeSessionId,
                                isBatchMode = isBatchMode,
                                isChecked = session.id in batchDeleteIds,
                                showContextMenu = contextMenuSessionId == session.id,
                                onClick = { onSessionClick(session.id) },
                                onLongClick = { onSessionLongClick(session.id) },
                                onToggleContextMenu = {
                                    contextMenuSessionId =
                                        if (contextMenuSessionId == session.id) null else session.id
                                },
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
    /** 预设名显示字数：0 = 不显示，-1 = 全部，N = 前 N 字 */
    presetNameMaxChars: Int = 5,
    // 搜索命中正文时的片段（标题命中或未搜索时为空串，不渲染额外行）
    snippet: String = "",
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
                    if (snippet.isNotEmpty()) {
                        Text(
                            text = snippet,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // 预设名按配置截断；空串（选了「不显示」）时整块不渲染，
                        // 这一行只剩「N条消息 · 摘要」。
                        // 之前不截断，长名会占掉 100+px，把摘要挤到只剩几十 px。
                        val shownPreset = presetNameForDisplay(presetName, presetNameMaxChars)
                        if (shownPreset.isNotEmpty()) {
                            Text(
                                text = shownPreset,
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
// 相对时间见 DisplayFormat.kt 的 formatTimeAgo（原先这里有一份无空格的私有实现，
// 与 ProviderSettings 的带空格版不一致，已合并）。

