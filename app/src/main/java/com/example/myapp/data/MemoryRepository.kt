package com.example.myapp.data

import android.content.SharedPreferences
import com.example.myapp.MemoryItem
import com.example.myapp.addMemory
import com.example.myapp.deleteMemory
import com.example.myapp.loadMemory
import com.example.myapp.searchMemory
import com.example.myapp.updateMemory

// ═══════════════════ 长期记忆的持久化门面 ═══════════════════
//
// 记忆的读写逻辑在 `MemoryStore.kt`——那是个内聚的模块（条目 CRUD + 去重 +
// 检索 + 一把串行化读改写的锁 + 旧数据迁移），本身没有问题，
// 问题只在于**界面为了调它必须持有 SharedPreferences**。
//
// 这里补的正是那层门面：UI 依赖 [MemoryRepository]，不依赖 Android 存储。
// 实现方直接转调 `MemoryStore` 的函数，所以不存在第二份逻辑
// （去重规则、锁、迁移都只有一处）。
//
// 注意 [MemoryRepository] 的契约**不承诺线程安全**：串行化在实现里
// （`MemoryStore` 的那把锁），调用方按顺序调用即可。

/**
 * 长期记忆条目的读写。
 *
 * 与 `MemoryStore` 顶层函数一一对应，去掉的只是 `prefs` 参数。
 */
interface MemoryRepository {

    /** 全部条目，按存储顺序（写入即追加，故最早的在前）。 */
    fun load(): List<MemoryItem>

    /** 新增一条（按规范化文本去重）；重复或空白返回 null。 */
    fun add(content: String, category: String = ""): MemoryItem?

    /** 按 id 改正文/分类；找不到返回 false。传 null 表示该字段不动。 */
    fun update(id: String, content: String? = null, category: String? = null): Boolean

    /** 按 id 删除；返回被删条目，找不到返回 null。 */
    fun delete(id: String): MemoryItem?

    /** 关键词检索（正文或分类命中）；空查询返回全部。 */
    fun search(query: String): List<MemoryItem>
}

/**
 * [MemoryRepository] 的 SharedPreferences 实现。
 *
 * 只是转发——真正的逻辑仍在 `MemoryStore.kt`，**不要在这里再写一份**，
 * 否则去重规则或那把锁就会分叉。
 */
class PrefsMemoryRepository(private val prefs: SharedPreferences) : MemoryRepository {

    override fun load(): List<MemoryItem> = loadMemory(prefs)

    override fun add(content: String, category: String): MemoryItem? =
        addMemory(prefs, content, category)

    override fun update(id: String, content: String?, category: String?): Boolean =
        updateMemory(prefs, id, content, category)

    override fun delete(id: String): MemoryItem? = deleteMemory(prefs, id)

    override fun search(query: String): List<MemoryItem> = searchMemory(prefs, query)
}
