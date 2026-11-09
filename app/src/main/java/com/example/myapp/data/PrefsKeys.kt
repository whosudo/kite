package com.example.myapp.data

/**
 * SharedPreferences（`ai_chat_data`）的全部 key，集中登记。
 *
 * 为什么需要它：这些 key 曾经是散落在 5 个文件里的字符串字面量，拼错一个字符不会编译报错，
 * 只会让某块数据"重启后就丢了"或"导入后消失"——极难定位。
 *
 * **新增持久化 key 时的唯一检查点**：
 * 1. 在下面加一个 `const val`；
 * 2. 如果它是面向用户的数据，加进 [EXPORTABLE]（否则导出/导入会漏掉它）；
 * 3. 如果它只是本机运行时状态，加进 [MACHINE_LOCAL]（导入时会被原样保留，不参与导出）。
 */
object PrefsKeys {

    // ── 面向用户的数据（导出/导入白名单） ──────────────

    /** 全局外观/行为配置（[com.example.myapp.AppConfig]）。 */
    const val APP_CONFIG = "app_config"

    /** 服务商列表（含模型、密钥、协议）。 */
    const val PROVIDERS = "providers"

    /** 会话列表。 */
    const val SESSIONS = "sessions"

    /** 当前会话 id。 */
    const val ACTIVE_SESSION = "active_session"

    /** 选中的服务商下标。 */
    const val SELECTED_PROVIDER = "selected_provider"

    /** 选中的模型下标（语义是 `models` 里的原始下标）。 */
    const val SELECTED_MODEL = "selected_model"

    /** 自定义角色预设。 */
    const val ROLE_PRESETS = "role_presets"

    /** 默认启用的预设 id。 */
    const val DEFAULT_PRESET_ID = "default_preset_id"

    /** 新建会话的默认参数。 */
    const val DEFAULT_SESSION_SETTINGS = "default_session_settings"

    /** 联网搜索配置。 */
    const val SEARCH_CONFIG = "search_config"

    /** 网页抓取规则。 */
    const val WEB_FETCH_CONFIG = "web_fetch_config"

    /** 结构化长期记忆条目。 */
    const val MEMORY_STORE = "memory_store"

    /** 是否自动滚动到底部。 */
    const val AUTO_SCROLL = "auto_scroll"

    /**
     * 上一次使用的 Agent 模式开关。
     *
     * `SessionSettings.agentModeEnabled` 是**会话级**的，新会话只会读全局默认设置，
     * 于是用户关掉 Agent 后一新建对话又变回开启。这个 key 记住「上次的选择」，
     * 由新建会话逻辑读取，保证跨会话、跨重启都一致。
     */
    const val AGENT_MODE_ENABLED = "agent_mode_enabled"

    // ── 本机运行时状态（刻意不导出） ──────────────────

    /** 密钥运行状态（可用性/冷却/延迟/最后使用），按密钥 id 索引。 */
    const val API_KEY_STATS = "api_key_stats"

    /** 请求日志环形缓冲。 */
    const val APP_LOGS = "app_logs"

    /** 旧版整串 globalMemory 是否已迁移为结构化记忆条目。 */
    const val MEMORY_MIGRATED = "memory_migrated"

    // ── 历史遗留 ─────────────────────────────────────

    /** 旧版扁平消息列表（读取时迁移进 `sessions`，随后删除）。 */
    const val LEGACY_MESSAGES = "messages"

    /**
     * 导出/导入白名单。
     *
     * 曾经漏掉 [DEFAULT_SESSION_SETTINGS]、[DEFAULT_PRESET_ID]、[MEMORY_STORE]，
     * 用户换机恢复后长期记忆与默认会话参数全部消失，且没有任何报错。
     */
    val EXPORTABLE: List<String> = listOf(
        APP_CONFIG, PROVIDERS, SESSIONS, ACTIVE_SESSION,
        SELECTED_PROVIDER, SELECTED_MODEL,
        ROLE_PRESETS, DEFAULT_PRESET_ID, DEFAULT_SESSION_SETTINGS,
        SEARCH_CONFIG, WEB_FETCH_CONFIG, MEMORY_STORE,
        AUTO_SCROLL, AGENT_MODE_ENABLED
    )

    /**
     * 导入时 `clear()` 之后要原样保留的本机 key。
     *
     * 导入不该把本机的密钥冷却状态、日志、迁移哨兵冲掉——那会让用户莫名其妙重试，
     * 或让旧记忆迁移再跑一遍。
     */
    val MACHINE_LOCAL: List<String> = listOf(API_KEY_STATS, APP_LOGS, MEMORY_MIGRATED)
}
