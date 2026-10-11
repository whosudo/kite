package com.example.myapp.agent

import android.content.SharedPreferences
import com.example.myapp.AppConfig
import com.example.myapp.ChatCoreStore
import com.example.myapp.SearchConfig
import com.example.myapp.ToolDefinition
import com.example.myapp.ToolFunctionDef
import com.google.gson.JsonObject

// ═══════════════════════════════════════════════════
//  工具抽象层：风险分级 + 统一接口 + 执行上下文
// ═══════════════════════════════════════════════════

/**
 * 工具风险等级，驱动审批门。
 * READ         只读/纯计算，无副作用
 * LOW          可逆的状态改变（切主题、切模型、调参数）
 * WRITE        写入型（新建/修改预设、添加供应商）
 * DESTRUCTIVE  不可逆（删除预设等）
 */
enum class RiskLevel { READ, LOW, WRITE, DESTRUCTIVE }

/** 工具分组，用于在设置中按组启用/禁用。 */
enum class ToolGroup { BUILTIN, PRESET, THEME, MODEL, SESSION, MEMORY }

/** 审批策略。 */
enum class ApprovalPolicy {
    AUTO_ALL,            // 全部自动执行
    CONFIRM_DANGEROUS,   // 写入/删除需确认，只读/可逆自动
    CONFIRM_ALL;         // 任何状态改变都需确认（仅只读自动）

    /** 判断某风险等级在当前策略下是否需要用户确认。 */
    fun requiresConfirmation(risk: RiskLevel): Boolean = when (this) {
        AUTO_ALL -> false
        CONFIRM_DANGEROUS -> risk == RiskLevel.WRITE || risk == RiskLevel.DESTRUCTIVE
        CONFIRM_ALL -> risk != RiskLevel.READ
    }

    companion object {
        fun fromKey(key: String?): ApprovalPolicy = when (key) {
            "auto" -> AUTO_ALL
            "all" -> CONFIRM_ALL
            else -> CONFIRM_DANGEROUS
        }
    }
}

/**
 * 工具执行结果。
 * @param content 回传给模型的文本（进入下一轮上下文）
 * @param success 是否成功
 * @param summary 用于 UI 步骤卡的简短摘要
 */
data class ToolResult(
    val content: String,
    val success: Boolean = true,
    val summary: String = ""
)

/**
 * 工具执行上下文：让 app-control 工具安全访问 app 状态。
 * 纯计算/联网工具可忽略与 app 状态相关的字段。
 *
 * 线程约定：工具在 IO 线程执行。凡是修改 Compose 状态（store.* / appConfig）
 * 的操作，工具内部必须切到主线程（withContext(Dispatchers.Main)）。
 * 读取 SharedPreferences（预设等）无此限制。
 *
 * [store] 是 [ChatCoreStore] 接口而非 `ChatViewModel` 具体类——这样 agent 层不再
 * 反向依赖 UI 层，测试里可传纯内存假件（见 `ChatCoreStore` 的注释）。
 */
class ToolContext(
    val prefs: SharedPreferences,
    val store: ChatCoreStore,
    val sessionId: String,
    val searchConfig: SearchConfig,
    /** 读取当前 AppConfig（主题/外观），主线程调用。 */
    val getAppConfig: () -> AppConfig,
    /** 更新 AppConfig：同步 MainActivity 状态并持久化，必须在主线程调用。 */
    val applyAppConfig: (AppConfig) -> Unit
)

/** Agent 工具统一抽象。 */
interface Tool {
    val name: String
    val description: String
    val risk: RiskLevel
    val group: ToolGroup

    /** OpenAI function-calling 的 JSON Schema 参数定义。 */
    val parameters: Map<String, Any>

    /** 执行工具（IO 线程）。 */
    suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult

    /** 转为发给模型的工具定义。 */
    fun toDefinition(): ToolDefinition =
        ToolDefinition(function = ToolFunctionDef(name = name, description = description, parameters = parameters))
}

// ── 参数解析小工具 ───────────────────────────────────

internal fun JsonObject.str(key: String): String? =
    get(key)?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }

internal fun JsonObject.strOrEmpty(key: String): String =
    get(key)?.takeIf { !it.isJsonNull }?.asString ?: ""

internal fun JsonObject.floatOrNull(key: String): Float? =
    try { get(key)?.takeIf { !it.isJsonNull }?.asFloat } catch (_: Exception) { null }

internal fun JsonObject.intOrNull(key: String): Int? =
    try { get(key)?.takeIf { !it.isJsonNull }?.asInt } catch (_: Exception) { null }

internal fun JsonObject.boolOrNull(key: String): Boolean? =
    try { get(key)?.takeIf { !it.isJsonNull }?.asBoolean } catch (_: Exception) { null }
