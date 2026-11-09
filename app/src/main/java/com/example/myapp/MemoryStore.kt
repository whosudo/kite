package com.example.myapp

import android.content.SharedPreferences
import com.example.myapp.data.PrefsKeys
import com.google.gson.reflect.TypeToken

// ═══════════════════════ 结构化主动记忆库 ═══════════════════════
//
// 取代旧的单串 globalMemory：以条目形式存储用户长期事实，
// 支持模型经工具自主「增/查/改/删」，并按需渐进注入系统提示。

/**
 * 结构化长期记忆条目。
 *
 * `id`/`content` 必须带默认值，理由同 `Models.kt` 的 [ApiProvider]：缺默认值会让 Kotlin
 * 不生成无参构造，Gson 对缺字段的旧 JSON 走 Unsafe 分配，`category`/时间戳全变 null，
 * 在 `buildMemoryPrompt()` 里抛 NPE 并被 catch 吞掉 → 表现为「长期记忆莫名全丢」。
 */
data class MemoryItem(
    val id: String = "",
    val content: String = "",
    val category: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

// key 常量统一登记在 data/PrefsKeys.kt
private val MEMORY_KEY get() = PrefsKeys.MEMORY_STORE
private val MEMORY_MIGRATED_KEY get() = PrefsKeys.MEMORY_MIGRATED

/**
 * 串行化「读—改—写」的锁。
 *
 * 记忆的写入方横跨两个线程：关键词自动提炼在主线程（Screens.kt），
 * 而 5 个记忆工具跑在 AgentEngine 的 `Dispatchers.IO` 里。两边同时改就是
 * 后写覆盖先写——用户会发现"明明记过的事又问我一遍"。
 * 这些操作都是低频的用户级动作，用一把粗粒度锁足够，也比引 Mutex 简单。
 */
private val memoryLock = Any()

fun loadMemory(prefs: SharedPreferences): List<MemoryItem> {
    val json = prefs.getString(MEMORY_KEY, null) ?: return emptyList()
    return try {
        val type = object : TypeToken<List<MemoryItem>>() {}.type
        val items: List<MemoryItem> = gson.fromJson(json, type)
        items
    } catch (_: Exception) {
        emptyList()
    }
}

fun saveMemory(prefs: SharedPreferences, items: List<MemoryItem>) {
    prefs.edit().putString(MEMORY_KEY, gson.toJson(items)).apply()
}

private fun newMemId(): String =
    "mem_${System.currentTimeMillis()}_${(0..9999).random()}"

/** 规范化文本用于去重比较。 */
private fun normalizeMem(s: String): String =
    s.trim().lowercase().replace(Regex("\\s+"), " ")

/** 新增一条记忆（按规范化文本去重）；成功返回新条目，重复/空则返回 null。 */
fun addMemory(prefs: SharedPreferences, content: String, category: String = ""): MemoryItem? = synchronized(memoryLock) {
    val text = content.trim()
    if (text.isEmpty()) return null
    val items = loadMemory(prefs).toMutableList()
    val norm = normalizeMem(text)
    if (items.any { normalizeMem(it.content) == norm }) return null
    val item = MemoryItem(id = newMemId(), content = text, category = category.trim())
    items.add(item)
    saveMemory(prefs, items)
    item
}

/** 按 id 更新记忆的正文/分类；成功返回 true。 */
fun updateMemory(prefs: SharedPreferences, id: String, content: String?, category: String?): Boolean = synchronized(memoryLock) {
    val items = loadMemory(prefs).toMutableList()
    val idx = items.indexOfFirst { it.id == id }
    if (idx < 0) return false
    var it = items[idx]
    if (!content.isNullOrBlank()) it = it.copy(content = content.trim())
    if (category != null) it = it.copy(category = category.trim())
    items[idx] = it.copy(updatedAt = System.currentTimeMillis())
    saveMemory(prefs, items)
    true
}

/** 按 id 删除记忆；成功返回被删条目，否则 null。 */
fun deleteMemory(prefs: SharedPreferences, id: String): MemoryItem? = synchronized(memoryLock) {
    val items = loadMemory(prefs)
    val target = items.firstOrNull { it.id == id } ?: return null
    saveMemory(prefs, items.filter { it.id != id })
    target
}

/** 关键词检索（正文或分类命中）；空查询返回全部。 */
fun searchMemory(prefs: SharedPreferences, query: String): List<MemoryItem> {
    val q = query.trim()
    if (q.isEmpty()) return loadMemory(prefs)
    return loadMemory(prefs).filter {
        it.content.contains(q, ignoreCase = true) || it.category.contains(q, ignoreCase = true)
    }
}

/** 首次把旧 globalMemory 按行拆分迁移为条目（幂等）。 */
fun migrateGlobalMemoryIfNeeded(prefs: SharedPreferences, globalMemory: String) = synchronized(memoryLock) {
    if (prefs.getBoolean(MEMORY_MIGRATED_KEY, false)) return
    if (globalMemory.isNotBlank() && loadMemory(prefs).isEmpty()) {
        val items = globalMemory.split("\n")
            .map { it.trim().removePrefix("- ").trim() }
            .filter { it.isNotEmpty() }
            .map { MemoryItem(id = newMemId(), content = it) }
        if (items.isNotEmpty()) saveMemory(prefs, items)
    }
    prefs.edit().putBoolean(MEMORY_MIGRATED_KEY, true).apply()
}

/** 从模型输出解析 JSON 字符串数组，容忍 ```json 包裹与前后噪声。 */
fun parseMemoryArray(raw: String): List<String> {
    val s = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    val start = s.indexOf('[')
    val end = s.lastIndexOf(']')
    if (start < 0 || end <= start) return emptyList()
    return try {
        val type = object : TypeToken<List<String>>() {}.type
        val list: List<String> = gson.fromJson(s.substring(start, end + 1), type) ?: emptyList()
        list.map { it.trim() }.filter { it.isNotEmpty() && it.length <= 100 }
    } catch (_: Exception) {
        emptyList()
    }
}

/**
 * 构建注入系统提示的记忆片段（渐进披露）。
 * 条目总量在预算内则全量注入；超预算则注入前若干条 + 计数提示，引导模型用 recall_memory 检索。
 * 无记忆时返回空串。
 */
fun buildMemoryPrompt(prefs: SharedPreferences): String {
    val items = loadMemory(prefs)
    if (items.isEmpty()) return ""
    val header = "【用户长期记忆（请在回答时参考；如需更多可调用 recall_memory 检索）】"
    val budget = 1500
    val full = items.joinToString("\n") { "- ${it.content}" }
    if (full.length <= budget) return "$header\n$full"
    val sb = StringBuilder(header).append('\n')
    var used = 0
    var shown = 0
    for (m in items) {
        val line = "- ${m.content}\n"
        if (used + line.length > budget) break
        sb.append(line); used += line.length; shown++
    }
    if (shown < items.size) {
        sb.append("…（另有 ${items.size - shown} 条记忆，可用 recall_memory 按关键词检索）")
    }
    return sb.toString().trimEnd()
}
