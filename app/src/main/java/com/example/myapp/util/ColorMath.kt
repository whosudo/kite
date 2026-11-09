package com.example.myapp.util

/**
 * 纯 Kotlin 的十六进制颜色亮度计算（0..1），用于「自定义气泡色 → 文字该用深还是浅」。
 *
 * 刻意不依赖 `android.graphics.Color`：那样在 JVM 单测里（`isReturnDefaultValues = true`）
 * 会恒返回 0，测不出真实行为。支持 `#RGB`、`#RRGGBB`、`#AARRGGBB`（忽略 alpha），`#` 可省。
 * 无法解析返回 null，调用方据此回退到主题色。
 */
internal fun hexLuminance(hex: String): Float? {
    val h = hex.trim().removePrefix("#")
    val rgb = when (h.length) {
        3 -> h.map { "$it$it" }.joinToString("")
        6 -> h
        8 -> h.substring(2) // #AARRGGBB → 取 RGB
        else -> return null
    }
    if (!rgb.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
    val r = rgb.substring(0, 2).toInt(16)
    val g = rgb.substring(2, 4).toInt(16)
    val b = rgb.substring(4, 6).toInt(16)
    return (0.299f * r + 0.587f * g + 0.114f * b) / 255f
}
