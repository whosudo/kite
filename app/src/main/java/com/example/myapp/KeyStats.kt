package com.example.myapp

import android.content.SharedPreferences
import com.example.myapp.data.PrefsKeys
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.concurrent.ConcurrentHashMap

/** 密钥的可用性状态。 */
enum class KeyStatus(val label: String) {
    UNKNOWN("未检测"),
    OK("可用"),
    COOLING("冷却中"),
    INVALID("鉴权失败")
}

/** 单条密钥的运行状态。 */
data class KeyStat(
    val status: KeyStatus = KeyStatus.UNKNOWN,
    val lastUsedAt: Long = 0L,
    val lastCheckedAt: Long = 0L,
    val latencyMs: Long = 0L,
    val lastError: String = "",
    val lastHttpCode: Int = 0,
    val successCount: Int = 0,
    val failCount: Int = 0,
    val cooldownUntil: Long = 0L
)

/**
 * 密钥运行状态的集中存储。
 *
 * 与 `providers` **分开落盘**：状态在每次请求后都可能变化，若混在 providers 里
 * 就会把整块配置反复重写。也不进导出白名单——把别的机器上的"冷却状态"导入过来没有意义。
 */
object KeyStats {
    private val PREF_KEY get() = PrefsKeys.API_KEY_STATS
    private val gson = Gson()
    private var prefs: SharedPreferences? = null
    private val cache = ConcurrentHashMap<String, KeyStat>()

    /** 与原 LogStore.init 同样的用法，在 MainActivity 启动时调用。 */
    fun init(p: SharedPreferences) {
        prefs = p
        cache.clear()
        val raw = p.getString(PREF_KEY, null) ?: return
        try {
            val type = object : TypeToken<Map<String, KeyStat>>() {}.type
            val loaded: Map<String, KeyStat>? = gson.fromJson(raw, type)
            loaded?.forEach { (k, v) -> cache[k] = v }
        } catch (_: Exception) {
            // 落盘格式坏掉就丢弃状态，不能因为统计信息让应用起不来
        }
    }

    /** 启动时若还没 init（例如单元测试或异常路径），退化为内存存储。 */
    fun of(keyId: String): KeyStat = cache[keyId] ?: KeyStat()

    fun all(): Map<String, KeyStat> = HashMap(cache)

    fun put(keyId: String, stat: KeyStat) {
        if (keyId.isBlank()) return
        cache[keyId] = stat
        persist()
    }

    fun clear(keyId: String) {
        cache.remove(keyId)
        persist()
    }

    fun clearAll() {
        cache.clear()
        persist()
    }

    private fun persist() {
        try {
            prefs?.edit()?.putString(PREF_KEY, gson.toJson(cache))?.apply()
        } catch (_: Exception) {
        }
    }

    /** 某供应商的密钥状态汇总（UI 用）。 */
    fun statsOf(provider: ApiProvider): List<KeyStat> =
        provider.effectiveKeys().map { of(it.id) }

    /** 例如「3 个密钥 · 2 个可用 · 1 个冷却中」。 */
    fun summaryOf(provider: ApiProvider, now: Long = System.currentTimeMillis()): String =
        KeyRotationPolicy.summaryText(statsOf(provider), now)
}

/**
 * 带密钥轮换的流式对话。
 *
 * 与直接调 `streamChat` 的区别只有一个：密钥由 [withKeyRotation] 选，并且
 * 401/403/429/5xx 时会自动换下一条 key 重试。**一旦已经开始输出内容就不再重试**，
 * 避免用户看到两段拼接起来的半截回答。
 */
suspend fun streamChatWithRotation(
    provider: ApiProvider,
    model: String,
    messages: List<ChatMessage>,
    systemPrompt: String,
    temperature: Float,
    topP: Float,
    thinkingMode: ThinkingMode,
    maxTokens: Int,
    onChunk: (content: String, reasoning: String) -> Unit,
    onError: (String) -> Unit = {},
    prefs: android.content.SharedPreferences? = null
): AgentStreamResult {
    var streamed = false
    val attempt = withKeyRotation(provider) { key ->
        val started = System.currentTimeMillis()
        val r = streamChat(
            baseUrl = provider.baseUrl,
            apiKey = key,
            model = model,
            messages = messages,
            systemPrompt = systemPrompt,
            temperature = temperature,
            topP = topP,
            thinkingMode = thinkingMode,
            maxTokens = maxTokens,
            protocol = provider.protocol,
            thinkingStyle = provider.thinkingStyle,
            onChunk = { c, rs ->
                if (c.isNotEmpty() || rs.isNotEmpty()) streamed = true
                onChunk(c, rs)
            },
            onError = onError,
            prefs = prefs
        )
        KeyAttempt(
            payload = r,
            success = r.error.isEmpty(),
            httpCode = r.httpCode,
            error = r.error,
            latencyMs = System.currentTimeMillis() - started,
            streamed = streamed,
            retryAfterSec = r.retryAfterSec
        )
    }
    return attempt.payload ?: AgentStreamResult(error = attempt.error, httpCode = attempt.httpCode)
}

/**
 * 取一条**当前可用**的密钥，不做重试。
 *
 * 给「辅助性请求」用（自动标题、追问生成、记忆提炼等）：这些请求失败了大不了不生成，
 * 不值得为它们跑完整的失败转移流程；但至少不该再撞上已经冷却/失效的 key。
 * 主对话路径请用 [withKeyRotation]。
 */
