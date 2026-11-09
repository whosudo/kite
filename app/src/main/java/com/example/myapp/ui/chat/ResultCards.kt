package com.example.myapp.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapp.agent.AgentStepData
import com.example.myapp.gson

// ═══════════════════ 结果展示卡片 ═══════════════════
//
// 从 Screens.kt 拆出。四个纯展示卡片 + 两个私有映射函数：
//   SearchResultsCard     —— 联网搜索结果列表（从纯文本里正则解析）
//   AgentSearchResultCard —— Agent 旧搜索路径的结果
//   AgentStepCard         —— Agent 工具调用步骤卡（读 Gson JSON）
//   LinkContentCard       —— 网页抓取内容折叠卡
//   agentToolLabel / agentToolIcon —— 工具名 → 中文标签 / 图标
//
// 全部只拿 String + 一个 onViewUrl 回调，不碰会话状态与网络。

//  搜索结果卡片
// ═══════════════════════════════════════════════════

@Composable
fun SearchResultsCard(
    content: String,
    onViewUrl: (String) -> Unit
) {
    val resultRegex = Regex("\\*\\*\\[(\\d+)] \\[(.+?)]\\((.+?)\\)\\*\\*\\n(.+?)(?=\\n\\n\\*\\*|$)", RegexOption.DOT_MATCHES_ALL)
    val results = resultRegex.findAll(content).map { match ->
        Triple(match.groupValues[2], match.groupValues[3], match.groupValues[4].trim())
    }.toList()

    if (results.isEmpty()) return

    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        // 可点击的标题栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "  搜索到 ${results.size} 条结果",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.weight(1f)
            )
            Icon(
                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
        }
        Spacer(Modifier.height(6.dp))
        if (expanded) {
        results.forEach { (title, url, snippet) ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clickable { onViewUrl(url) }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = url,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (snippet.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = snippet,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        } // if (expanded)
    }
}

// ═══════════════════════════════════════════════════
//  Agent 搜索结果卡片（可点击展开）
// ═══════════════════════════════════════════════════

@Composable
fun AgentSearchResultCard(content: String) {
    var expanded by remember { mutableStateOf(false) }
    val lines = content.lines()
    val summaryLine = lines.firstOrNull() ?: content
    val detailLines = lines.drop(1)
    val hasDetail = detailLines.any { it.isNotBlank() }
    // 去掉 summary 里的 emoji 前缀，改用图标表达
    val cleanSummary = summaryLine.removePrefix("🔍").removePrefix("🌐").trim()

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (hasDetail) Modifier.clickable { expanded = !expanded } else Modifier),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Search, null, modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(8.dp))
                Text(cleanSummary, fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = if (expanded) 3 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
                if (hasDetail) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        null, modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f))
                }
            }
            if (expanded && hasDetail) {
                Spacer(Modifier.height(6.dp))
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                Spacer(Modifier.height(6.dp))
                Text(detailLines.joinToString("\n").trim(), fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    lineHeight = 16.sp)
            }
        }
    }
}

// ═══════════════════════════════════════════════════
//  Agent 工具步骤卡片（折叠）
// ═══════════════════════════════════════════════════

@Composable
fun AgentStepCard(content: String) {
    val step = remember(content) {
        try { gson.fromJson(content, AgentStepData::class.java) } catch (_: Exception) { null }
    } ?: return
    var expanded by remember { mutableStateOf(false) }
    val hasDetail = step.args.isNotBlank() || step.summary.isNotBlank()
    val statusColor = when (step.status) {
        "error" -> MaterialTheme.colorScheme.error
        "done" -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (hasDetail) Modifier.clickable { expanded = !expanded } else Modifier),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (step.status == "running") {
                        CircularProgressIndicator(modifier = Modifier.size(12.dp),
                            strokeWidth = 1.5.dp, color = MaterialTheme.colorScheme.primary)
                    } else {
                        Icon(
                            when (step.status) {
                                "error" -> Icons.Default.Close
                                "done" -> Icons.Default.Check
                                else -> agentToolIcon(step.tool)
                            },
                            null, modifier = Modifier.size(13.dp), tint = statusColor
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(agentToolLabel(step.tool), fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (step.summary.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(step.summary, fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f))
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (hasDetail) {
                    Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        null, modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f))
                }
            }
            if (expanded && hasDetail) {
                Spacer(Modifier.height(6.dp))
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                Spacer(Modifier.height(6.dp))
                if (step.args.isNotBlank()) {
                    Text("参数：${step.args}", fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f), lineHeight = 16.sp)
                }
                if (step.summary.isNotBlank()) {
                    if (step.args.isNotBlank()) Spacer(Modifier.height(4.dp))
                    Text(step.summary, fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f), lineHeight = 16.sp)
                }
            }
        }
    }
}

private fun agentToolLabel(tool: String): String = when (tool) {
    "web_search" -> "联网搜索"
    "fetch_url" -> "读取网页"
    "calculator" -> "计算"
    "read_document" -> "读取文档"
    "list_presets" -> "预设 · 列出"
    "create_preset" -> "预设 · 新建"
    "update_preset" -> "预设 · 修改"
    "delete_preset" -> "预设 · 删除"
    "apply_preset" -> "预设 · 应用"
    "list_themes" -> "主题 · 列出"
    "set_theme" -> "主题 · 切换"
    "set_dark_mode" -> "主题 · 深浅色"
    "set_accent_color" -> "主题 · 强调色"
    "list_providers_and_models" -> "模型 · 列出"
    "test_model" -> "模型 · 测试"
    "switch_model" -> "模型 · 切换"
    "add_provider" -> "模型 · 添加供应商"
    "set_session_params" -> "会话 · 参数"
    else -> tool
}

private fun agentToolIcon(tool: String) = when {
    tool.contains("search") -> Icons.Default.Search
    tool.contains("preset") -> Icons.Default.Bookmark
    tool.contains("theme") || tool.contains("color") || tool.contains("dark") -> Icons.Default.Palette
    tool.contains("model") || tool.contains("provider") || tool.contains("fetch") || tool.contains("url") -> Icons.Default.Cloud
    tool.contains("session") || tool.contains("param") -> Icons.Default.Tune
    else -> Icons.Default.Info
}

