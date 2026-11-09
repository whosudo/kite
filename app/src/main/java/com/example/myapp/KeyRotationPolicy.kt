package com.example.myapp

/**
 * 密钥轮换的**纯策略**：不做 IO、不碰 Android API、不读写存储。
 *
 * 刻意与存储/编排分开，就是为了让这些规则能被 JVM 单元测试直接覆盖
 * （`app/src/test/KeyRotationPolicyTest.kt`）——轮换、退避、错误分类这类逻辑
 * 一旦靠真机才发现问题，排查成本极高。
 */
object KeyRotationPolicy {

    /** 一次请求最多切换几次密钥（即最多尝试 MAX_SWITCHES + 1 个 key）。 */
    const val MAX_SWITCHES = 2

    // ── 错误分类 ─────────────────────────────────────

    /**
     * 按 HTTP 状态码判定失败性质。
     *
     * 关键区分：**400/404 这类客户端错误不算密钥的问题**，不能因此惩罚或切换密钥
     * （那样只会白白重试一遍、并且把好密钥标脏）。
     */
    fun classify(httpCode: Int): KeyFailure = when {
        httpCode == 401 || httpCode == 403 -> KeyFailure.AUTH
        httpCode == 429 -> KeyFailure.RATE_LIMIT
        httpCode == 408 || httpCode == 0 -> KeyFailure.TRANSIENT   // 0 = 没拿到响应（超时/网络异常）
        httpCode >= 500 -> KeyFailure.TRANSIENT
        httpCode >= 400 -> KeyFailure.CLIENT
        else -> KeyFailure.UNKNOWN
    }

    /**
     * 冷却时长（毫秒）。
     * - AUTH：直接判失效，不需要冷却（等人工处理）
     * - RATE_LIMIT：优先用服务端 `Retry-After`，否则指数退避 30s 起、上限 30 分钟
     * - TRANSIENT：指数退避 10s 起、上限 2 分钟，**不禁用**
     * - CLIENT：与密钥无关，不冷却
     */
    fun cooldownMillis(failure: KeyFailure, switched: Int, retryAfterSec: Int? = null): Long = when (failure) {
        KeyFailure.AUTH -> 0L
        KeyFailure.RATE_LIMIT ->
            retryAfterSec?.let { (it * 1000L).coerceIn(1_000L, 3_600_000L) }
                ?: expBackoff(30_000L, switched, 1_800_000L)
        KeyFailure.TRANSIENT -> expBackoff(10_000L, switched, 120_000L)
        KeyFailure.CLIENT, KeyFailure.UNKNOWN -> 0L
    }

    /** base 翻倍 [switched] 次，封顶 [cap]。 */
    private fun expBackoff(base: Long, switched: Int, cap: Long): Long {
        var v = base
        repeat(switched.coerceIn(0, 10)) { v = (v * 2).coerceAtMost(cap) }
        return v.coerceAtMost(cap)
    }

    // ── 可用性判定与选择 ─────────────────────────────

    /** 该密钥此刻是否可用：未被判失效、且不在冷却期内。 */
    fun isUsable(stat: KeyStat, now: Long): Boolean =
        stat.status != KeyStatus.INVALID && stat.cooldownUntil <= now

    /**
     * 从 [entries] 里挑一条可用密钥，返回其下标；没有可用则返回 -1。
     *
     * FAILOVER：永远优先第一条可用（"主号优先，坏了才用备用"）。
     * ROUND_ROBIN：在**可用集合内**轮转（不是在整个列表上轮转，否则会撞上冷却中的 key）。
     */
    fun pickIndex(
        entries: List<ApiKeyEntry>,
        statOf: (String) -> KeyStat,
        strategy: KeyStrategy,
        cursor: Int,
        now: Long
    ): Int {
        val usable = entries.indices.filter {
            val e = entries[it]
            e.enabled && e.key.isNotBlank() && isUsable(statOf(e.id), now)
        }
        if (usable.isEmpty()) return -1
        return when (strategy) {
            KeyStrategy.FAILOVER -> usable.first()
            KeyStrategy.ROUND_ROBIN -> usable[((cursor % usable.size) + usable.size) % usable.size]
        }
    }

