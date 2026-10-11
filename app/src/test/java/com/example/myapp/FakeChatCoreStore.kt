package com.example.myapp

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.SnapshotStateList

/**
 * [ChatCoreStore] 的纯内存假件：不碰 SharedPreferences、不碰 ViewModel、不碰协程作用域。
 *
 * 存在的意义是让 agent 层的 33 个工具能在 JVM 上被直接测试——这是抽出
 * `ChatCoreStore` 接口的验收标准。若这个假件写不出来，说明接口抽得不对。
 */
class FakeChatCoreStore(
    sessions: List<ChatSession> = emptyList(),
    providers: List<ApiProvider> = emptyList(),
    activeSessionId: String = sessions.firstOrNull()?.id ?: "",
    providerIndex: Int = 0,
    modelIndex: Int = 0
) : ChatCoreStore {

    override val sessions: SnapshotStateList<ChatSession> = mutableStateListOf<ChatSession>().also { it.addAll(sessions) }
    override val providers: SnapshotStateList<ApiProvider> = mutableStateListOf<ApiProvider>().also { it.addAll(providers) }

    override val activeSessionIdState = mutableStateOf(activeSessionId)
    override val providerIndexState = mutableStateOf(providerIndex)
    override val modelIndexState = mutableStateOf(modelIndex)

    /** saveAll 被调用的次数。工具改完状态必须调它，漏调会导致"重启后丢失"。 */
    var saveAllCount: Int = 0
        private set

    override fun saveAll() {
        saveAllCount++
    }
}
