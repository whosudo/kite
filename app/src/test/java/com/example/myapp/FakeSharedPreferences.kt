package com.example.myapp

import android.content.SharedPreferences

/**
 * 内存版 [SharedPreferences] 假件，供 JVM 单元测试使用。
 *
 * 存在的理由：持久化往返（导出/导入、DTO 转换、迁移）过去只能靠真机验证，
 * 而"新 key 漏加导出白名单"这类问题在真机上表现为**静默丢数据**，没有任何报错。
 * 这里用一张 Map 复刻语义，让这些逻辑能在秒级单测里跑。
 *
 * 只实现本项目真正用到的部分；未实现的监听器相关方法是空操作。
 */
class FakeSharedPreferences(
    initial: Map<String, Any?> = emptyMap()
) : SharedPreferences {

    private val values = LinkedHashMap<String, Any?>(initial)
    private val listeners = mutableListOf<SharedPreferences.OnSharedPreferenceChangeListener>()

    override fun getAll(): MutableMap<String, *> = LinkedHashMap(values)

    override fun getString(key: String?, defValue: String?): String? =
        (values[key] as? String) ?: defValue

    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        @Suppress("UNCHECKED_CAST") (values[key] as? MutableSet<String>) ?: defValues

    override fun getInt(key: String?, defValue: Int): Int = values[key] as? Int ?: defValue

    override fun getLong(key: String?, defValue: Long): Long = values[key] as? Long ?: defValue

    override fun getFloat(key: String?, defValue: Float): Float = values[key] as? Float ?: defValue

    override fun getBoolean(key: String?, defValue: Boolean): Boolean = values[key] as? Boolean ?: defValue

    override fun contains(key: String?): Boolean = values.containsKey(key)

    override fun edit(): SharedPreferences.Editor = FakeEditor()

    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {
        if (l != null && l !in listeners) listeners.add(l)
    }

    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {
        listeners.remove(l)
    }

    /** 供测试直接观察内部状态。 */
    fun snapshot(): Map<String, Any?> = LinkedHashMap(values)

    private inner class FakeEditor : SharedPreferences.Editor {
        private val pending = LinkedHashMap<String, Any?>()
        private var clearRequested = false
        private val removals = mutableListOf<String>()

        override fun putString(key: String, value: String?) = apply { pending[key] = value }
        override fun putStringSet(key: String, value: MutableSet<String>?) = apply { pending[key] = value }
        override fun putInt(key: String, value: Int) = apply { pending[key] = value }
        override fun putLong(key: String, value: Long) = apply { pending[key] = value }
        override fun putFloat(key: String, value: Float) = apply { pending[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { pending[key] = value }
        override fun remove(key: String) = apply { removals.add(key) }

        override fun clear() = apply { clearRequested = true }

        override fun commit(): Boolean {
            flush()
            return true
        }

        override fun apply() {
            flush()
        }

        private fun flush() {
            if (clearRequested) values.clear()
            removals.forEach { values.remove(it) }
            pending.forEach { (k, v) ->
                if (v == null) values.remove(k) else values[k] = v
            }
            listeners.toList().forEach { it.onSharedPreferenceChanged(this@FakeSharedPreferences, null) }
            pending.clear()
            removals.clear()
            clearRequested = false
        }
    }
}
