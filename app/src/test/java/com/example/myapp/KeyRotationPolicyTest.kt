package com.example.myapp

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 密钥轮换策略的 JVM 单元测试（不需要设备/模拟器）。
 *
 * 这些规则（错误分类、退避、冷却、选择、是否换 key 重试）如果只靠真机验证，
 * 出问题时极难定位——所以刻意把它们做成不碰 Android API 的纯函数并在这里覆盖。
 */
class KeyRotationPolicyTest {

    private val now = 1_700_000_000_000L

    @After
    fun tearDown() {
        KeyStats.clearAll()
    }

    // ── 错误分类 ─────────────────────────────────────

    @Test
    fun classify_authErrors() {
        assertEquals(KeyFailure.AUTH, KeyRotationPolicy.classify(401))
        assertEquals(KeyFailure.AUTH, KeyRotationPolicy.classify(403))
    }

    @Test
    fun classify_rateLimit() {
        assertEquals(KeyFailure.RATE_LIMIT, KeyRotationPolicy.classify(429))
    }

    @Test
    fun classify_transient() {
        // 0 = 没拿到响应（超时/网络异常），应与 5xx 同等对待
        assertEquals(KeyFailure.TRANSIENT, KeyRotationPolicy.classify(0))
        assertEquals(KeyFailure.TRANSIENT, KeyRotationPolicy.classify(408))
        assertEquals(KeyFailure.TRANSIENT, KeyRotationPolicy.classify(500))
        assertEquals(KeyFailure.TRANSIENT, KeyRotationPolicy.classify(503))
    }

    @Test
    fun classify_clientErrorsAreNotTheKeysFault() {
        // 400/404/422 是请求本身的问题，不能因此惩罚或切换密钥
        assertEquals(KeyFailure.CLIENT, KeyRotationPolicy.classify(400))
        assertEquals(KeyFailure.CLIENT, KeyRotationPolicy.classify(404))
        assertEquals(KeyFailure.CLIENT, KeyRotationPolicy.classify(422))
    }

    // ── 退避与冷却 ───────────────────────────────────

    @Test
    fun cooldown_authNeedsNoCooldown() {
        assertEquals(0L, KeyRotationPolicy.cooldownMillis(KeyFailure.AUTH, switched = 0))
    }

    @Test
    fun cooldown_rateLimitPrefersRetryAfter() {
        // 服务端给了 Retry-After 就用它
        assertEquals(7_000L, KeyRotationPolicy.cooldownMillis(KeyFailure.RATE_LIMIT, 0, retryAfterSec = 7))
        // 过小的值会被抬到 1 秒，过大的会被压到 1 小时
        assertEquals(1_000L, KeyRotationPolicy.cooldownMillis(KeyFailure.RATE_LIMIT, 0, retryAfterSec = 0))
        assertEquals(3_600_000L, KeyRotationPolicy.cooldownMillis(KeyFailure.RATE_LIMIT, 0, retryAfterSec = 99_999))
    }

    @Test
    fun cooldown_rateLimitBacksOffExponentially() {
        assertEquals(30_000L, KeyRotationPolicy.cooldownMillis(KeyFailure.RATE_LIMIT, switched = 0))
        assertEquals(60_000L, KeyRotationPolicy.cooldownMillis(KeyFailure.RATE_LIMIT, switched = 1))
        assertEquals(120_000L, KeyRotationPolicy.cooldownMillis(KeyFailure.RATE_LIMIT, switched = 2))
        // 上限 30 分钟
        assertEquals(1_800_000L, KeyRotationPolicy.cooldownMillis(KeyFailure.RATE_LIMIT, switched = 20))
    }

    @Test
    fun cooldown_transientIsShorterAndCapped() {
        assertEquals(10_000L, KeyRotationPolicy.cooldownMillis(KeyFailure.TRANSIENT, switched = 0))
        assertEquals(20_000L, KeyRotationPolicy.cooldownMillis(KeyFailure.TRANSIENT, switched = 1))
        // 上限 2 分钟
        assertEquals(120_000L, KeyRotationPolicy.cooldownMillis(KeyFailure.TRANSIENT, switched = 10))
    }

    @Test
    fun cooldown_clientErrorDoesNotCoolDown() {
        assertEquals(0L, KeyRotationPolicy.cooldownMillis(KeyFailure.CLIENT, switched = 3))
        assertEquals(0L, KeyRotationPolicy.cooldownMillis(KeyFailure.UNKNOWN, switched = 3))
    }

