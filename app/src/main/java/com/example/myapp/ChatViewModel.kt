package com.example.myapp

import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapp.data.PrefsRepository
import kotlinx.coroutines.Job

/**
 * 聊天核心状态与持久化的宿主。
 *
 * 承载会话/提供商/选中索引/流式状态等核心数据，随进程/配置变化存活；
 * 通过 [PrefsRepository] 做防抖持久化，替代流式期间的高频全量写盘。
 *
 * UI 侧（ChatScreen）通过 `by vm.xxxState` 委托保持原有变量名与用法不变，
 * 从而在不改动大量调用点的前提下把状态所有权上移到 ViewModel。
 */
class ChatViewModel(private val prefs: SharedPreferences) : ViewModel(), ChatCoreStore {

    val prefsRepo = PrefsRepository(prefs, viewModelScope)

    // ── 核心数据状态（供 ChatScreen 以 by 委托复用）──
    // 同时实现 ChatCoreStore：agent 工具经该接口访问，从而不反向依赖本类
    override val sessions: SnapshotStateList<ChatSession> = mutableStateListOf()
    override val providers: SnapshotStateList<ApiProvider> = mutableStateListOf()

    override val activeSessionIdState = mutableStateOf("")
    override val providerIndexState = mutableStateOf(loadSelectedProviderIndex(prefs))
    override val modelIndexState = mutableStateOf(loadSelectedModelIndex(prefs))
    val isStreamingState = mutableStateOf(false)
    val streamingJobState = mutableStateOf<Job?>(null)

    init {
        // 加载会话；重启时若首个会话非空白新对话，则自动创建新的空白对话置顶
        val loaded = loadSessions(prefs)
        sessions.addAll(loaded)
        if (sessions.isNotEmpty()) {
            val first = sessions.first()
            if (first.title == "新对话" && first.messages.isEmpty()) {
                saveActiveSessionId(prefs, first.id)
            } else {
                val ref = first
                val new = ChatSession(
                    id = generateId(), title = "新对话",
                    temperature = ref.temperature,
                    thinkingMode = ref.thinkingMode, maxTokens = ref.maxTokens,
                    followupQuestions = ref.followupQuestions, includeSystemTime = ref.includeSystemTime,
                    presetId = ref.presetId
                )
                sessions.add(0, new)
                saveActiveSessionId(prefs, new.id)
            }
        }
        activeSessionIdState.value = loadActiveSessionId(prefs) ?: sessions.firstOrNull()?.id ?: ""

        providers.addAll(loadProviders(prefs))
    }

    private fun writeAll() {
        saveSessions(prefs, sessions)
        saveActiveSessionId(prefs, activeSessionIdState.value)
        saveProviders(prefs, providers)
        saveSelectedProviderIndex(prefs, providerIndexState.value)
        saveSelectedModelIndex(prefs, modelIndexState.value)
    }

    /** 立即持久化核心状态（停止流式/切会话/退出等关键节点）。 */
    override fun saveAll() = prefsRepo.saveNow { writeAll() }

    /** 防抖持久化（流式期间高频状态变更）。 */
    fun saveAllDebounced() = prefsRepo.saveDebounced("chat_core") { writeAll() }

    /** 停止流式并立即持久化。 */
    fun stopStreaming() {
        streamingJobState.value?.cancel()
        streamingJobState.value = null
        isStreamingState.value = false
        saveAll()
    }

    class Factory(private val prefs: SharedPreferences) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(prefs) as T
        }
    }
}
