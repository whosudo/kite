package com.example.myapp

import android.content.SharedPreferences
import com.example.myapp.data.PrefsKeys
import com.google.gson.reflect.TypeToken

// ═══════════════════════ 持久化 ═══════════════════════

fun loadAppConfig(prefs: SharedPreferences): AppConfig {
    val json = prefs.getString(PrefsKeys.APP_CONFIG, null) ?: return AppConfig()
    return try { gson.fromJson(json, AppConfig::class.java) } catch (_: Exception) { AppConfig() }
}

fun saveAppConfig(prefs: SharedPreferences, config: AppConfig) {
    prefs.edit().putString(PrefsKeys.APP_CONFIG, gson.toJson(config)).apply()
}

fun loadSearchConfig(prefs: SharedPreferences): SearchConfig {
    val json = prefs.getString(PrefsKeys.SEARCH_CONFIG, null)
    if (json != null) {
        try { return gson.fromJson(json, SearchConfig::class.java) } catch (_: Exception) {}
    }
    return SearchConfig()
}

fun saveSearchConfig(prefs: SharedPreferences, config: SearchConfig) {
    prefs.edit().putString(PrefsKeys.SEARCH_CONFIG, gson.toJson(config)).apply()
}

// ═══════════════════════ 网页抓取规则持久化 ═══════════════════════

fun loadWebFetchConfig(prefs: SharedPreferences): WebFetchConfig {
    val json = prefs.getString(PrefsKeys.WEB_FETCH_CONFIG, null)
    if (json != null) {
        try { return gson.fromJson(json, WebFetchConfig::class.java) } catch (_: Exception) {}
    }
    return WebFetchConfig()
}

fun saveWebFetchConfig(prefs: SharedPreferences, config: WebFetchConfig) {
    prefs.edit().putString(PrefsKeys.WEB_FETCH_CONFIG, gson.toJson(config)).apply()
}

fun loadProviders(prefs: SharedPreferences): MutableList<ApiProvider> {
    val json = prefs.getString(PrefsKeys.PROVIDERS, null) ?: return defaultProviders()
    return try {
        val type = object : TypeToken<List<ApiProvider>>() {}.type
        gson.fromJson(json, type) ?: defaultProviders()
    } catch (_: Exception) {
        defaultProviders()
    }
}

fun saveProviders(prefs: SharedPreferences, providers: List<ApiProvider>) =
    prefs.edit().putString(PrefsKeys.PROVIDERS, gson.toJson(providers)).apply()

fun loadSelectedProviderIndex(prefs: SharedPreferences) = prefs.getInt(PrefsKeys.SELECTED_PROVIDER, 0)
fun saveSelectedProviderIndex(prefs: SharedPreferences, index: Int) = prefs.edit().putInt(PrefsKeys.SELECTED_PROVIDER, index).apply()

/** 上一次使用的 Agent 模式开关（跨会话、跨重启）。 */
fun loadAgentModeEnabled(prefs: SharedPreferences, fallback: Boolean): Boolean =
    prefs.getBoolean(PrefsKeys.AGENT_MODE_ENABLED, fallback)

fun saveAgentModeEnabled(prefs: SharedPreferences, enabled: Boolean) =
    prefs.edit().putBoolean(PrefsKeys.AGENT_MODE_ENABLED, enabled).apply()
fun loadSelectedModelIndex(prefs: SharedPreferences) = prefs.getInt(PrefsKeys.SELECTED_MODEL, 0)
fun saveSelectedModelIndex(prefs: SharedPreferences, index: Int) = prefs.edit().putInt(PrefsKeys.SELECTED_MODEL, index).apply()

fun loadSessions(prefs: SharedPreferences): MutableList<ChatSession> {
    val json = prefs.getString(PrefsKeys.SESSIONS, null)
    if (json != null) {
        try {
            val type = object : TypeToken<List<ChatSessionDto>>() {}.type
            val dtos: List<ChatSessionDto> = gson.fromJson(json, type)
            return dtos.map { it.toSession() }.toMutableList()
        } catch (_: Exception) {}
    }
    val oldMessages = prefs.getString(PrefsKeys.LEGACY_MESSAGES, null)
    if (oldMessages != null) {
        try {
            val type = object : TypeToken<List<ChatMessage>>() {}.type
            val msgs: List<ChatMessage> = gson.fromJson(oldMessages, type)
            prefs.edit().remove(PrefsKeys.LEGACY_MESSAGES).apply()
            return mutableListOf(ChatSession(id = "migrated", title = "对话 1", messages = msgs))
        } catch (_: Exception) {}
    }
    return mutableListOf(ChatSession(id = generateId(), title = "新对话"))
}

