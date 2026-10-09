package com.example.myapp

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 端到端联网测试：让**真实的 Kotlin 网络层**在真实 Android 运行时上打真实端点。
 *
 * 这与 tools/protocol_check.py 的分工不同：那个脚本验证的是「字段路径与事件名我理解对了」
 * （Python 复刻算法），这个测试验证的是「Kotlin 代码本身在 Android 上真能跑通」——
 * 包括 OkHttp、协程、鉴权头、URL 归一化、流式解析这些只靠读代码看不出来的东西。
 *
 * **密钥不落仓库**：通过 instrumentation 参数在运行时注入，缺失则整个类自动跳过（Assume）。
 *
 * 用法：
 * ```
 * ./gradlew connectedDebugAndroidTest \
 *   -Pandroid.testInstrumentationRunnerArguments.RELAY_KEY=sk-xxx \
 *   -Pandroid.testInstrumentationRunnerArguments.RELAY_BASE=https://tiantianapi.kdns.fr/v1 \
 *   -Pandroid.testInstrumentationRunnerArguments.RELAY_MODEL=deepseek-v4-flash
 * ```
 */
@RunWith(AndroidJUnit4::class)
class RelayEndToEndTest {

    private val args = InstrumentationRegistry.getArguments()
    private val relayKey: String? = args.getString("RELAY_KEY")
    private val baseUrl: String = args.getString("RELAY_BASE") ?: "https://tiantianapi.kdns.fr/v1"
    private val model: String = args.getString("RELAY_MODEL") ?: "deepseek-v4-flash"

    @Before
    fun skipWhenNoKey() {
        assumeTrue("未提供 RELAY_KEY，跳过联网用例", !relayKey.isNullOrBlank())
    }

    /** 三种协议的 /models 都要能拉到模型（同时验证各自的鉴权头）。 */
    @Test
    fun fetchModels_worksOnAllThreeProtocols() = runBlocking {
        for (protocol in ApiProtocol.values()) {
            val result = fetchModels(baseUrl, relayKey!!, protocol)
            assertTrue(
                "$protocol 获取模型失败：${result.exceptionOrNull()?.message}",
                result.isSuccess
            )
            val count = result.getOrNull()?.size ?: 0
            assertTrue("$protocol 拉到的模型列表为空", count > 0)
            println("E2E fetchModels[$protocol] -> $count 个模型")
        }
    }

    /** 三种协议都要能完成一次最小对话（连通性测试走的就是这条路径）。 */
    @Test
    fun testModel_worksOnAllThreeProtocols() = runBlocking {
        for (protocol in ApiProtocol.values()) {
            val result = testModel(baseUrl, relayKey!!, model, protocol)
            assertTrue("$protocol 连通测试失败：${result.message}", result.success)
            println("E2E testModel[$protocol] -> ${result.message} (${result.latencyMs}ms)")
        }
    }

    /** 三条协议的**流式**对话都要真能吐出内容。 */
    @Test
    fun streamChat_returnsContentOnAllThreeProtocols() = runBlocking {
        for (protocol in ApiProtocol.values()) {
            val collected = StringBuilder()
            val result = streamChat(
                baseUrl = baseUrl,
                apiKey = relayKey!!,
                model = model,
                messages = listOf(ChatMessage(role = "user", content = "Reply with exactly one word: E2EOK")),
                systemPrompt = "",
                temperature = 0.2f,
                topP = 1f,
                thinkingMode = ThinkingMode.OFF,
                maxTokens = 32,
                onChunk = { content, _ -> if (content.isNotEmpty()) collected.append(content) },
                onError = { },
                protocol = protocol
            )
            val text = if (collected.isNotBlank()) collected.toString() else result.content
            assertTrue("$protocol 流式结果为空，error=${result.error}", text.isNotBlank())
            println("E2E streamChat[$protocol] -> '${text.trim()}' (finish=${result.finishReason}, tokens=${result.totalTokens})")
        }
    }

    /**
     * 工具调用路径：走应用**真正的入口** `streamChatCompletion`（内部按协议分派到各自实现），
     * 三种协议都要能返回内容或工具调用。
     *
     * 注意：不要直接调 `protocolChatStreamWithTools` 并传 `CHAT_COMPLETIONS` ——
     * 那个函数只实现 Anthropic / Responses 两条协议，传 CC 会构造出形状错误的请求体
     * （第一版测试就是这么写错的，结果拿到空结果）。
     */
    @Test
    fun streamWithTools_doesNotErrorOnAnyProtocol() = runBlocking {
        val tools = listOf(
            ToolDefinition(
                function = ToolFunctionDef(
                    name = "get_weather",
                    description = "Get weather for a city",
                    parameters = mapOf(
                        "type" to "object",
                        "properties" to mapOf("city" to mapOf("type" to "string")),
                        "required" to listOf("city")
                    )
                )
            )
        )
        for (protocol in ApiProtocol.values()) {
            val apiMessages = listOf<Map<String, Any>>(
                mapOf("role" to "user", "content" to "What is the weather in Beijing? Use the tool.")
            )
            val result = streamChatCompletion(
                baseUrl = baseUrl,
                apiKey = relayKey!!,
                model = model,
                apiMessages = apiMessages,
                tools = tools,
                temperature = 0.2f,
                topP = 1f,
                maxTokens = 256,
                thinkingMode = ThinkingMode.OFF,
                onDelta = { _, _ -> },
                prefs = null,
                protocol = protocol
            )
            assertTrue("$protocol 带工具请求报错：${result.error}", result.error.isBlank())
            assertTrue(
                "$protocol 带工具请求既无内容也无工具调用",
                result.content.isNotBlank() || result.toolCalls.isNotEmpty()
            )
            println("E2E tools[$protocol] -> content=${result.content.length}, toolCalls=${result.toolCalls.size}, finish=${result.finishReason}")
        }
    }
}
