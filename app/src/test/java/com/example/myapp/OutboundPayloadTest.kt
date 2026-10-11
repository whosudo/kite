package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `buildOutboundPayload` 的回归。
 *
 * 这些规则原先埋在 `Screens.kt` 的 `sendMessage()` 里（484 行的 Composable 局部函数），
 * 只能靠真机手验；现在抽成纯函数后可以在 JVM 上钉住。
 */
class OutboundPayloadTest {

    private fun file(
        name: String,
        type: String,
        isImage: Boolean,
        content: String = "内容",
        base64: String = ""
    ) = AttachedFile(
        name = name, content = content, uri = "file:///tmp/$name",
        type = type, isImage = isImage, base64Data = base64
    )

    // ── 空输入 ──

    @Test
    fun `空附件空文本得到空载荷`() {
        val p = buildOutboundPayload(emptyList(), "")
        assertTrue(p.attachments.isEmpty())
        assertEquals("", p.textForApi)
        assertEquals(0, p.imageCount)
    }

    @Test
    fun `只有文本没有附件时文本原样返回`() {
        val p = buildOutboundPayload(emptyList(), "你好")
        assertEquals("你好", p.textForApi)
        assertFalse("没有非图片文件时不该加附件前缀", p.textForApi.contains("附件内容"))
    }

    // ── 图片走多模态 ──

    @Test
    fun `图片 mime 按类型推断`() {
        val cases = mapOf(
            "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "png" to "image/png",
            "gif" to "image/gif", "webp" to "image/webp", "bmp" to "image/bmp"
        )
        for ((ext, mime) in cases) {
            val p = buildOutboundPayload(listOf(file("a.$ext", ext, isImage = true)), "x")
            assertEquals("$ext 应推断为 $mime", mime, p.attachments.single().mimeType)
        }
    }

    @Test
    fun `图片类型未知时兜底 image_jpeg`() {
        // 多数网关认 image/jpeg；推断不出时不能留空，否则请求整体失败
        val p = buildOutboundPayload(listOf(file("a.heic", "heic", isImage = true)), "x")
        assertEquals("image/jpeg", p.attachments.single().mimeType)
    }

    @Test
    fun `非图片文件的 mime 为空字符串`() {
        val p = buildOutboundPayload(listOf(file("a.txt", "txt", isImage = false)), "x")
        assertEquals("", p.attachments.single().mimeType)
    }

    @Test
    fun `图片也进 attachments 列表且 base64 透传`() {
        val p = buildOutboundPayload(
            listOf(file("a.png", "png", isImage = true, base64 = "AAAA")), "x"
        )
        assertEquals(1, p.imageCount)
        assertEquals("AAAA", p.attachments.single().base64Data)
        assertEquals("a.png", p.attachments.single().name)
        assertTrue(p.attachments.single().isImage)
    }

    // ── 非图片文件拼文本前缀 ──

    @Test
    fun `单个非图片文件拼出标题与内容`() {
        val p = buildOutboundPayload(listOf(file("笔记.txt", "txt", isImage = false, content = "正文")), "问题")
        assertEquals("## 📎 附件内容\n\n### 笔记.txt\n\n正文\n\n---\n\n问题", p.textForApi)
    }

    @Test
    fun `多个非图片文件用分隔线拼接且保持顺序`() {
        val p = buildOutboundPayload(
            listOf(
                file("1.txt", "txt", isImage = false, content = "甲"),
                file("2.txt", "txt", isImage = false, content = "乙")
            ),
            "问题"
        )
        assertTrue(p.textForApi.startsWith("## 📎 附件内容\n\n"))
        assertTrue(p.textForApi.contains("### 1.txt\n\n甲"))
        assertTrue(p.textForApi.contains("### 2.txt\n\n乙"))
        assertTrue(p.textForApi.contains("\n\n---\n\n"))
        assertTrue(p.textForApi.endsWith("问题"))
        // 顺序必须保持：1 在 2 之前
        assertTrue(p.textForApi.indexOf("1.txt") < p.textForApi.indexOf("2.txt"))
    }

    @Test
    fun `文件名中的 Markdown 危险字符被净化`() {
        val p = buildOutboundPayload(
            listOf(file("a[b]#c|d.txt", "txt", isImage = false, content = "x")), "q"
        )
        assertTrue("文件名不该残留方括号/井号/竖线: ${p.textForApi}", p.textForApi.contains("### a_b__c_d.txt"))
    }

    @Test
    fun `图片不进文本前缀`() {
        val p = buildOutboundPayload(
            listOf(file("a.png", "png", isImage = true, content = "不该出现")), "q"
        )
        assertFalse("图片内容不该拼进文本", p.textForApi.contains("不该出现"))
        assertFalse(p.textForApi.contains("附件内容"))
        assertEquals("q", p.textForApi)
    }

    @Test
    fun `图片与非图片混合时各走各路`() {
        val p = buildOutboundPayload(
            listOf(
                file("图.png", "png", isImage = true),
                file("文.txt", "txt", isImage = false, content = "文件正文")
            ),
            "提问"
        )
        assertEquals(1, p.imageCount)
        assertEquals(2, p.attachments.size)
        assertTrue(p.textForApi.contains("### 文.txt\n\n文件正文"))
        assertTrue(p.textForApi.endsWith("提问"))
        // 图片的 content 不该泄漏到文本里
        assertFalse(p.textForApi.contains("图.png"))
    }

    // ── contentForApi 语义 ──

    @Test
    fun `contentForApi 原样透传不拼前缀`() {
        val p = buildOutboundPayload(listOf(file("a.txt", "txt", isImage = false, content = "原文")), "q")
        assertEquals("原文", p.attachments.single().contentForApi)
    }
}