fun saveSessions(prefs: SharedPreferences, sessions: List<ChatSession>) {
    val dtos = sessions.map { it.toDto() }
    prefs.edit().putString(PrefsKeys.SESSIONS, gson.toJson(dtos)).apply()
}

fun loadActiveSessionId(prefs: SharedPreferences): String? = prefs.getString(PrefsKeys.ACTIVE_SESSION, null)
fun saveActiveSessionId(prefs: SharedPreferences, id: String) = prefs.edit().putString(PrefsKeys.ACTIVE_SESSION, id).apply()

// 默认只给一个空的 DeepSeek 供应商骨架：**模型列表留空**，由用户在设置里「获取模型」导入或手填。
// 刻意不内置写死的模型 id —— 厂商下线旧模型（如 deepseek-chat / deepseek-reasoner）后，
// 内置 id 会变成首启就报错的死数据。
private fun defaultProviders() = mutableListOf(
    ApiProvider(name = "DeepSeek", baseUrl = "https://api.deepseek.com", apiKey = "", models = emptyList())
)

fun generateId(): String = System.currentTimeMillis().toString(36) + (0..999999).random().toString(36) + (0..999999).random().toString(36)

// ═══════════════════════ 导出/导入 ═══════════════════════

/**
 * 导出/导入用的白名单与保留名单都来自 [PrefsKeys]，**不要在这里另写一份**——
 * 历史上正是因为白名单散落且漏了三个 key，用户换机恢复后长期记忆与默认会话参数全部消失。
 */

/** 将所有 SharedPreferences 数据导出为 JSON 字符串 */
fun exportAllToJson(prefs: SharedPreferences): String {
    val all = prefs.all
    val data = mutableMapOf<String, Any?>()
    for (key in PrefsKeys.EXPORTABLE) {
        if (all.containsKey(key)) {
            data[key] = all[key]
        }
    }
    val exportObj = mapOf(
        "version" to 1,
        "exportedAt" to java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date()),
        "data" to data
    )
    return gson.toJson(exportObj)
}

/** 从 JSON 字符串恢复所有 SharedPreferences 数据 */
fun importAllFromJson(prefs: SharedPreferences, json: String): Boolean {
    return try {
        val type = object : TypeToken<Map<String, Any?>>() {}.type
        val root: Map<String, Any?> = gson.fromJson(json, type)
        val version = (root["version"] as? Double)?.toInt() ?: 0
        if (version < 1) return false
        val data = root["data"] as? Map<*, *> ?: return false
        // 先构建写入列表，验证无误后再 clear + 写入
        val entries = mutableListOf<Pair<String, Any>>()
        for ((key, value) in data) {
            val k = key as? String ?: continue
            // 只接受白名单内的 key：避免把来历不明的数据（或旧版本的废弃 key）写进配置
            if (k !in PrefsKeys.EXPORTABLE) continue
            when (value) {
                is String -> entries.add(k to value)
                is Double -> entries.add(k to value.toInt())
                is Boolean -> entries.add(k to value)
                is Int -> entries.add(k to value)
            }
        }
        if (entries.isEmpty()) return false
        // 本机状态先抄出来，clear 之后原样放回
        val before = prefs.all
        val preserved = PrefsKeys.MACHINE_LOCAL.mapNotNull { key -> before[key]?.let { value -> key to value } }
        val editor = prefs.edit()
        editor.clear()
        for ((k, v) in entries) {
            when (v) {
                is String -> editor.putString(k, v)
                is Int -> editor.putInt(k, v)
                is Boolean -> editor.putBoolean(k, v)
            }
        }
        for ((k, v) in preserved) {
            when (v) {
                is String -> editor.putString(k, v)
                is Int -> editor.putInt(k, v)
                is Boolean -> editor.putBoolean(k, v)
            }
        }
        editor.apply()
        true
    } catch (_: Exception) {
        false
    }
}
