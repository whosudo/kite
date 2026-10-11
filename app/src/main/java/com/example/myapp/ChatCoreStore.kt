package com.example.myapp

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.snapshots.SnapshotStateList

// ═══════════════════════ Agent 可见的状态存储契约 ═══════════════════════
//
// **为什么存在这个接口**
//
// 原先 `ToolContext` 直接持有 `ChatViewModel`，导致 `agent` 层反向依赖 UI 层：
// 而 `ChatViewModel` 继承 `ViewModel`、构造要 `SharedPreferences` 和 `viewModelScope`，
// 于是 agent 层被拖进 Android 依赖图，**一个工具都没法在 JVM 上测**。
//
// 现在 agent 只认这个接口。`ChatViewModel` 是它的唯一正式实现；
// 测试里可以写一个纯内存假件，从而在 JVM 上覆盖 33 个工具的编排逻辑。
//
// **契约要点**
// - 集合用 `SnapshotStateList`、标量用 `MutableState`：工具在 IO 线程改值时，
//   Compose 的快照系统负责把变更推回 UI，与原先直接用 vm 字段的行为一致。
// - `saveAll()` 必须由实现方负责立即持久化；工具改完状态调它即可，不需要知道背后
//   是 SharedPreferences 还是防抖队列。
// - **不要**把这里扩成"万能门面"。只放 agent 真正需要的 6 个成员——
//   每多放一个，假件的实现成本就涨一分，JVM 可测性就退化一分。

/** Agent 工具可读写的核心聊天状态。实现方需保证线程安全与状态推送。 */
interface ChatCoreStore {
    /** 全部会话（含置顶排序），工具可直接增删改。 */
    val sessions: SnapshotStateList<ChatSession>

    /** 全部服务商配置，工具可增删改。 */
    val providers: SnapshotStateList<ApiProvider>

    /** 当前会话 id。 */
    val activeSessionIdState: MutableState<String>

    /** 当前服务商在 [providers] 中的下标。 */
    val providerIndexState: MutableState<Int>

    /** 当前模型在服务商 `models` 中的下标。 */
    val modelIndexState: MutableState<Int>

    /** 立即持久化核心状态。工具改完 [sessions] / [providers] / 各下标后必须调用。 */
    fun saveAll()
}
