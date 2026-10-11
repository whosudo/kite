package com.example.myapp

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 协议层「错误码透传」的 JVM 单元测试（不需要设备/模拟器）。
 *
 * 为什么值得单测：密钥轮换的判定完全依赖 `RawStreamResult.httpCode`。
 * 一旦某条失败分支忘了填它，`classify(0)` 会把 401/403/429 一律当成"没拿到响应"的
 * 瞬时故障——密钥不会被标 INVALID、也不吃 Retry-After，而症状（"重试几次又好了"）
 * 在真机上极易被误判成网络抖动。这个 bug 在 Chat Completions 与另两条协议上
 * 都存在过，只有把"失败必须带码"钉成测试才不会复发。
 *
 * 用 MockWebServer 跑真实 OkHttp 调用，因此同时覆盖了请求构造与响应解析。
 */
class ProtocolErrorCodeTest {

    private lateinit var server: MockWebServer

    /** MockWebServer 的地址，形如 http://127.0.0.1:PORT/v1（自带版本段，apiRoot 原样使用）。 */
    private val baseUrl: String get() = server.url("/v1").toString()

    private val messages = listOf(
        mapOf("role" to "user", "content" to "hi")
    )

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    // ── 流式 + 工具：失败必须带状态码 ──────────────────

    @Test
    fun streamWithTools_401_carriesHttpCodeSoRotationMarksKeyInvalid() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"invalid key"}"""))

        val r = protocolChatStreamWithTools(
            protocol = ApiProtocol.ANTHROPIC_MESSAGES,
            baseUrl = baseUrl, apiKey = "sk-bad", model = "m",
            apiMessages = messages, tools = null,
            temperature = 0.7f, topP = 1f, maxTokens = 1024,
            onDelta = { _, _ -> }, prefs = null
        )

        assertTrue("error 应带原因: ${r.error}", r.error.isNotBlank())
        // 关键断言：没有这一条，上层就认不出这是鉴权失败
        assertEquals(401, r.httpCode)
        assertEquals(KeyFailure.AUTH, KeyRotationPolicy.classify(r.httpCode))
    }

    @Test
    fun streamWithTools_429_carriesRetryAfter() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(429)
                .setHeader("Retry-After", "120")
                .setBody("""{"error":"rate limited"}""")
        )

        val r = protocolChatStreamWithTools(
            protocol = ApiProtocol.ANTHROPIC_MESSAGES,
            baseUrl = baseUrl, apiKey = "sk-bad", model = "m",
            apiMessages = messages, tools = null,
            temperature = 0.7f, topP = 1f, maxTokens = 1024,
            onDelta = { _, _ -> }, prefs = null
        )

        assertEquals(429, r.httpCode)
        // 429 必须优先用服务端给的 Retry-After，否则退避时长是自己拍的
        assertEquals(120, r.retryAfterSec)
    }

    @Test
    fun streamWithTools_networkFailure_keepsHttpCodeZero() = runBlocking {
        // 不起服务、直接连一个关掉的端口：属于"没拿到响应"，httpCode 必须是 0
        val dead = "http://127.0.0.1:1/v1"

        val r = protocolChatStreamWithTools(
            protocol = ApiProtocol.ANTHROPIC_MESSAGES,
            baseUrl = dead, apiKey = "sk-x", model = "m",
            apiMessages = messages, tools = null,
            temperature = 0.7f, topP = 1f, maxTokens = 1024,
            onDelta = { _, _ -> }, prefs = null
        )

        assertEquals(0, r.httpCode)
        assertEquals(KeyFailure.TRANSIENT, KeyRotationPolicy.classify(r.httpCode))
    }

    // ── 空流回退：回退失败时也要把码带回来 ─────────────

    @Test
    fun streamWithTools_emptyStream_fallsBackAndKeepsFallbackHttpCode() = runBlocking {
        // 第一次（流式）返回 200 但没有任何数据行 → 触发空流回退
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        // 第二次（非流式回退）返回 401：这个码必须透传出
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"invalid key"}"""))

        val r = protocolChatStreamWithTools(
            protocol = ApiProtocol.ANTHROPIC_MESSAGES,
            baseUrl = baseUrl, apiKey = "sk-bad", model = "m",
            apiMessages = messages, tools = null,
            temperature = 0.7f, topP = 1f, maxTokens = 1024,
            onDelta = { _, _ -> }, prefs = null
        )

        assertEquals(2, server.requestCount)
        assertEquals(401, r.httpCode)
        assertTrue(r.error.isNotBlank())
    }

    @Test
    fun streamWithTools_emptyStream_fallbackSuccess_returnsContent() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"type":"message","content":[{"type":"text","text":"fallback ok"}],"usage":{"input_tokens":3,"output_tokens":2}}"""
            )
        )

        val r = protocolChatStreamWithTools(
            protocol = ApiProtocol.ANTHROPIC_MESSAGES,
            baseUrl = baseUrl, apiKey = "sk-ok", model = "m",
            apiMessages = messages, tools = null,
            temperature = 0.7f, topP = 1f, maxTokens = 1024,
            onDelta = { _, _ -> }, prefs = null
        )

        assertEquals("", r.error)
        assertEquals("fallback ok", r.content)
        assertEquals(0, r.httpCode)
    }

    // ── 端点与鉴权头 ──────────────────────────────────

    @Test
    fun streamWithTools_postsToProtocolEndpointWithProtocolAuth() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"type":"message","content":[{"type":"text","text":"hi"}],"usage":{}}"""
            )
        )

        protocolChatStreamWithTools(
            protocol = ApiProtocol.ANTHROPIC_MESSAGES,
            baseUrl = baseUrl, apiKey = "sk-abc", model = "m",
            apiMessages = messages, tools = null,
            temperature = 0.7f, topP = 1f, maxTokens = 1024,
            onDelta = { _, _ -> }, prefs = null
        )

        val recorded = server.takeRequest()
        // baseUrl 自带 /v1，不能再补一个；协议尾巴必须是 /messages
        assertEquals("/v1/messages", recorded.path)
        // Anthropic 用 x-api-key + anthropic-version，不是 Bearer
        assertEquals("sk-abc", recorded.getHeader("x-api-key"))
        assertEquals("2023-06-01", recorded.getHeader("anthropic-version"))
    }

    @Test
    fun streamWithTools_responsesProtocol_usesBearerAndResponsesEndpoint() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("{}"))

        protocolChatStreamWithTools(
            protocol = ApiProtocol.OPENAI_RESPONSES,
            baseUrl = baseUrl, apiKey = "sk-xyz", model = "m",
            apiMessages = messages, tools = null,
            temperature = 0.7f, topP = 1f, maxTokens = 1024,
            onDelta = { _, _ -> }, prefs = null
        )

        val recorded = server.takeRequest()
        assertEquals("/v1/responses", recorded.path)
        assertEquals("Bearer sk-xyz", recorded.getHeader("Authorization"))
    }
}
