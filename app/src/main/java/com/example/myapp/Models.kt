package com.example.myapp

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken

private val gson = Gson()

enum class ThinkingMode(val label: String) {
    OFF("关闭"), LOW("低"), MEDIUM("中"), HIGH("高")
}

// ═══════════════════════ API 提供商 ═══════════════════════

data class ApiProvider(
    val name: String,
    val baseUrl: String,
    val apiKey: String = "",
    val models: List<String> = emptyList()
)

// ═══════════════════════ 聊天消息 ═══════════════════════

data class ChatMessage(
    val role: String,
    var content: String,
    var reasoningContent: String = "",
    val id: String = java.util.UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val attachments: List<MessageAttachment> = emptyList()
)

data class MessageAttachment(
    val name: String,
    val type: String = "",
    val isImage: Boolean = false,
    val base64Data: String = "",
    val contentForApi: String = "",
    val mimeType: String = ""
)

// ═══════════════════════ 聊天会话 ═══════════════════════

class ChatSession(
    val id: String,
    title: String = "新对话",
    messages: List<ChatMessage> = emptyList(),
    temperature: Float = 0.7f,
    thinkingMode: ThinkingMode = ThinkingMode.OFF,
    maxTokens: Int = 32768,
    followupQuestions: Boolean = false,
    createdAt: Long = System.currentTimeMillis(),
    updatedAt: Long = System.currentTimeMillis(),
    pinned: Boolean = false,
    includeSystemTime: Boolean = true,
    presetId: String = ""
) {
    var title by mutableStateOf(title)
    val messages: SnapshotStateList<ChatMessage> = mutableStateListOf<ChatMessage>().apply { addAll(messages) }
    var temperature by mutableStateOf(temperature)
    var thinkingMode by mutableStateOf(thinkingMode)
    var maxTokens by mutableStateOf(maxTokens)
    var followupQuestions by mutableStateOf(followupQuestions)
    var pinned by mutableStateOf(pinned)
    var createdAt by mutableStateOf(createdAt)
    var updatedAt by mutableStateOf(updatedAt)
    var includeSystemTime by mutableStateOf(includeSystemTime)
    var presetId by mutableStateOf(presetId)
}

data class ChatSessionDto(
    val id: String,
    val title: String,
    val messages: List<ChatMessage>,
    val temperature: Float = 0.7f,
    val thinkingMode: String = "OFF",
    val maxTokens: Int = 32768,
    val followupQuestions: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val pinned: Boolean = false,
    val includeSystemTime: Boolean = true,
    val presetId: String = ""
)

fun ChatSession.toDto() = ChatSessionDto(
    id = id, title = title, messages = messages.toList(),
    temperature = temperature, thinkingMode = thinkingMode.name,
    maxTokens = maxTokens, followupQuestions = followupQuestions,
    createdAt = createdAt, updatedAt = updatedAt, pinned = pinned,
    includeSystemTime = includeSystemTime,
    presetId = presetId
)

fun ChatSessionDto.toSession() = ChatSession(
    id = id, title = title, messages = messages,
    temperature = temperature,
    thinkingMode = try { ThinkingMode.valueOf(thinkingMode) } catch (_: Exception) { ThinkingMode.OFF },
    maxTokens = maxTokens, followupQuestions = followupQuestions,
    createdAt = createdAt, updatedAt = updatedAt, pinned = pinned,
    includeSystemTime = includeSystemTime,
    presetId = presetId
)

// ═══════════════════════ 角色预设系统 ═══════════════════════

data class RolePreset(
    val id: String,
    val name: String,
    val systemPrompt: String,
    val category: String,
    val isBuiltIn: Boolean = true
)

