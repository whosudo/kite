package com.example.myapp.agent

import com.example.myapp.ChatMessage
import com.example.myapp.ChatSession
import com.example.myapp.findRolePresetById
import com.example.myapp.generateId
import com.example.myapp.getAllRolePresets
import com.example.myapp.loadDefaultPresetId
import com.example.myapp.loadDefaultSessionSettings
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ═══════════════════════════════════════════════════
//  会话管控工具：让模型按需 增/删/查/改 侧边栏会话（含内容）
//  经 ctx.vm.sessions 操作；一切写改切主线程 + vm.saveAll()
// ═══════════════════════════════════════════════════

private fun fmtTime(ts: Long): String =
    java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ts))

private fun ChatSession.oneLine(current: String, prefs: android.content.SharedPreferences): String {
    val presetName = findRolePresetById(prefs, presetId)?.name ?: ""
    val flags = buildString {
        if (id == current) append("★当前 ")
        if (pinned) append("📌 ")
    }
    val preset = if (presetName.isNotEmpty()) " | 预设:$presetName" else ""
    return "- ${flags}id=$id | 「$title」 | ${messages.size}条 | ${fmtTime(updatedAt)}$preset"
}

/** 列出全部会话。 */
class ListSessionsTool : Tool {
    override val name = "list_sessions"
    override val description = "列出侧边栏所有会话（id、标题、消息数、置顶、更新时间、预设），并标出当前会话。"
    override val risk = RiskLevel.READ
    override val group = ToolGroup.SESSION
    override val parameters = mapOf("type" to "object", "properties" to emptyMap<String, Any>())

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val list = ctx.vm.sessions.toList()
        if (list.isEmpty()) return ToolResult("没有任何会话。", true, "0 个会话")
        val txt = list.joinToString("\n") { it.oneLine(ctx.sessionId, ctx.prefs) }
        return ToolResult("全部会话（${list.size}）：\n$txt", true, "列出 ${list.size} 个会话")
    }
}

/** 读取某会话的消息内容（用于「查内容」）。 */
class ReadSessionTool : Tool {
    override val name = "read_session"
    override val description = "读取指定会话的消息（按序号、角色、截断正文）。id 留空则读当前会话。序号可用于 edit_session_message / delete_session_message。"
    override val risk = RiskLevel.READ
    override val group = ToolGroup.SESSION
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "id" to mapOf("type" to "string", "description" to "会话 id；留空为当前会话"),
            "max_messages" to mapOf("type" to "integer", "description" to "最多读取的消息条数（默认 40，从最新往前）")
        ),
        "required" to emptyList<String>()
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val id = args.str("id") ?: ctx.sessionId
        val session = ctx.vm.sessions.find { it.id == id }
            ?: return ToolResult("未找到会话 id=$id。", false, "未找到")
        val all = session.messages.toList()
        if (all.isEmpty()) return ToolResult("会话「${session.title}」没有消息。", true, "空会话")
        val limit = (args.intOrNull("max_messages") ?: 40).coerceIn(1, 200)
        val start = (all.size - limit).coerceAtLeast(0)
        val sb = StringBuilder("会话「${session.title}」(id=$id) 消息（共 ${all.size} 条，显示序号 $start~${all.size - 1}）：\n")
        var total = 0
        for (i in start until all.size) {
            val m = all[i]
            val label = when (m.role) {
                "user" -> "用户"; "assistant" -> "AI"
                "agent_step" -> "工具步骤"; "search", "link", "status" -> "系统"
                else -> m.role
            }
            val raw = if (m.role == "user" || m.role == "assistant") m.content.trim() else "（${m.role} 消息）"
            val body = if (raw.length > 300) raw.take(300) + "…" else raw
            val line = "#$i [$label] $body\n"
            if (total + line.length > 4000) { sb.append("…（内容过长已截断）"); break }
            sb.append(line); total += line.length
        }
        return ToolResult(sb.toString().trimEnd(), true, "读取「${session.title}」")
    }
}

/** 按关键词搜索会话（标题或正文）。 */
class SearchSessionsTool : Tool {
    override val name = "search_sessions"
    override val description = "按关键词搜索会话（匹配标题或任意消息正文），返回命中的会话列表。"
    override val risk = RiskLevel.READ
    override val group = ToolGroup.SESSION
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf("query" to mapOf("type" to "string", "description" to "搜索关键词")),
        "required" to listOf("query")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val q = args.str("query") ?: return ToolResult("缺少 query 参数", false, "参数错误")
        val hits = ctx.vm.sessions.filter { s ->
            s.title.contains(q, ignoreCase = true) ||
                s.messages.any { it.content.contains(q, ignoreCase = true) }
        }
        if (hits.isEmpty()) return ToolResult("未找到包含「$q」的会话。", true, "0 命中")
        val txt = hits.joinToString("\n") { it.oneLine(ctx.sessionId, ctx.prefs) }
        return ToolResult("命中「$q」的会话（${hits.size}）：\n$txt", true, "命中 ${hits.size} 个")
    }
}

