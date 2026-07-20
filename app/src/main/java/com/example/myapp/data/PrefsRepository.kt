package com.example.myapp.data

import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 持久化仓库：集中封装 SharedPreferences 写入，并提供防抖持久化能力。
 *
 * - [saveNow] 立即在 IO 线程写入（用于停止流式、切换会话、退出等关键节点）。
 * - [saveDebounced] 以 key 归并的防抖写入（用于流式期间的高频状态变更），
 *   在 [debounceMs] 内的重复请求只会保留最后一次，避免每 token 全量写盘。
 *
 * 所有协程运行在传入的 [scope] 上（通常为 ViewModel 的 viewModelScope），
 * 随宿主生命周期自动取消。
 */
class PrefsRepository(
    val prefs: SharedPreferences,
    private val scope: CoroutineScope
) {
    private val debounceJobs = mutableMapOf<String, Job>()

    /** 立即写入（IO 线程）。 */
    fun saveNow(block: () -> Unit) {
        scope.launch(Dispatchers.IO) { block() }
    }

    /** 防抖写入：同一 [key] 在 [debounceMs] 内只执行最后一次。 */
    fun saveDebounced(key: String, debounceMs: Long = 400L, block: () -> Unit) {
        debounceJobs[key]?.cancel()
        debounceJobs[key] = scope.launch(Dispatchers.IO) {
            delay(debounceMs)
            block()
        }
    }

    /** 取消指定 key 的待执行防抖任务（如需在立即写入前清理）。 */
    fun cancelDebounced(key: String) {
        debounceJobs.remove(key)?.cancel()
    }
}