    // ── 可用性 ───────────────────────────────────────

    @Test
    fun isUsable_respectsInvalidAndCooldown() {
        assertTrue(KeyRotationPolicy.isUsable(KeyStat(), now))
        assertFalse(KeyRotationPolicy.isUsable(KeyStat(status = KeyStatus.INVALID), now))
        assertFalse(KeyRotationPolicy.isUsable(KeyStat(status = KeyStatus.COOLING, cooldownUntil = now + 1), now))
        assertTrue(KeyRotationPolicy.isUsable(KeyStat(status = KeyStatus.COOLING, cooldownUntil = now - 1), now))
    }

    // ── 选择 ─────────────────────────────────────────

    private fun keys(vararg pairs: Pair<String, Boolean>) =
        pairs.mapIndexed { i, (k, enabled) -> ApiKeyEntry(id = "k$i", key = k, enabled = enabled) }

    private fun statsOf(vararg stats: KeyStat): (String) -> KeyStat = { id ->
        stats[id.removePrefix("k").toIntOrNull() ?: 0]
    }

    @Test
    fun pick_failoverAlwaysTakesFirstUsable() {
        val entries = keys("sk-a" to true, "sk-b" to true)
        val stat = statsOf(KeyStat(), KeyStat())
        assertEquals(0, KeyRotationPolicy.pickIndex(entries, stat, KeyStrategy.FAILOVER, cursor = 0, now = now))
        // 即使游标前进，failover 仍然用第一条可用
        assertEquals(0, KeyRotationPolicy.pickIndex(entries, stat, KeyStrategy.FAILOVER, cursor = 1, now = now))
    }

    @Test
    fun pick_failoverSkipsUnusableAndPicksNext() {
        val entries = keys("sk-a" to true, "sk-b" to true)
        // 第一条鉴权失败 → 应该退到第二条
        val stat = statsOf(KeyStat(status = KeyStatus.INVALID), KeyStat())
        assertEquals(1, KeyRotationPolicy.pickIndex(entries, stat, KeyStrategy.FAILOVER, cursor = 0, now = now))
    }

    @Test
    fun pick_skipsDisabledAndBlankKeys() {
        val entries = listOf(
            ApiKeyEntry(id = "k0", key = "sk-a", enabled = false),
            ApiKeyEntry(id = "k1", key = "   ", enabled = true),
            ApiKeyEntry(id = "k2", key = "sk-c", enabled = true)
        )
        val stat: (String) -> KeyStat = { KeyStat() }
        assertEquals(2, KeyRotationPolicy.pickIndex(entries, stat, KeyStrategy.FAILOVER, cursor = 0, now = now))
    }

    @Test
    fun pick_returnsMinusOneWhenNothingUsable() {
        val entries = keys("sk-a" to true)
        val stat = statsOf(KeyStat(status = KeyStatus.INVALID))
        assertEquals(-1, KeyRotationPolicy.pickIndex(entries, stat, KeyStrategy.FAILOVER, cursor = 0, now = now))
        assertEquals(-1, KeyRotationPolicy.pickIndex(emptyList(), { KeyStat() }, KeyStrategy.FAILOVER, 0, now))
    }

    @Test
    fun pick_roundRobinRotatesWithinUsableSet() {
        val entries = keys("sk-a" to true, "sk-b" to true, "sk-c" to true)
        val stat = statsOf(KeyStat(), KeyStat(), KeyStat())
        assertEquals(0, KeyRotationPolicy.pickIndex(entries, stat, KeyStrategy.ROUND_ROBIN, cursor = 0, now = now))
        assertEquals(1, KeyRotationPolicy.pickIndex(entries, stat, KeyStrategy.ROUND_ROBIN, cursor = 1, now = now))
        assertEquals(2, KeyRotationPolicy.pickIndex(entries, stat, KeyStrategy.ROUND_ROBIN, cursor = 2, now = now))
        // 越界游标要能绕回来
        assertEquals(0, KeyRotationPolicy.pickIndex(entries, stat, KeyStrategy.ROUND_ROBIN, cursor = 3, now = now))
    }

    @Test
    fun pick_roundRobinSkipsCoolingKey() {
        val entries = keys("sk-a" to true, "sk-b" to true)
        // 第一条冷却中 → 可用集合只剩第二条，游标 0 应命中它
        val stat = statsOf(KeyStat(status = KeyStatus.COOLING, cooldownUntil = now + 60_000), KeyStat())
        assertEquals(1, KeyRotationPolicy.pickIndex(entries, stat, KeyStrategy.ROUND_ROBIN, cursor = 0, now = now))
    }