/** 新建会话。 */
class CreateSessionTool : Tool {
    override val name = "create_session"
    override val description = "新建一个会话（可选标题与预设 id/名称）。默认不切换；activate=true 则同时切为当前会话。返回新会话 id。"
    override val risk = RiskLevel.WRITE
    override val group = ToolGroup.SESSION
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "title" to mapOf("type" to "string", "description" to "会话标题，可留空（默认「新对话」）"),
            "preset" to mapOf("type" to "string", "description" to "预设 id 或名称，可留空（用默认预设）"),
            "activate" to mapOf("type" to "boolean", "description" to "是否创建后立即切换过去，默认 false")
        ),
        "required" to emptyList<String>()
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val title = args.str("title") ?: "新对话"
        val presetArg = args.str("preset")
        val activate = args.boolOrNull("activate") ?: false
        var newId = ""
        withContext(Dispatchers.Main) {
            val ds = loadDefaultSessionSettings(ctx.prefs)
            val pid = if (presetArg != null) {
                val all = getAllRolePresets(ctx.prefs)
                all.firstOrNull { it.id == presetArg }?.id
                    ?: all.firstOrNull { it.name == presetArg }?.id
                    ?: loadDefaultPresetId(ctx.prefs)
            } else loadDefaultPresetId(ctx.prefs)
            val new = ChatSession(
                id = generateId(), title = title,
                temperature = ds.temperature, maxTokens = ds.maxTokens,
                includeSystemTime = ds.includeSystemTime, presetId = pid,
                sessionSettings = ds
            )
            val opening = findRolePresetById(ctx.prefs, pid)?.effectiveOpeningLines()?.randomOrNull()
            if (!opening.isNullOrEmpty()) new.messages.add(ChatMessage(role = "assistant", content = opening))
            ctx.vm.sessions.add(0, new)
            if (activate) ctx.vm.activeSessionIdState.value = new.id
            ctx.vm.saveAll()
            newId = new.id
        }
        return ToolResult(
            "已创建会话「$title」(id=$newId)${if (activate) "，并切换过去" else ""}。", true,
            "新建「$title」"
        )
    }
}

/** 切换当前活动会话。 */
class SwitchSessionTool : Tool {
    override val name = "switch_session"
    override val description = "切换当前活动会话（按 id 或标题）。注意：本轮回复仍写入原会话。"
    override val risk = RiskLevel.LOW
    override val group = ToolGroup.SESSION
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf("id" to mapOf("type" to "string", "description" to "目标会话 id 或标题")),
        "required" to listOf("id")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val key = args.str("id") ?: return ToolResult("缺少 id 参数", false, "参数错误")
        val s = ctx.vm.sessions.find { it.id == key }
            ?: ctx.vm.sessions.find { it.title == key }
            ?: ctx.vm.sessions.firstOrNull { it.title.contains(key, ignoreCase = true) }
            ?: return ToolResult("未找到会话「$key」。", false, "未找到")
        withContext(Dispatchers.Main) {
            ctx.vm.activeSessionIdState.value = s.id
            ctx.vm.saveAll()
        }
        return ToolResult("已切换到会话「${s.title}」。", true, "切换→${s.title}")
    }
}

/** 重命名会话。 */
class RenameSessionTool : Tool {
    override val name = "rename_session"
    override val description = "重命名会话。id 留空则重命名当前会话。"
    override val risk = RiskLevel.WRITE
    override val group = ToolGroup.SESSION
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "title" to mapOf("type" to "string", "description" to "新标题"),
            "id" to mapOf("type" to "string", "description" to "会话 id；留空为当前会话")
        ),
        "required" to listOf("title")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val title = args.str("title") ?: return ToolResult("缺少 title 参数", false, "参数错误")
        val id = args.str("id") ?: ctx.sessionId
        val session = ctx.vm.sessions.find { it.id == id }
            ?: return ToolResult("未找到会话 id=$id。", false, "未找到")
        withContext(Dispatchers.Main) {
            session.title = title
            session.updatedAt = System.currentTimeMillis()
            ctx.vm.saveAll()
        }
        return ToolResult("已将会话重命名为「$title」。", true, "重命名→$title")
    }
}

/** 置顶/取消置顶会话。 */
class PinSessionTool : Tool {
    override val name = "pin_session"
    override val description = "置顶或取消置顶会话。pinned 省略时切换当前状态。id 留空为当前会话。"
    override val risk = RiskLevel.LOW
    override val group = ToolGroup.SESSION
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "id" to mapOf("type" to "string", "description" to "会话 id；留空为当前会话"),
            "pinned" to mapOf("type" to "boolean", "description" to "true 置顶 / false 取消；省略则切换")
        ),
        "required" to emptyList<String>()
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val id = args.str("id") ?: ctx.sessionId
        val session = ctx.vm.sessions.find { it.id == id }
            ?: return ToolResult("未找到会话 id=$id。", false, "未找到")
        var nowPinned = false
        withContext(Dispatchers.Main) {
            val target = args.boolOrNull("pinned") ?: !session.pinned
            session.pinned = target
            nowPinned = target
            ctx.vm.saveAll()
        }
        return ToolResult(
            "已${if (nowPinned) "置顶" else "取消置顶"}会话「${session.title}」。", true,
            if (nowPinned) "置顶" else "取消置顶"
        )
    }
}