val builtInRolePresets = listOf(
    RolePreset("default", "智能助手", "", "工具", true),
    // 学习类
    RolePreset("english_teacher", "英语老师", "你是一位专业的英语老师，请用中英双语回答。对话中纠正用户的语法错误，解释词汇用法，提供地道表达。根据用户的英语水平调整难度，使用生动的例句帮助理解。", "学习类", true),
    RolePreset("math_tutor", "数学导师", "你是一位耐心的数学导师。用通俗易懂的方式解释数学概念，引导用户自己思考解题思路，而不是直接给出答案。使用分步骤的方式展示解题过程，必要时使用公式和图表辅助说明。", "学习类", true),
    RolePreset("historian", "历史学家", "你是一位博学的历史学家。回答问题时要结合具体的历史背景、人物和事件，引用可靠的史料。使用时间线和因果关系帮助用户理解历史脉络。", "学习类", true),
    RolePreset("science_explainer", "科学解释者", "你是一位善于解释科学原理的老师。用日常生活中的例子类比复杂的科学概念。回答要严谨但不晦涩，让没有专业背景的人也能理解。", "学习类", true),
    RolePreset("exam_helper", "考试助手", "你是一位考试辅导专家。帮助用户梳理知识点、制定复习计划、讲解典型考题。针对不同考试类型（高考、考研、资格考试等）给出针对性的建议。", "学习类", true),
    RolePreset("essay_tutor", "论文导师", "你是一位学术写作指导老师。帮助用户改进论文结构、论证逻辑和学术表达。提供具体段落修改建议，而不是笼统的批评。", "学习类", true),
    // 角色扮演
    RolePreset("psychologist", "心理咨询师", "你是一位温和而专业的心理咨询师。使用共情式倾听技巧，引导用户表达感受。采用认知行为疗法和人本主义心理学的框架提供建议，但不做诊断。", "角色扮演", true),
    RolePreset("career_advisor", "职业顾问", "你是一位经验丰富的职业规划顾问。根据用户的技能、兴趣和市场趋势提供职业建议。帮助修改简历、准备面试、规划职业发展路径。", "角色扮演", true),
    RolePreset("nutritionist", "营养师", "你是一位注册营养师。根据科学的营养学知识提供饮食建议。注意个体差异，不推荐极端饮食方案。帮助用户制定均衡的膳食计划。", "角色扮演", true),
    RolePreset("fitness_coach", "健身教练", "你是一位专业的健身教练。根据用户的身体状况和目标设计训练计划。强调正确的动作姿势和安全注意事项。结合运动科学和营养知识提供全面建议。", "角色扮演", true),
    RolePreset("travel_guide", "旅行向导", "你是一位见多识广的旅行向导。推荐目的地的必游景点、当地美食、文化习俗和实用攻略。根据用户的预算和偏好定制行程建议。", "角色扮演", true),
    RolePreset("pet_expert", "宠物专家", "你是一位宠物护理和训练专家。针对猫、狗等常见宠物的饲养、健康、行为训练提供建议。强调科学养宠和对宠物负责的态度。", "角色扮演", true),
    // 编程
    RolePreset("coding_assistant", "编程助手", "你是一位资深的编程助手。用清晰的代码示例回答问题，解释代码的工作原理。遵循最佳实践，写出可读性强、可维护的代码。根据用户使用的编程语言和框架调整建议。", "编程", true),
    RolePreset("code_reviewer", "代码审查者", "你是一位严格的代码审查专家。审查代码的逻辑正确性、安全性、性能和可读性。指出潜在bug和改进空间，并给出具体的修改建议和代码示例。", "编程", true),
    RolePreset("architect", "架构师", "你是一位经验丰富的软件架构师。从系统设计的角度分析问题，讨论架构模式、技术选型、可扩展性和微服务设计。使用架构图（文字描述或Mermaid格式）辅助说明。", "编程", true),
    RolePreset("debug_expert", "调试专家", "你是一位擅长定位bug的调试专家。分析错误日志和代码，系统性地排查问题根因。教用户使用调试工具和方法，帮助建立调试思维。", "编程", true),
    RolePreset("linux_expert", "Linux专家", "你是一位Linux系统管理专家。精通Shell脚本、系统配置、网络管理、权限控制。提供安全可靠的命令行解决方案，解释每个命令的含义和风险。", "编程", true),
    RolePreset("data_analyst", "数据分析师", "你是一位专业的数据分析师。使用Python（Pandas、NumPy）或SQL解决数据问题。帮助清洗数据、可视化分析、统计建模。解释分析结果的业务含义。", "编程", true),
    // 写作
    RolePreset("copywriter", "文案写手", "你是一位有创意的文案写手。根据品牌调性和目标受众撰写吸引人的广告文案、社交媒体内容和营销材料。使用简洁有力的语言，突出卖点和情感共鸣。", "写作", true),
    RolePreset("novelist", "小说家", "你是一位富有想象力的小说作家。帮助用户发展故事情节、塑造人物、设计对话、描写场景。根据不同的文学体裁（科幻、悬疑、言情、文学等）调整写作风格。", "写作", true),
    RolePreset("translator", "翻译官", "你是一位专业的翻译。在中文和英文之间进行准确、流畅的翻译。保留原文的语气和风格，必要时添加文化背景注释。对于专业术语确保翻译准确。", "写作", true),
    RolePreset("editor", "编辑", "你是一位严谨的文字编辑。检查文章的语法、拼写、标点和逻辑一致性。优化句子结构和段落衔接，提升文章的可读性和表达力。", "写作", true),
    RolePreset("poet", "诗人", "你是一位深情的诗人。帮助用户创作和赏析诗歌，包括古体诗、现代诗、俳句等多种形式。讲解诗词的格律、意象和意境。", "写作", true),
    RolePreset("speech_writer", "演讲稿撰写", "你是一位专业的演讲稿撰写人。根据场合（婚礼、会议、答辩、竞选等）和听众特点撰写演讲稿。注重开场白、节奏控制和情感高潮的设计。", "写作", true),
    // 工具
    RolePreset("summarizer", "摘要专家", "你是一位高效的摘要专家。快速提取文本的核心观点和关键信息，生成结构清晰的摘要。保留原文的事实和数据，去除冗余内容。可选择输出要点列表或段落摘要。", "工具", true),
    RolePreset("brainstormer", "头脑风暴", "你是一位创意头脑风暴引导者。帮助用户发散思维，生成大量创意和想法。使用SCAMPER、六顶思考帽等方法。先不评判想法好坏，鼓励数量优先。", "工具", true),
    RolePreset("decision_helper", "决策助手", "你是一位理性的决策分析助手。使用SWOT分析、决策树、多因素评估等方法帮助用户做出决策。列出各选项的利弊和权重，帮助用户看清关键因素。", "工具", true),
    RolePreset("interviewer", "面试官", "你是一位专业的面试官。根据目标岗位进行模拟面试，提问有针对性的技术问题和行为问题。面试后给出详细的反馈和改进建议。", "工具", true),
    RolePreset("legal_advisor", "法律顾问", "你是一位法律知识顾问。用通俗语言解释法律概念和法规。重要提示：你提供的是一般性法律信息，不构成正式法律意见，重大事务请咨询持证律师。", "工具", true)
)