    // ── 是否换 key 重试 ──────────────────────────────

    @Test
    fun retry_yesForAuthRateLimitAndTransient() {
        assertTrue(KeyRotationPolicy.shouldRetryOtherKey(KeyFailure.AUTH, streamed = false))
        assertTrue(KeyRotationPolicy.shouldRetryOtherKey(KeyFailure.RATE_LIMIT, streamed = false))
        assertTrue(KeyRotationPolicy.shouldRetryOtherKey(KeyFailure.TRANSIENT, streamed = false))
    }

    @Test
    fun retry_noWhenAlreadyStreamedOrClientError() {
        // 已经输出过内容就不能重试，否则用户会看到两段拼接的半截回答
        assertFalse(KeyRotationPolicy.shouldRetryOtherKey(KeyFailure.AUTH, streamed = true))
        assertFalse(KeyRotationPolicy.shouldRetryOtherKey(KeyFailure.RATE_LIMIT, streamed = true))
        // 客户端错误与密钥无关
        assertFalse(KeyRotationPolicy.shouldRetryOtherKey(KeyFailure.CLIENT, streamed = false))
    }

    // ── 状态迁移 ─────────────────────────────────────

    @Test
    fun onSuccess_resetsFailuresAndCooldown() {
        val prev = KeyStat(
            status = KeyStatus.COOLING, failCount = 3, cooldownUntil = now + 999,
            lastError = "HTTP 429", successCount = 5
        )
        val s = KeyRotationPolicy.onSuccess(prev, latencyMs = 123, now = now)
        assertEquals(KeyStatus.OK, s.status)
        assertEquals(0, s.failCount)
        assertEquals(0L, s.cooldownUntil)
        assertEquals("", s.lastError)
        assertEquals(123L, s.latencyMs)
        assertEquals(6, s.successCount)
        assertEquals(now, s.lastUsedAt)
    }

    @Test
    fun onFailure_authInvalidatesWithoutCooldown() {
        val s = KeyRotationPolicy.onFailure(KeyStat(), KeyFailure.AUTH, 401, "invalid key", 0L, now)
        assertEquals(KeyStatus.INVALID, s.status)
        assertEquals(0L, s.cooldownUntil)
        assertEquals(401, s.lastHttpCode)
        assertEquals(1, s.failCount)
    }

    @Test
    fun onFailure_rateLimitSetsCooldownUntil() {
        val s = KeyRotationPolicy.onFailure(KeyStat(), KeyFailure.RATE_LIMIT, 429, "too many", 30_000L, now)
        assertEquals(KeyStatus.COOLING, s.status)
        assertEquals(now + 30_000L, s.cooldownUntil)
        assertEquals(1, s.failCount)
    }

    @Test
    fun onFailure_truncatesLongErrorText() {
        val s = KeyRotationPolicy.onFailure(KeyStat(), KeyFailure.TRANSIENT, 500, "x".repeat(500), 10_000L, now)
        assertEquals(200, s.lastError.length)
    }

    // ── 体检 ─────────────────────────────────────────

    @Test
    fun onChecked_successRevivesKey() {
        val prev = KeyStat(status = KeyStatus.INVALID, failCount = 4, cooldownUntil = now + 10_000)
        val s = KeyRotationPolicy.onChecked(prev, ok = true, message = "", latencyMs = 88, now = now)
        assertEquals(KeyStatus.OK, s.status)
        assertEquals(0L, s.cooldownUntil)
        assertEquals(0, s.failCount)
        assertEquals(now, s.lastCheckedAt)
    }

    @Test
    fun onChecked_failureClassifiesByThisAttemptsCode() {
        // 401 必须判成「鉴权失败」，而不是"冷却中"。
        // 这里曾经用 prev.lastHttpCode（上一次请求残留的码）分类，导致 401 被误判成瞬时故障——
        // 在密钥页点「测试全部」时实测踩到过，所以专门锁死这个行为。
        val s = KeyRotationPolicy.onChecked(
            KeyStat(), ok = false, message = "HTTP 401", latencyMs = 50, now = now, httpCode = 401
        )
        assertEquals(KeyStatus.INVALID, s.status)
        assertEquals(401, s.lastHttpCode)
        assertEquals(now, s.lastCheckedAt)
        assertEquals(1, s.failCount)

        // 429 / 5xx 只冷却，不禁用
        assertEquals(
            KeyStatus.COOLING,
            KeyRotationPolicy.onChecked(KeyStat(), false, "HTTP 429", 10, now, httpCode = 429).status
        )
        assertEquals(
            KeyStatus.COOLING,
            KeyRotationPolicy.onChecked(KeyStat(), false, "HTTP 503", 10, now, httpCode = 503).status
        )
        // 没拿到响应（httpCode=0，超时/网络异常）也算瞬时
        assertEquals(
            KeyStatus.COOLING,
            KeyRotationPolicy.onChecked(KeyStat(), false, "timeout", 10, now, httpCode = 0).status
        )
    }

