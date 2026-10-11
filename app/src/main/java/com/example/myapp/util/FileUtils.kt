package com.example.myapp.util

// ═══════════════════ 文件读取工具 ═══════════════════
//
// 从 Screens.kt 拆出。纯函数、无 Android 依赖，可以直接被 JVM 单元测试覆盖。


internal fun readFileContent(bytes: ByteArray): String {
    val utf8 = String(bytes, Charsets.UTF_8)
    if (!utf8.contains('�')) return utf8
    for (charset in listOf("GB18030", "GBK", "GB2312")) {
        try {
            val decoded = String(bytes, charset(charset))
            if (!decoded.contains('�')) return decoded
        } catch (_: Exception) {}
    }
    return String(bytes, Charsets.ISO_8859_1)
}

internal fun sanitizeFileName(name: String): String =
    name.replace(Regex("[`#|\\[\\]\n\r]"), "_")