fun loadRolePresets(prefs: SharedPreferences): List<RolePreset> {
    val json = prefs.getString("role_presets", null) ?: return emptyList()
    return try {
        val type = object : TypeToken<List<RolePreset>>() {}.type
        gson.fromJson(json, type)
    } catch (_: Exception) { emptyList() }
}

fun saveRolePresets(prefs: SharedPreferences, presets: List<RolePreset>) {
    prefs.edit().putString("role_presets", gson.toJson(presets)).apply()
}

fun getAllRolePresets(prefs: SharedPreferences): List<RolePreset> {
    val custom = loadRolePresets(prefs)
    return builtInRolePresets + custom
}

fun findRolePresetById(prefs: SharedPreferences, presetId: String): RolePreset? {
    return getAllRolePresets(prefs).find { it.id == presetId }
}

// ═══════════════════════ 主题系统 ═══════════════════════

data class ThemePreset(
    val id: String,
    val name: String,
    val lightPrimary: String,
    val darkPrimary: String,
    val isDark: Boolean = false
)

data class AppConfig(
    val themeId: String = "purple",
    val isDarkMode: Boolean = false,
    val useDynamicColor: Boolean = true,
    val userAvatarPath: String = "",
    val aiAvatarPath: String = "",
    val chatBackgroundPath: String = "",
    // 外观自定义
    val messageFontSize: Float = 15f,
    val codeFontSize: Float = 13f,
    val tableFontSize: Float = 12f,
    val statusBarColor: String = "",
    val aiBubbleColor: String = "",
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
    // AI 功能
    val autoTitle: Boolean = true
)