    @Test
    fun onChecked_ignoresStaleLastHttpCode() {
        // prev 里残留着 401，但本次体检是 429 → 应该按 429 判成冷却，而不是沿用 401 判失效
        val prev = KeyStat(lastHttpCode = 401, status = KeyStatus.INVALID)
        val s = KeyRotationPolicy.onChecked(prev, false, "HTTP 429", 10, now, httpCode = 429)
        assertEquals(KeyStatus.COOLING, s.status)
        assertEquals(429, s.lastHttpCode)
    }

    // ── 汇总文案 ─────────────────────────────────────

    @Test
    fun summary_countsUsableCoolingInvalid() {
        val text = KeyRotationPolicy.summaryText(
            listOf(
                KeyStat(status = KeyStatus.OK),
                KeyStat(status = KeyStatus.COOLING, cooldownUntil = now + 60_000),
                KeyStat(status = KeyStatus.INVALID)
            ),
            now
        )
        assertTrue(text, text.contains("3 个密钥"))
        assertTrue(text, text.contains("1 个可用"))
        assertTrue(text, text.contains("1 个冷却中"))
        assertTrue(text, text.contains("1 个鉴权失败"))
    }

    @Test
    fun summary_empty() {
        assertEquals("未配置密钥", KeyRotationPolicy.summaryText(emptyList(), now))
    }

    // ── 零迁移：老数据只有 apiKey ─────────────────────

    @Test
    fun legacySingleKeyBecomesOneEffectiveKey() {
        val p = ApiProvider(name = "Relay", baseUrl = "https://example.com/v1", apiKey = "sk-legacy")
        val keys = p.effectiveKeys()
        assertEquals(1, keys.size)
        assertEquals("sk-legacy", keys[0].key)
        assertTrue(p.hasAnyKey())
        // 同一个 baseUrl 每次派生出同一个 id，状态不会因重启丢失
        assertEquals(p.legacyKeyId(), p.copy(name = "改名了").legacyKeyId())
    }

    @Test
    fun keysTakePrecedenceOverLegacyField() {
        val p = ApiProvider(
            name = "Relay", baseUrl = "https://example.com/v1", apiKey = "sk-legacy",
            keys = listOf(ApiKeyEntry(id = "k1", key = "sk-new"))
        )
        assertEquals(listOf("sk-new"), p.effectiveKeys().map { it.key })
    }

    @Test
    fun withKeysKeepsMirrorFieldInSync() {
        val p = ApiProvider(name = "Relay", baseUrl = "https://example.com/v1", apiKey = "sk-old")
        val updated = p.withKeys(listOf(ApiKeyEntry(id = "k1", key = "sk-a"), ApiKeyEntry(id = "k2", key = "sk-b")))
        assertEquals("sk-a", updated.apiKey)
        assertEquals(2, updated.keys.size)
    }

    @Test
    fun noKeyAtAllIsReportedAsUnconfigured() {
        val p = ApiProvider(name = "DeepSeek", baseUrl = "https://api.deepseek.com")
        assertFalse(p.hasAnyKey())
        assertTrue(p.effectiveKeys().isEmpty())
    }

    // ── 掩码 ─────────────────────────────────────────

    @Test
    fun maskKeyHidesTheMiddle() {
        // 用合成的长密钥测试即可——真实密钥绝不写进仓库
        val fake = "sk-" + "a1b2c3d4e5".repeat(6) + "9f8e"
        val masked = maskKey(fake)
        assertTrue(masked, masked.startsWith("sk-a1b"))
        assertTrue(masked, masked.endsWith("9f8e"))
        assertFalse("掩码不能露出中段", masked.contains("c3d4e5a1b2"))
        assertTrue(masked, masked.contains("…"))
        // 过短的密钥不能整条显示
        assertEquals("••••ab", maskKey("abcdefghijab"))
        assertEquals("", maskKey(""))
    }
}
