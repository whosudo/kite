package com.example.myapp

import com.example.myapp.util.readFileContent
import com.example.myapp.util.sanitizeFileName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * util/FileUtils.kt 的纯函数回归。
 *
 * 重点覆盖 readFileContent 的**编码回退链**：这是从 Screens.kt 抽出来时一并搬走的逻辑，
 * 此前完全没有测试。回退顺序写死在函数里（UTF-8 → GB18030 → GBK → GB2312 → ISO_8859_1），
 * 任何改动都会静默改变中文文本的解析结果，因此必须钉住。
 */
class FileUtilsTest {

    // ── readFileContent ──

    @Test
    fun `纯 ASCII 原样返回`() {
        val bytes = "hello world".toByteArray(Charsets.UTF_8)
        assertEquals("hello world", readFileContent(bytes))
    }

    @Test
    fun `合法 UTF-8 中文不走回退`() {
        val text = "你好，世界"
        assertEquals(text, readFileContent(text.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun `GB18030 字节按回退链正确解码`() {
        val text = "中文测试内容"
        // 用 GB18030 编码后，UTF-8 解码必然出现替换字符，从而触发回退
        val bytes = text.toByteArray(charset("GB18030"))
        assertEquals(text, readFileContent(bytes))
    }

    @Test
    fun `GBK 字节也能被回退链救回`() {
        val text = "这是GBK编码"
        val bytes = text.toByteArray(charset("GBK"))
        assertEquals(text, readFileContent(bytes))
    }

    @Test
    fun `回退结果不含替换字符`() {
        val text = "混合 mixed 内容 123"
        val bytes = text.toByteArray(charset("GB18030"))
        val out = readFileContent(bytes)
        assertFalse("回退后仍含 U+FFFD 替换字符", out.contains('\uFFFD'))
    }

    @Test
    fun `空数组返回空串`() {
        assertEquals("", readFileContent(ByteArray(0)))
    }

    @Test
    fun `二进制内容不崩溃`() {
        // 高字节随机串：可能触发全部回退失败，最终落到 ISO_8859_1（永不抛异常）
        val bytes = ByteArray(64) { (it * 7 % 256).toByte() }
        val out = readFileContent(bytes)
        assertEquals(64, out.length)
    }

    @Test
    fun `ISO_8859_1 是最后兜底且保留字节一一对应`() {
        // 造一段无法被任何中文编码解析的字节（0x80-0xFF 中的孤立序列）
        val bytes = byteArrayOf(0x41, 0x80.toByte(), 0x81.toByte(), 0x42)
        val out = readFileContent(bytes)
        // 兜底按 Latin-1 逐字节映射，长度必须守恒
        assertEquals(4, out.length)
        assertTrue(out.startsWith("A"))
    }

    // ── sanitizeFileName ──

    @Test
    fun `文件名中的危险字符被替换为下划线`() {
        assertEquals("a_b_c", sanitizeFileName("a`b#c"))
        assertEquals("a_b", sanitizeFileName("a|b"))
        // 方括号的左右两半各自替换，所以是两个下划线
        assertEquals("a_b_", sanitizeFileName("a[b]"))
    }

    @Test
    fun `换行与回车被替换`() {
        assertEquals("a_b", sanitizeFileName("a\nb"))
        assertEquals("a_b", sanitizeFileName("a\rb"))
    }

    @Test
    fun `普通文件名不受影响`() {
        assertEquals("report.txt", sanitizeFileName("report.txt"))
        assertEquals("我的文件.docx", sanitizeFileName("我的文件.docx"))
        assertEquals("a b-c_d.txt", sanitizeFileName("a b-c_d.txt"))
    }

    @Test
    fun `连续危险字符各自替换而不是合并`() {
        assertEquals("___", sanitizeFileName("###"))
    }
}