    /** 失败后是否值得换一个密钥重试。**已经输出过内容的流式请求不再重试**，避免半截内容重复。 */
    fun shouldRetryOtherKey(failure: KeyFailure, streamed: Boolean): Boolean {
        if (streamed) return false
        return failure == KeyFailure.AUTH || failure == KeyFailure.RATE_LIMIT || failure == KeyFailure.TRANSIENT
    }

    // ── 状态迁移 ─────────────────────────────────────

    fun onSuccess(prev: KeyStat, latencyMs: Long, now: Long): KeyStat = prev.copy(
        status = KeyStatus.OK,
        lastUsedAt = now,
        latencyMs = latencyMs,
        lastError = "",
        lastHttpCode = 200,
        successCount = prev.successCount + 1,
        failCount = 0,
        cooldownUntil = 0L
    )

    fun onFailure(
        prev: KeyStat,
        failure: KeyFailure,
        httpCode: Int,
        message: String,
        cooldownMs: Long,
        now: Long
    ): KeyStat {
        val invalid = failure == KeyFailure.AUTH
        // 只有真正该退避的失败才置 COOLING。
        // CLIENT（400/404/422，与密钥无关）与 UNKNOWN（httpCode < 400 且不成功）不惩罚、不冷却：
        // 曾经这里一律标 COOLING，而 cooldownMs=0 又让 cooldownUntil=0，
        // 于是密钥页那一行显示「冷却中」、汇总文案却算它可用，自相矛盾（2026-11-09 审核）。
        val cooling = !invalid && cooldownMs > 0L
        return prev.copy(
            status = when {
                invalid -> KeyStatus.INVALID
                cooling -> KeyStatus.COOLING
                else -> prev.status
            },
            lastUsedAt = now,
            lastError = message.take(200),
            lastHttpCode = httpCode,
            failCount = prev.failCount + 1,
            cooldownUntil = if (cooling) now + cooldownMs else 0L
        )
    }

    /**
     * 手动/懒体检的结果。成功即清除失效与冷却，让密钥复活。
     *
     * **必须传本次体检拿到的 [httpCode]**：曾经这里用 `prev.lastHttpCode`（上一次请求残留的状态码）来分类，
     * 结果 401 被误判成瞬时故障、只标了"冷却中"而不是"鉴权失败"——在密钥页点「测试全部」时实测踩到。
     */
    fun onChecked(
        prev: KeyStat,
        ok: Boolean,
        message: String,
        latencyMs: Long,
        now: Long,
        httpCode: Int = 0
    ): KeyStat =
        if (ok) prev.copy(
            status = KeyStatus.OK,
            lastCheckedAt = now,
            latencyMs = latencyMs,
            lastError = "",
            lastHttpCode = 200,
            failCount = 0,
            cooldownUntil = 0L
        ) else {
            val failure = classify(httpCode)
            val cooling = failure != KeyFailure.AUTH && failure != KeyFailure.CLIENT
            prev.copy(
                // 与 onFailure 保持同一套语义：CLIENT（400/404/422，与密钥无关）不该被标成冷却中，
                // 否则密钥页显示「冷却中」而汇总说可用，自相矛盾。
                status = when (failure) {
                    KeyFailure.AUTH -> KeyStatus.INVALID
                    else -> if (cooling) KeyStatus.COOLING else prev.status
                },
                lastCheckedAt = now,
                lastHttpCode = httpCode,
                lastError = message.take(200),
                failCount = prev.failCount + 1
            )
        }

    // ── 汇总文案 ─────────────────────────────────────

    /** 例如「3 个密钥 · 2 个可用 · 1 个冷却中」。 */
    fun summaryText(stats: List<KeyStat>, now: Long): String {
        if (stats.isEmpty()) return "未配置密钥"
        val usable = stats.count { isUsable(it, now) }
        val invalid = stats.count { it.status == KeyStatus.INVALID }
        val cooling = stats.count { it.status == KeyStatus.COOLING && it.cooldownUntil > now }
        val parts = mutableListOf("${stats.size} 个密钥", "$usable 个可用")
        if (cooling > 0) parts.add("$cooling 个冷却中")
        if (invalid > 0) parts.add("$invalid 个鉴权失败")
        return parts.joinToString(" · ")
    }
}

/** 失败性质。 */
enum class KeyFailure { AUTH, RATE_LIMIT, TRANSIENT, CLIENT, UNKNOWN }
