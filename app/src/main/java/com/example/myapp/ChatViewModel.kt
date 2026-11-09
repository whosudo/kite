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
import kotlinx.coroutines.launch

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
        // 加载会话后**恢复上次所在的会话**（含它的 Agent 开关、思考档位、模型参数）。
        //
        // 旧实现每次启动都会新建一个空白「新对话」并置顶，导致用户重新打开应用时
        // 看到的永远是默认参数（Agent 模式又变回开启）——这正是「记不住状态」的主因。
        // 只有在完全没有历史会话时才创建第一条。
        val loaded = loadSessions(prefs)
        sessions.addAll(loaded)
        val savedId = loadActiveSessionId(prefs)
        val restored = sessions.firstOrNull { it.id == savedId }
        if (sessions.isEmpty()) {
            val fresh = buildNewSession(prefs, null)
            sessions.add(fresh)
            activeSessionIdState.value = fresh.id
        } else {
            activeSessionIdState.value = restored?.id ?: sessions.first().id
        }
        saveActiveSessionId(prefs, activeSessionIdState.value)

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
        lastStopWasUser = true
        streamingJobState.value?.cancel()
        streamingJobState.value = null
        isStreamingState.value = false
        saveAll()
    }

    /**
     * 本次流式被取消是否由用户主动停止（而非旋屏/Activity 重建导致）。
     *
     * 两者都会让协程抛 `CancellationException`，但用户该不该看到「已停止」标记不同。
     */
    var lastStopWasUser: Boolean = false

    /**
     * 在 **ViewModel 作用域**里跑流式任务，而不是组合作用域。
     *
     * 为什么：`rememberCoroutineScope()` 的生命周期绑定当前组合，旋屏/深浅色切换会重建
     * Activity，组合被销毁时 job 被取消——回答就停在半句，而且没有任何「已中断」提示。
     *（2026-11-09 审核发现，见 docs/bug-audit-2026-11-09.md）
     *
     * 放到 `viewModelScope` 后旋屏不再中断：消息本身存在 VM 持有的 `sessions` 里，
     * 新界面重组后能看到持续增长的内容。
     *
     * 已知取舍：组合期局部状态（思考计时、追问列表等）在旋屏后属于旧组合，
     * 新界面不会实时看到它们——但正文与持久化都是正确的，且流式结束后会 `saveAll()`。
     */
    fun launchStreaming(block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit): Job {
        lastStopWasUser = false
        return viewModelScope.launch { block() }
    }

    class Factory(private val prefs: SharedPreferences) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(prefs) as T
        }
    }
}
