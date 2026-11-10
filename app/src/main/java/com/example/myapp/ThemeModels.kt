package com.example.myapp

// ═══════════════════════ 主题系统 ═══════════════════════

data class ThemePreset(
    val id: String,
    val name: String,
    val lightPrimary: String,
    val darkPrimary: String,
    val isDark: Boolean = false,
    val lightSecondary: String = "",
    val darkSecondary: String = "",
    val lightTertiary: String = "",
    val darkTertiary: String = "",
    val lightSurface: String = "",
    val darkSurface: String = ""
)

data class AppConfig(
    val themeId: String = "calm",
    val isDarkMode: Boolean = false,
    val followSystemTheme: Boolean = false,
    val useDynamicColor: Boolean = false,
    // 自定义主题配色（themeId == "custom" 时生效）
    val customPrimary: String = "",
    val customSecondary: String = "",
    val customSurface: String = "",
    val showAvatars: Boolean = true,
    val userAvatarPath: String = "",
    val aiAvatarPath: String = "",
    val chatBackgroundPath: String = "",
    // 外观自定义
    val messageFontSize: Float = 15f,
    val codeFontSize: Float = 13f,
    val tableFontSize: Float = 12f,
    val statusBarColor: String = "",
    val aiBubbleColor: String = "",
    val userBubbleColor: String = "",
    val codeBlockPreset: String = "dark",
    val codeBlockBgColor: String = "#1A1A2E",
    val codeBlockTextColor: String = "#E0E0E0",
    val codeBlockHeaderColor: String = "#16213E",
    val tableHeaderColor: String = "",
    val tableFullscreenBgColor: String = "",
    val fontScale: Float = 1.0f,
    // 记忆系统
    val memoryEnabled: Boolean = false,
    val globalMemory: String = "",
    // 每轮对话后自动提炼「值得长期记住的用户事实」入库（需 memoryEnabled）。
    val memoryAutoCapture: Boolean = true,
    // AI 功能
    val autoTitle: Boolean = true,
    // 发送按钮图标样式（见 sendButtonStyles）
    val sendButtonStyle: String = "arrow_up",
    /**
     * 主界面顶栏的预设名显示字数。0 = 不显示，-1 = 全部，N = 前 N 字。
     *
     * 与 [sidebarPresetNameChars] **刻意分开**：顶栏空间紧（模型 + 思考 + 预设三胶囊），
     * 侧边栏能容下的长度不同，所以两处各自可调。
     * 取 0 时顶栏只剩「模型名」与「思考强度」。
     */
    val topBarPresetNameChars: Int = 5,
    /**
     * 侧边栏会话行的预设名显示字数。0 = 不显示，-1 = 全部，N = 前 N 字。
     *
     * 取 0 时那一行只剩「N条消息 · 摘要」，即只保留标题相关信息。
     */
    val sidebarPresetNameChars: Int = 5
)

/** 可选发送按钮图标。[id] 持久化在 [AppConfig.sendButtonStyle] 里。 */
data class SendButtonStyleOption(val id: String, val label: String)

val sendButtonStyles = listOf(
    SendButtonStyleOption("arrow_up", "箭头"),
    SendButtonStyleOption("plane", "纸飞机"),
    SendButtonStyleOption("ring_arrow", "圆环箭头"),
    SendButtonStyleOption("spark", "星光"),
    SendButtonStyleOption("double_arrow", "双箭头")
)

// 7 种精心设计的主题，每种都有鲜明的视觉辨识度和良好的对比度
val themePresets = listOf(
    // 0. 纸白靛蓝（Calm Paper）— 重设计默认主题：暖纸白 + 单一靛蓝强调色
    ThemePreset("calm", "纸白靛蓝", "#5B5CE2", "#8D8EFF", false, "#EDEDFC", "#222240", "#B4B5FF", "#B4B5FF", "#FFFFFF", "#18191C"),
    // 1. 经典紫 — 优雅、知性
    ThemePreset("purple", "经典紫", "#7C4DFF", "#B388FF", false, "#E8EAF6", "#4A148C", "#F3E5F5", "#F3E5F5", "#FFFFFF", "#1E1E2E"),
    // 2. 深海蓝 — 专业、冷静
    ThemePreset("ocean", "深海蓝", "#1565C0", "#64B5F6", false, "#E3F2FD", "#0D47A1", "#BBDEFB", "#BBDEFB", "#FAFCFF", "#0A1929"),
    // 3. 翡翠绿 — 清新、自然
    ThemePreset("emerald", "翡翠绿", "#00897B", "#80CBC4", false, "#E0F2F1", "#004D40", "#B2DFDB", "#B2DFDB", "#F5FDFB", "#0D281F"),
    // 4. 琥珀橙 — 温暖、活力
    ThemePreset("amber", "琥珀橙", "#FF8F00", "#FFB74D", false, "#FFF3E0", "#E65100", "#FFE0B2", "#FFE0B2", "#FFFDF8", "#1A1208"),
    // 5. 暮光紫黑 — 时尚、沉浸感
    ThemePreset("twilight", "暮光紫黑", "#AB47BC", "#CE93D8", true, "#2D1B4E", "#1A0A2E", "#9C27B0", "#9C27B0", "#140B22", "#0A0515"),
    // 6. 炭黑金 — 高端、质感
    ThemePreset("charcoal", "炭黑金", "#D4A017", "#FFD54F", true, "#2C2417", "#1A150A", "#FFB300", "#FFB300", "#16130D", "#0A0806")
)

data class CodeBlockThemeColors(
    val bg: String,
    val header: String,
    val text: String
)

val codeBlockPresets = mapOf(
    "dark" to CodeBlockThemeColors("#1B1C20", "#26272C", "#E6E6E3"),
    "monokai" to CodeBlockThemeColors("#272822", "#1E1F1C", "#F8F8F2"),
    "light" to CodeBlockThemeColors("#F5F5F5", "#E8E8E8", "#333333")
)

fun resolveCodeBlockColors(config: AppConfig): CodeBlockThemeColors {
    val preset = codeBlockPresets[config.codeBlockPreset]
    return if (preset != null && config.codeBlockPreset != "custom") {
        preset
    } else {
        CodeBlockThemeColors(config.codeBlockBgColor, config.codeBlockHeaderColor, config.codeBlockTextColor)
    }
}
