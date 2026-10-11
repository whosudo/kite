package com.example.myapp.ui.settings

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myapp.SearchConfig
import com.example.myapp.SearchEngine
import com.example.myapp.WebFetchConfig
import com.example.myapp.WebFetchRule
import com.example.myapp.ui.components.PrefSwitchRow

// ═══════════════════════ 搜索 / 抓取设置弹窗 ═══════════════════════
//
// 从 Screens.kt 拆出。两个弹窗都只拿 config + 两个回调（改配置 / 关闭），
// 不碰会话状态、不碰网络——所有"做什么"由调用方决定。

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
