package com.example.myapp

import com.example.myapp.util.sanitizeFileName

// ═══════════════════════ 待发送消息的加工 ═══════════════════════
//
// 把 UI 层的「已附加文件 + 输入框文字」加工成发给 API 的载荷。
// 从 `Screens.kt` 的 `sendMessage()` 里抽出——**纯函数，不碰状态、不碰网络**，
// 因此可以被 JVM 单测直接覆盖（原先这些规则埋在 484 行的 Composable 局部函数里，
// 只能靠真机手验）。

/** 一条待发送消息加工后的结果。
 *
 * @param attachments 多模态附件（图片走这里，带推断出的 mimeType）
 * @param textForApi  最终发给模型的文本（非图片文件的内容已拼成前缀）
 * @param imageCount  图片数量，供调用方做「模型不支持图片」预判
 */
data class OutboundPayload(
    val attachments: List<MessageAttachment>,
    val textForApi: String,
    val imageCount: Int
)

/** 非图片附件拼成的前缀标题。 */
private const val ATTACHMENT_HEADER = "## 📎 附件内容"

/**
 * 由 UI 附件列表与输入文本构造 API 载荷。
 *
 * 三条规则（都是实测踩过的，改动前先跑 `OutboundMessageTest`）：
 * 1. **图片走多模态**：只有图片进 [OutboundPayload.attachments]，并推断 mimeType；
 *    mime 推断不出时兜底 `image/jpeg`（多数网关认这个，认不出的会让请求整体失败）。
 * 2. **非图片文件拼文本前缀**：内容以 `## 📎 附件内容` 开头，多个文件用 `---` 分隔，
 *    文件名经 `sanitizeFileName` 净化（避免 `[` `]` `#` 等破坏 Markdown 结构）。
 * 3. **没有非图片文件时文本原样返回**：不加空前缀，否则模型会看到一个莫名的标题。
 */
fun buildOutboundPayload(files: List<AttachedFile>, textInput: String): OutboundPayload {
    val attachments = files.map { af ->
        val mime = if (af.isImage) when (af.type) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "bmp" -> "image/bmp"
            else -> "image/jpeg"
        } else ""
        MessageAttachment(
            name = af.name,
            type = af.type,
            isImage = af.isImage,
            base64Data = af.base64Data,
            contentForApi = af.content,
            mimeType = mime
        )
    }

    val nonImageFiles = files.filter { !it.isImage }
    val filePrefix = if (nonImageFiles.isNotEmpty()) {
        ATTACHMENT_HEADER + "\n\n" + nonImageFiles.joinToString("\n\n---\n\n") {
            "### ${sanitizeFileName(it.name)}\n\n${it.content}"
        } + "\n\n---\n\n"
    } else ""

    return OutboundPayload(
        attachments = attachments,
        textForApi = if (filePrefix.isNotEmpty()) filePrefix + textInput else textInput,
        imageCount = files.count { it.isImage }
    )
}
