package com.example.myapp.agent

import com.example.myapp.addMemory
import com.example.myapp.deleteMemory
import com.example.myapp.loadMemory
import com.example.myapp.searchMemory
import com.example.myapp.updateMemory
import com.google.gson.JsonObject

// ═══════════════════════════════════════════════════
//  记忆工具：让模型自主管理用户长期记忆
//  （记忆库存于 SharedPreferences，读写无需切主线程）
// ═══════════════════════════════════════════════════

/** 保存一条长期记忆。 */
class SaveMemoryTool : Tool {
    override val name = "save_memory"
    override val description = "记住一条关于用户的长期事实（偏好、身份、目标、正在进行的项目等）。当用户透露值得长期记住的信息时主动调用；相同内容会自动去重。"
    override val risk = RiskLevel.WRITE
    override val group = ToolGroup.MEMORY
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "content" to mapOf("type" to "string", "description" to "要记住的事实，一句话、具体明确"),
            "category" to mapOf("type" to "string", "description" to "分类，如 偏好/身份/项目，可留空")
        ),
        "required" to listOf("content")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val content = args.str("content") ?: return ToolResult("缺少 content 参数", false, "参数错误")
        val item = addMemory(ctx.prefs, content, args.strOrEmpty("category"))
        return if (item != null) ToolResult("已记住：${item.content}", true, "记住「${item.content.take(16)}」")
        else ToolResult("该内容已存在于记忆中，无需重复记录。", true, "已存在")
    }
}

/** 按关键词检索记忆。 */
class RecallMemoryTool : Tool {
    override val name = "recall_memory"
    override val description = "从长期记忆中按关键词检索用户相关信息。query 留空则返回全部记忆。"
    override val risk = RiskLevel.READ
    override val group = ToolGroup.MEMORY
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "query" to mapOf("type" to "string", "description" to "检索关键词；留空返回全部")
        ),
        "required" to emptyList<String>()
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val q = args.strOrEmpty("query")
        val items = searchMemory(ctx.prefs, q)
        if (items.isEmpty()) return ToolResult(
            if (q.isBlank()) "记忆库为空。" else "未检索到与「$q」相关的记忆。", true, "0 条"
        )
        val txt = items.joinToString("\n") {
            "- id=${it.id}${if (it.category.isNotEmpty()) " [${it.category}]" else ""} ${it.content}"
        }
        return ToolResult("记忆检索结果（${items.size}）：\n$txt", true, "命中 ${items.size} 条")
    }
}

/** 列出全部记忆。 */
class ListMemoryTool : Tool {
    override val name = "list_memory"
    override val description = "列出所有已保存的长期记忆（含 id 与分类）。"
    override val risk = RiskLevel.READ
    override val group = ToolGroup.MEMORY
    override val parameters = mapOf("type" to "object", "properties" to emptyMap<String, Any>())

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val items = loadMemory(ctx.prefs)
        if (items.isEmpty()) return ToolResult("记忆库为空。", true, "0 条")
        val txt = items.joinToString("\n") {
            "- id=${it.id}${if (it.category.isNotEmpty()) " [${it.category}]" else ""} ${it.content}"
        }
        return ToolResult("全部记忆（${items.size}）：\n$txt", true, "共 ${items.size} 条")
    }
}

/** 修改一条记忆。 */
class UpdateMemoryTool : Tool {
    override val name = "update_memory"
    override val description = "按 id 修改一条记忆的正文或分类。先用 recall_memory / list_memory 获取 id。"
    override val risk = RiskLevel.WRITE
    override val group = ToolGroup.MEMORY
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "id" to mapOf("type" to "string", "description" to "记忆条目 id"),
            "content" to mapOf("type" to "string", "description" to "新正文（可选）"),
            "category" to mapOf("type" to "string", "description" to "新分类（可选）")
        ),
        "required" to listOf("id")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val id = args.str("id") ?: return ToolResult("缺少 id 参数", false, "参数错误")
        val ok = updateMemory(
            ctx.prefs, id, args.str("content"),
            args.get("category")?.takeIf { !it.isJsonNull }?.asString
        )
        return if (ok) ToolResult("已更新记忆 id=$id。", true, "更新记忆")
        else ToolResult("未找到记忆 id=$id。", false, "未找到")
    }
}

/** 删除一条记忆（不可逆）。 */
class ForgetMemoryTool : Tool {
    override val name = "forget_memory"
    override val description = "按 id 删除一条长期记忆（不可逆）。先用 recall_memory / list_memory 获取 id。"
    override val risk = RiskLevel.DESTRUCTIVE
    override val group = ToolGroup.MEMORY
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf("id" to mapOf("type" to "string", "description" to "要删除的记忆条目 id")),
        "required" to listOf("id")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val id = args.str("id") ?: return ToolResult("缺少 id 参数", false, "参数错误")
        val removed = deleteMemory(ctx.prefs, id)
        return if (removed != null) ToolResult("已忘记：${removed.content}", true, "忘记「${removed.content.take(16)}」")
        else ToolResult("未找到记忆 id=$id。", false, "未找到")
    }
}
