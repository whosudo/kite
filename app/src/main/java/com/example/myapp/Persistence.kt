package com.example.myapp

import android.content.SharedPreferences
import com.google.gson.reflect.TypeToken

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

// 默认只给一个空的 DeepSeek 供应商骨架：**模型列表留空**，由用户在设置里「获取模型」导入或手填。
// 刻意不内置写死的模型 id —— 厂商下线旧模型（如 deepseek-chat / deepseek-reasoner）后，
// 内置 id 会变成首启就报错的死数据。
private fun defaultProviders() = mutableListOf(
    ApiProvider(name = "DeepSeek", baseUrl = "https://api.deepseek.com", apiKey = "", models = emptyList())
)

fun generateId(): String = System.currentTimeMillis().toString(36) + (0..999999).random().toString(36) + (0..999999).random().toString(36)

// ═══════════════════════ 导出/导入 ═══════════════════════

/** 将所有 SharedPreferences 数据导出为 JSON 字符串 */
fun exportAllToJson(prefs: SharedPreferences): String {
    val all = prefs.all
    val data = mutableMapOf<String, Any?>()
    // 只导出已知的 key，排除旧版迁移 key
    val exportKeys = listOf(
        "app_config", "providers", "sessions", "role_presets",
        "search_config", "web_fetch_config",
        "selected_provider", "selected_model",
        "active_session", "auto_scroll"
    )
    for (key in exportKeys) {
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
            when (value) {
                is String -> entries.add(k to value)
                is Double -> entries.add(k to value.toInt())
                is Boolean -> entries.add(k to value)
                is Int -> entries.add(k to value)
            }
        }
        if (entries.isEmpty()) return false
        val editor = prefs.edit()
        editor.clear()
        for ((k, v) in entries) {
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
