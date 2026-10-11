package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 长期记忆库的 JVM 单元测试。
 *
 * 覆盖去重、CRUD、渐进披露预算、旧数据迁移，以及**并发写入不丢条目**
 * （主线程的关键词提炼与 IO 线程的记忆工具同时写，过去会互相覆盖）。
 */
class MemoryStoreTest {

    // ── 去重 ────────────────────────────────────────

    @Test
    fun addMemory_dedupesOnNormalizedText() {
        val p = FakeSharedPreferences()

        val first = addMemory(p, "  用户是 Android 开发者  ")
        assertNotNull(first)

        // 大小写不同、以及连续空白/制表符的差异都应视为同一条
        assertNull(addMemory(p, "用户是 android 开发者"))
        assertNull(addMemory(p, "用户是\tAndroid   开发者"))
        // 注意：空白只是被压成单个空格，不会被删除——"用户 是" 与 "用户是" 是两条不同的记忆
        assertNotNull(addMemory(p, "用户 是 Android 开发者"))

        assertEquals(2, loadMemory(p).size)
    }

    @Test
    fun addMemory_rejectsBlank() {
        val p = FakeSharedPreferences()
        assertNull(addMemory(p, "   "))
        assertNull(addMemory(p, ""))
        assertTrue(loadMemory(p).isEmpty())
    }

    @Test
    fun addMemory_trimsAndKeepsCategory() {
        val p = FakeSharedPreferences()
        val item = addMemory(p, "  喜欢深色模式 ", "  偏好 ")
        assertNotNull(item)
        assertEquals("喜欢深色模式", item!!.content)
        assertEquals("偏好", item.category)
    }

    // ── CRUD ────────────────────────────────────────

    @Test
    fun updateMemory_changesContentAndCategory() {
        val p = FakeSharedPreferences()
        val item = addMemory(p, "旧内容", "旧分类")!!

        assertTrue(updateMemory(p, item.id, "新内容", "新分类"))

        val loaded = loadMemory(p).single()
        assertEquals("新内容", loaded.content)
        assertEquals("新分类", loaded.category)
        assertTrue("updatedAt 应被刷新", loaded.updatedAt > 0)
    }

    @Test
    fun updateMemory_unknownIdReturnsFalse() {
        val p = FakeSharedPreferences()
        assertFalse(updateMemory(p, "nope", "x", null))
    }

    @Test
    fun deleteMemory_removesOnlyTarget() {
        val p = FakeSharedPreferences()
        val a = addMemory(p, "甲")!!
        addMemory(p, "乙")

        assertEquals(a, deleteMemory(p, a.id))

        val left = loadMemory(p)
        assertEquals(1, left.size)
        assertEquals("乙", left[0].content)
    }

    @Test
    fun searchMemory_matchesContentOrCategory_caseInsensitive() {
        val p = FakeSharedPreferences()
        addMemory(p, "用户在用 Kotlin", "技术栈")
        addMemory(p, "用户养猫", "生活")

        assertEquals(1, searchMemory(p, "kotlin").size)
        assertEquals(1, searchMemory(p, "技术").size)
        assertEquals(2, searchMemory(p, "用户").size)
        assertEquals(2, searchMemory(p, "").size)   // 空查询返回全部
    }

    // ── 渐进披露预算 ──────────────────────────────────

    @Test
    fun buildMemoryPrompt_injectsAllWhenWithinBudget() {
        val p = FakeSharedPreferences()
        addMemory(p, "短记忆一")
        addMemory(p, "短记忆二")

        val prompt = buildMemoryPrompt(p)

        assertTrue(prompt.contains("短记忆一"))
        assertTrue(prompt.contains("短记忆二"))
        assertFalse("预算内不应出现省略提示", prompt.contains("另有"))
    }

    @Test
    fun buildMemoryPrompt_truncatesBeyondBudgetAndHintsRecall() {
        val p = FakeSharedPreferences()
        // 每条约 20 字符，塞 200 条必然超过 1500 字符预算
        repeat(200) { addMemory(p, "记忆条目编号%03d".format(it)) }

        val prompt = buildMemoryPrompt(p)

        assertTrue("超预算必须有计数提示", prompt.contains("另有"))
        assertTrue("必须引导模型改用 recall_memory", prompt.contains("recall_memory"))
        assertTrue("提示里的剩余条数要算对", prompt.contains("另有 ${200 - prompt.lines().count { it.startsWith("- ") }} 条记忆"))
    }

    @Test
    fun buildMemoryPrompt_emptyWhenNoMemory() {
        assertEquals("", buildMemoryPrompt(FakeSharedPreferences()))
    }

    // ── 旧数据迁移 ──────────────────────────────────

    @Test
    fun migrateGlobalMemory_splitsLinesAndStripsBullets() {
        val p = FakeSharedPreferences()
        migrateGlobalMemoryIfNeeded(p, "- 第一条\n第二条\n\n  - 第三条  ")

        val items = loadMemory(p)
        assertEquals(listOf("第一条", "第二条", "第三条"), items.map { it.content })
    }

    @Test
    fun migrateGlobalMemory_isIdempotent() {
        val p = FakeSharedPreferences()
        migrateGlobalMemoryIfNeeded(p, "甲\n乙")
        val after = loadMemory(p).map { it.content }

        // 再来一次不应重复入库
        migrateGlobalMemoryIfNeeded(p, "甲\n乙")
        assertEquals(after, loadMemory(p).map { it.content })
        assertEquals(2, loadMemory(p).size)
    }

    @Test
    fun migrateGlobalMemory_doesNotClobberExistingEntries() {
        val p = FakeSharedPreferences()
        addMemory(p, "已有记忆")
        migrateGlobalMemoryIfNeeded(p, "旧全局记忆")

        assertEquals(listOf("已有记忆"), loadMemory(p).map { it.content })
    }

    // ── 并发 ────────────────────────────────────────

    @Test
    fun concurrentAdds_doNotLoseEntries() {
        val p = FakeSharedPreferences()
        val threads = 8
        val perThread = 5

        val workers = (0 until threads).map { t ->
            Thread {
                repeat(perThread) { i -> addMemory(p, "线程${t}-条目$i") }
            }
        }
        workers.forEach { it.start() }
        workers.forEach { it.join() }

        // 没有锁的时候，后写的线程会整块覆盖先写的，最终远少于 40 条
        assertEquals(threads * perThread, loadMemory(p).size)
        assertEquals(
            (0 until threads).flatMap { t -> (0 until perThread).map { i -> "线程${t}-条目$i" } }.toSet(),
            loadMemory(p).map { it.content }.toSet()
        )
    }
}