/** 删除会话（不可逆）。 */
class DeleteSessionTool : Tool {
    override val name = "delete_session"
    override val description = "删除一个会话（不可逆）。不能删除当前正在对话的会话。"
    override val risk = RiskLevel.DESTRUCTIVE
    override val group = ToolGroup.SESSION
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf("id" to mapOf("type" to "string", "description" to "要删除的会话 id")),
        "required" to listOf("id")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val id = args.str("id") ?: return ToolResult("缺少 id 参数", false, "参数错误")
        if (id == ctx.sessionId) return ToolResult("不能删除当前正在对话的会话。", false, "拒绝")
        val target = ctx.vm.sessions.find { it.id == id }
            ?: return ToolResult("未找到会话 id=$id。", false, "未找到")
        val name = target.title
        withContext(Dispatchers.Main) {
            ctx.vm.sessions.removeAll { it.id == id }
            if (ctx.vm.activeSessionIdState.value == id) {
                ctx.vm.activeSessionIdState.value = ctx.vm.sessions.firstOrNull()?.id ?: ""
            }
            ctx.vm.saveAll()
        }
        return ToolResult("已删除会话「$name」。", true, "删除「$name」")
    }
}

/** 修改会话内某条消息正文（「改内容」）。 */
class EditSessionMessageTool : Tool {
    override val name = "edit_session_message"
    override val description = "修改某会话中指定序号消息的正文。先用 read_session 获取序号。id 留空为当前会话。"
    override val risk = RiskLevel.WRITE
    override val group = ToolGroup.SESSION
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "index" to mapOf("type" to "integer", "description" to "消息序号（read_session 中的 #序号）"),
            "content" to mapOf("type" to "string", "description" to "新正文"),
            "id" to mapOf("type" to "string", "description" to "会话 id；留空为当前会话")
        ),
        "required" to listOf("index", "content")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val index = args.intOrNull("index") ?: return ToolResult("缺少 index 参数", false, "参数错误")
        val content = args.str("content") ?: return ToolResult("缺少 content 参数", false, "参数错误")
        val id = args.str("id") ?: ctx.sessionId
        val session = ctx.vm.sessions.find { it.id == id }
            ?: return ToolResult("未找到会话 id=$id。", false, "未找到")
        if (index < 0 || index >= session.messages.size) {
            return ToolResult("序号 $index 越界（该会话共 ${session.messages.size} 条）。", false, "越界")
        }
        if (id == ctx.sessionId && index == session.messages.lastIndex) {
            return ToolResult("不能修改当前会话正在生成的最后一条消息。", false, "拒绝")
        }
        withContext(Dispatchers.Main) {
            session.messages[index] = session.messages[index].copy(content = content)
            session.updatedAt = System.currentTimeMillis()
            ctx.vm.saveAll()
        }
        return ToolResult("已修改会话「${session.title}」第 $index 条消息。", true, "改 #$index")
    }
}

/** 删除会话内某条消息（不可逆）。 */
class DeleteSessionMessageTool : Tool {
    override val name = "delete_session_message"
    override val description = "删除某会话中指定序号的消息（不可逆）。先用 read_session 获取序号。id 留空为当前会话。"
    override val risk = RiskLevel.DESTRUCTIVE
    override val group = ToolGroup.SESSION
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "index" to mapOf("type" to "integer", "description" to "消息序号（read_session 中的 #序号）"),
            "id" to mapOf("type" to "string", "description" to "会话 id；留空为当前会话")
        ),
        "required" to listOf("index")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val index = args.intOrNull("index") ?: return ToolResult("缺少 index 参数", false, "参数错误")
        val id = args.str("id") ?: ctx.sessionId
        val session = ctx.vm.sessions.find { it.id == id }
            ?: return ToolResult("未找到会话 id=$id。", false, "未找到")
        if (index < 0 || index >= session.messages.size) {
            return ToolResult("序号 $index 越界（该会话共 ${session.messages.size} 条）。", false, "越界")
        }
        if (id == ctx.sessionId && index == session.messages.lastIndex) {
            return ToolResult("不能删除当前会话正在生成的最后一条消息。", false, "拒绝")
        }
        withContext(Dispatchers.Main) {
            session.messages.removeAt(index)
            session.updatedAt = System.currentTimeMillis()
            ctx.vm.saveAll()
        }
        return ToolResult("已删除会话「${session.title}」第 $index 条消息。", true, "删 #$index")
    }
}