fun ApiProvider.pickKey(now: Long = System.currentTimeMillis()): String {
    val entries = effectiveKeys().filter { it.enabled && it.key.isNotBlank() }
    if (entries.isEmpty()) return apiKey
    val idx = KeyRotationPolicy.pickIndex(entries, { KeyStats.of(it) }, keyStrategy, cursor = 0, now = now)
    return if (idx >= 0) entries[idx].key
    else entries.firstOrNull()?.key ?: apiKey
}

/**
 * 轮询游标（仅在内存里）。轮换不需要跨重启记忆，
 * 而且用下标持久化反而会在密钥列表变化后错位。
 */
object KeyRotationState {
    private val cursors = ConcurrentHashMap<String, Int>()

    private fun slot(provider: ApiProvider) = provider.baseUrl.trim() + "|" + provider.name

    fun cursorOf(provider: ApiProvider): Int = cursors[slot(provider)] ?: 0

    fun advance(provider: ApiProvider, size: Int) {
        if (size <= 0) return
        cursors[slot(provider)] = ((cursors[slot(provider)] ?: 0) + 1) % size
    }

    fun reset(provider: ApiProvider) {
        cursors.remove(slot(provider))
    }
}

/** 一次「带密钥的尝试」的结果，供轮换器判断是否值得换 key 重试。 */
class KeyAttempt<T>(
    val payload: T?,
    val success: Boolean,
    val httpCode: Int = 0,
    val error: String = "",
    val latencyMs: Long = 0L,
    /** 流式请求是否**已经输出过内容**——输出过就不再换 key 重试，避免半截内容重复。 */
    val streamed: Boolean = false,
    /** 服务端 `Retry-After`（秒），429 时优先采用。 */
    val retryAfterSec: Int? = null
)

/**
 * 带密钥轮换与失败转移地执行一次请求。
 *
 * 规则见 [KeyRotationPolicy]：401/403 判失效、429 读 Retry-After 或指数退避、
 * 5xx/超时短冷却不禁用、400/404 这类客户端错误**不换 key**（那不是密钥的问题）、
 * 已经输出过内容的流式请求不再重试。
 *
 * @param call 用给定密钥真正发起请求；调用方负责把 HTTP 状态码与是否已输出填进 [KeyAttempt]。
 */
suspend fun <T> withKeyRotation(
    provider: ApiProvider,
    maxSwitches: Int = KeyRotationPolicy.MAX_SWITCHES,
    call: suspend (apiKey: String) -> KeyAttempt<T>
): KeyAttempt<T> {
    val entries = provider.effectiveKeys().filter { it.enabled && it.key.isNotBlank() }
    if (entries.isEmpty()) {
        return KeyAttempt(
            null, false,
            error = "「${provider.name}」还没有可用的 API Key，请到 设置 → API 设置 → 密钥 添加"
        )
    }

    var cursor = if (provider.keyStrategy == KeyStrategy.ROUND_ROBIN) {
        KeyRotationState.cursorOf(provider)
    } else 0
    var switches = 0
    // 试过的密钥直接从候选里剔除：重试时既不依赖游标算术，也不可能绕回同一个 key。
    // （游标是"可用集合内"的下标，而 pickIndex 返回的是 entries 下标，混用会算错。）
    var candidates = entries

    while (true) {
        val now = System.currentTimeMillis()
        val idx = KeyRotationPolicy.pickIndex(candidates, { KeyStats.of(it) }, provider.keyStrategy, cursor, now)
        if (idx < 0) {
            val summary = KeyRotationPolicy.summaryText(entries.map { KeyStats.of(it.id) }, now)
            return KeyAttempt(
                null, false,
                error = "「${provider.name}」的密钥都不可用（$summary），请稍后重试或在 设置 → 密钥 里处理"
            )
        }
        val entry = candidates[idx]
        cursor = idx + 1

        val started = System.currentTimeMillis()
        val attempt = try {
            call(entry.key)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            KeyAttempt<T>(null, false, 0, e.message ?: "请求异常", System.currentTimeMillis() - started)
        }
        val latency = attempt.latencyMs.takeIf { it > 0L } ?: (System.currentTimeMillis() - started)

        if (attempt.success) {
            KeyStats.put(entry.id, KeyRotationPolicy.onSuccess(KeyStats.of(entry.id), latency, System.currentTimeMillis()))
            if (provider.keyStrategy == KeyStrategy.ROUND_ROBIN) KeyRotationState.advance(provider, entries.size)
            return attempt
        }

        val failure = KeyRotationPolicy.classify(attempt.httpCode)
        val cooldown = KeyRotationPolicy.cooldownMillis(failure, switches, attempt.retryAfterSec)
        KeyStats.put(
            entry.id,
            KeyRotationPolicy.onFailure(
                KeyStats.of(entry.id), failure, attempt.httpCode,
                attempt.error, cooldown, System.currentTimeMillis()
            )
        )
        candidates = candidates.filterNot { it.id == entry.id }

        if (switches >= maxSwitches || !KeyRotationPolicy.shouldRetryOtherKey(failure, attempt.streamed)) {
            return attempt
        }
        switches++
    }
}
