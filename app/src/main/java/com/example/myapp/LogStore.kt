package com.example.myapp

import android.content.SharedPreferences
import com.example.myapp.data.PrefsKeys
import com.google.gson.reflect.TypeToken

// ═══════════════════════ 日志系统 ═══════════════════════

data class LogEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val level: String = "INFO",       // INFO, WARN, ERROR
    val tag: String = "",             // 标签，如 "streamChat", "fetchModels"
    val request: String = "",         // 请求摘要
    val response: String = "",        // 响应摘要
    val error: String = ""            // 错误信息
)

/** 全局日志存储（单例，线程安全） */
object LogStore {
    private const val MAX_LOGS = 500
    private val PREFS_KEY get() = PrefsKeys.APP_LOGS
    private val _logs = java.util.concurrent.CopyOnWriteArrayList<LogEntry>()
    val logs: List<LogEntry> get() = _logs.toList()

    fun init(prefs: SharedPreferences) {
        val json = prefs.getString(PREFS_KEY, null)
        if (json != null) {
            try {
                val type = object : TypeToken<List<LogEntry>>() {}.type
                val loaded: List<LogEntry> = gson.fromJson(json, type)
                synchronized(_logs) {
                    _logs.clear()
                    _logs.addAll(loaded.takeLast(MAX_LOGS))
                }
            } catch (_: Exception) {}
        }
    }

    fun add(entry: LogEntry, prefs: SharedPreferences) {
        synchronized(_logs) {
            _logs.add(entry)
            while (_logs.size > MAX_LOGS) {
                _logs.removeAt(0)
            }
        }
        persist(prefs)
    }

    fun clear(prefs: SharedPreferences) {
        _logs.clear()
        persist(prefs)
    }

    private fun persist(prefs: SharedPreferences) {
        prefs.edit().putString(PREFS_KEY, gson.toJson(_logs)).apply()
    }
}
