package com.example.myapp.data

import com.example.myapp.FakeSharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `MemoryRepository` 的门面契约。
 *
 * 真正的逻辑在 `MemoryStore.kt`（那里已有 14 条测试覆盖去重/CRUD/预算/并发）。
 * 这里只钉住"门面没把语义改坏"——因为它是 UI 唯一看到的形状：
 * 参数里少了一个 `prefs`，很容易在转手时漏掉 `category` 或搞错返回值的含义。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class MemoryRepositoryTest {

    private fun repo(): PrefsMemoryRepository =
        PrefsMemoryRepository(FakeSharedPreferences())

    // ── load ──

    @Test
    fun load_emptyByDefault() {
        assertTrue(repo().load().isEmpty())
    }

    @Test
    fun load_returnsWhatWasAdded() {
        val r = repo()
        r.add("甲")
        r.add("乙")
        assertEquals(listOf("甲", "乙"), r.load().map { it.content })
    }

    // ── add ──

    @Test
    fun add_trimsAndKeepsCategory() {
        val item = repo().add("  喜欢深色模式 ", "  偏好 ")!!
        assertEquals("喜欢深色模式", item.content)
        assertEquals("偏好", item.category)
    }

    @Test
    fun add_dedupesOnNormalizedText() {
        val r = repo()
        r.add("  用户是 Android 开发者  ")
        assertNull(r.add("用户是 android 开发者"))     // 大小写 + 空白不同 = 同一条
        assertNull(r.add("用户是\tAndroid   开发者"))
        assertEquals(1, r.load().size)
    }

    @Test
    fun add_rejectsBlank() {
        val r = repo()
        assertNull(r.add("   "))
        assertNull(r.add(""))
        assertTrue(r.load().isEmpty())
    }

    // ── delete ──

    @Test
    fun delete_removesOnlyTarget() {
        val r = repo()
        val a = r.add("甲")!!
        r.add("乙")

        assertEquals(a, r.delete(a.id))
        assertEquals(listOf("乙"), r.load().map { it.content })
    }

    @Test
    fun delete_unknownIdReturnsNull() {
        assertNull(repo().delete("nope"))
    }

    // ── update ──

    @Test
    fun update_changesContentAndKeepsCategory() {
        val r = repo()
        val item = r.add("旧内容", "旧分类")!!

        assertTrue(r.update(item.id, content = "新内容"))

        val loaded = r.load().single()
        assertEquals("新内容", loaded.content)
        assertEquals("分类不该被顺手改掉", "旧分类", loaded.category)
    }

    @Test
    fun update_nullFieldsMeanLeaveAlone() {
        val r = repo()
        val item = r.add("内容", "分类")!!

        r.update(item.id, content = null, category = "新分类")

        val loaded = r.load().single()
        assertEquals("content 没传就不动", "内容", loaded.content)
        assertEquals("新分类", loaded.category)
    }

    @Test
    fun update_blankContentIsIgnored() {
        val r = repo()
        val item = r.add("内容")!!

        assertTrue("调用本身应算成功", r.update(item.id, content = "   "))
        assertEquals("但空白内容不该覆盖已有内容", "内容", r.load().single().content)
    }

    @Test
    fun update_unknownIdReturnsFalse() {
        val r = repo()
        r.add("内容")
        assertTrue("id 不存在时必须返回 false 而不是抛异常", !r.update("nope", content = "x"))
        assertEquals(1, r.load().size)
    }

    // ── search ──

    @Test
    fun search_emptyQueryReturnsAll() {
        val r = repo()
        r.add("用户在用 Kotlin", "技术栈")
        r.add("用户养猫", "生活")
        assertEquals(2, r.search("").size)
        assertEquals(2, r.search("   ").size)
    }

    @Test
    fun search_matchesContentOrCategory() {
        val r = repo()
        r.add("用户在用 Kotlin", "技术栈")
        r.add("用户养猫", "生活")

        assertEquals(1, r.search("kotlin").size)
        assertEquals(1, r.search("生活").size)
        assertTrue(r.search("不相关").isEmpty())
    }
}