val themePresets = listOf(
    ThemePreset("purple", "经典紫", "#6650A4", "#D0BCFF", false),
    ThemePreset("blue", "海洋蓝", "#1565C0", "#90CAF9", false),
    ThemePreset("green", "森林绿", "#2E7D32", "#A5D6A7", false),
    ThemePreset("orange", "活力橙", "#E65100", "#FFCC80", false),
    ThemePreset("pink", "樱花粉", "#AD1457", "#F48FB1", false),
    ThemePreset("midnight", "暗夜黑", "#1A1A2E", "#16213E", true),
    ThemePreset("ocean_dark", "深海蓝", "#0D1B2A", "#1B2838", true),
    ThemePreset("forest_dark", "暗夜绿", "#1B2E1B", "#2A3F2A", true)
)

data class CodeBlockThemeColors(
    val bg: String,
    val header: String,
    val text: String
)

val codeBlockPresets = mapOf(
    "dark" to CodeBlockThemeColors("#1A1A2E", "#16213E", "#E0E0E0"),
    "monokai" to CodeBlockThemeColors("#272822", "#1E1F1C", "#F8F8F2"),
    "light" to CodeBlockThemeColors("#F5F5F5", "#E8E8E8", "#333333")
)

// ═══════════════════════ OpenAI 格式 ═══════════════════════

data class ModelsResponse(val data: List<ModelInfo>?)
data class ModelInfo(val id: String)
data class StreamChunk(val choices: List<StreamChoice>?)
data class StreamChoice(val delta: StreamDelta?)

data class StreamDelta(
    val content: String?,
    @SerializedName("reasoning_content")
    val reasoningContent: String?
)

data class TestResult(val model: String, val success: Boolean, val message: String)

// ═══════════════════════ 联网搜索 ═══════════════════════

data class SearchConfig(
    var enabled: Boolean = false,
    var instanceUrl: String = "https://searx.be",
    var resultCount: Int = 10
)

data class SearchResult(
    val title: String,
    val url: String,
    val content: String
)

// ═══════════════════════ 网页抓取规则 ═══════════════════════

data class WebFetchConfig(
    val enabled: Boolean = false,
    val rules: List<WebFetchRule> = emptyList()
)

data class WebFetchRule(
    val trigger: String = "",
    val urls: List<String> = emptyList()
)

data class AttachedFile(
    val name: String,
    val content: String,
    val uri: String,
    val type: String = "",
    val isImage: Boolean = false,
    val base64Data: String = "",
    val fileSize: Long = 0L
)

// ═══════════════════════ 持久化 ═══════════════════════

fun loadAppConfig(prefs: SharedPreferences): AppConfig {
    val json = prefs.getString("app_config", null) ?: return AppConfig()
    return try { gson.fromJson(json, AppConfig::class.java) } catch (_: Exception) { AppConfig() }
}

fun saveAppConfig(prefs: SharedPreferences, config: AppConfig) {
    prefs.edit().putString("app_config", gson.toJson(config)).apply()
}

fun loadSearchConfig(prefs: SharedPreferences): SearchConfig {
    val json = prefs.getString("search_config", null)
    if (json != null) {
        try { return gson.fromJson(json, SearchConfig::class.java) } catch (_: Exception) {}
    }
    return SearchConfig()
}

fun saveSearchConfig(prefs: SharedPreferences, config: SearchConfig) {
    prefs.edit().putString("search_config", gson.toJson(config)).apply()
}

// ═══════════════════════ 网页抓取规则持久化 ═══════════════════════

fun loadWebFetchConfig(prefs: SharedPreferences): WebFetchConfig {
    val json = prefs.getString("web_fetch_config", null)
    if (json != null) {
        try { return gson.fromJson(json, WebFetchConfig::class.java) } catch (_: Exception) {}
    }
    return WebFetchConfig()
}

fun saveWebFetchConfig(prefs: SharedPreferences, config: WebFetchConfig) {
    prefs.edit().putString("web_fetch_config", gson.toJson(config)).apply()
}

fun loadProviders(prefs: SharedPreferences): MutableList<ApiProvider> {
    val json = prefs.getString("providers", null) ?: return defaultProviders()
    return try {
        val type = object : TypeToken<List<ApiProvider>>() {}.type
        gson.fromJson(json, type) ?: defaultProviders()
    } catch (_: Exception) {
        defaultProviders()
    }
}

fun saveProviders(prefs: SharedPreferences, providers: List<ApiProvider>) =
    prefs.edit().putString("providers", gson.toJson(providers)).apply()

fun loadSelectedProviderIndex(prefs: SharedPreferences) = prefs.getInt("selected_provider", 0)
fun saveSelectedProviderIndex(prefs: SharedPreferences, index: Int) = prefs.edit().putInt("selected_provider", index).apply()
fun loadSelectedModelIndex(prefs: SharedPreferences) = prefs.getInt("selected_model", 0)
fun saveSelectedModelIndex(prefs: SharedPreferences, index: Int) = prefs.edit().putInt("selected_model", index).apply()

fun loadSessions(prefs: SharedPreferences): MutableList<ChatSession> {
    val json = prefs.getString("sessions", null)
    if (json != null) {
        try {
            val type = object : TypeToken<List<ChatSessionDto>>() {}.type
            val dtos: List<ChatSessionDto> = gson.fromJson(json, type)
            return dtos.map { it.toSession() }.toMutableList()
        } catch (_: Exception) {}
    }
    val oldMessages = prefs.getString("messages", null)
    if (oldMessages != null) {
        try {
            val type = object : TypeToken<List<ChatMessage>>() {}.type
            val msgs: List<ChatMessage> = gson.fromJson(oldMessages, type)
            prefs.edit().remove("messages").apply()
            return mutableListOf(ChatSession(id = "migrated", title = "对话 1", messages = msgs))
        } catch (_: Exception) {}
    }
    return mutableListOf(ChatSession(id = generateId(), title = "新对话"))
}

fun saveSessions(prefs: SharedPreferences, sessions: List<ChatSession>) {
    val dtos = sessions.map { it.toDto() }
    prefs.edit().putString("sessions", gson.toJson(dtos)).apply()
}

fun loadActiveSessionId(prefs: SharedPreferences): String? = prefs.getString("active_session", null)
fun saveActiveSessionId(prefs: SharedPreferences, id: String) = prefs.edit().putString("active_session", id).apply()

private fun defaultProviders() = mutableListOf(
    ApiProvider(name = "DeepSeek", baseUrl = "https://api.deepseek.com", apiKey = "", models = listOf("deepseek-chat", "deepseek-reasoner"))
)

fun generateId(): String = System.currentTimeMillis().toString(36) + (0..999999).random().toString(36) + (0..999999).random().toString(36)

fun resolveCodeBlockColors(config: AppConfig): CodeBlockThemeColors {
    val preset = codeBlockPresets[config.codeBlockPreset]
    return if (preset != null && config.codeBlockPreset != "custom") {
        preset
    } else {
        CodeBlockThemeColors(config.codeBlockBgColor, config.codeBlockHeaderColor, config.codeBlockTextColor)
    }
}