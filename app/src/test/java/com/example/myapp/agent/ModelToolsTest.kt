package com.example.myapp.agent

import com.example.myapp.ApiProtocol
import com.example.myapp.ApiProvider
import com.example.myapp.AppConfig
import com.example.myapp.ChatMessage
import com.example.myapp.ChatSession
import com.example.myapp.FakeChatCoreStore
import com.example.myapp.FakeSharedPreferences
import com.example.myapp.ModelMeta
import com.example.myapp.SearchConfig
import com.example.myapp.ThinkingMode
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * `AppControlTools` 的模型服务商类 + 会话参数工具 JVM 回归。
 *
 * 覆盖 4 个不碰网络的工具：`list_providers_and_models` / `switch_model` /
 * `add_provider` / `set_session_params`。`test_model` 要真发请求，留给 instrumented 测试。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ModelToolsTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun provider(
        name: String = "Relay",
        models: List<String> = listOf("m1", "m2"),
        meta: Map<String, ModelMeta> = emptyMap(),
        protocol: ApiProtocol = ApiProtocol.CHAT_COMPLETIONS
    ) = ApiProvider(
        name = name,
        baseUrl = "https://example.com/v1",
        apiKey = "sk-x",
        models = models,
        modelMeta = meta,
        protocol = protocol
    )

    private fun store(
        providers: List<ApiProvider> = emptyList(),
        sessions: List<ChatSession> = emptyList(),
        providerIndex: Int = 0,
        modelIndex: Int = 0,
        activeSessionId: String = sessions.firstOrNull()?.id ?: ""
    ) = FakeChatCoreStore(
        providers = providers,
        sessions = sessions,
        activeSessionId = activeSessionId,
        providerIndex = providerIndex,
        modelIndex = modelIndex
    )
    private fun ctx(s: FakeChatCoreStore, sessionId: String = "s1") = ToolContext(
        prefs = FakeSharedPreferences(),
        store = s,
        sessionId = sessionId,
        searchConfig = SearchConfig(),
        getAppConfig = { AppConfig() },
        applyAppConfig = {}
    )

    private fun args(vararg kv: Pair<String, Any>): JsonObject {
        val o = JsonObject()
        for ((k, v) in kv) when (v) {
            is String -> o.addProperty(k, v)
            is Boolean -> o.addProperty(k, v)
            is Float -> o.addProperty(k, v)          // 必须先于 Number：Float 也是 Number
            is Double -> o.addProperty(k, v)
            is Long -> o.addProperty(k, v)
            is Number -> o.addProperty(k, v as Int)
        }
        return o
    }

    private fun session(id: String) = ChatSession(id = id, title = "会话$id")

    // ── list_providers_and_models ──

    @Test
    fun listProviders_empty_hasReadableHint() = runTest {
        val r = ListProvidersTool().execute(args(), ctx(store()))
        assertTrue(r.success)
        assertTrue(r.content.contains("尚未配置任何供应商"))
    }

    @Test
    fun listProviders_marksCurrentSelection() = runTest {
        val s = store(
            providers = listOf(provider("A", listOf("a1")), provider("B", listOf("b1", "b2"))),
            providerIndex = 1, modelIndex = 1
        )
        val r = ListProvidersTool().execute(args(), ctx(s))
        assertTrue(r.success)
        assertTrue("应报告当前选中: ${r.content}", r.content.contains("B / b2"))
        assertTrue("选中的模型应有【】标记: ${r.content}", r.content.contains("【b2】"))
        assertTrue("未选中的不该有标记", !r.content.contains("【b1】"))
    }

    @Test
    fun listProviders_showsMetaFlags() = runTest {
        val meta = mapOf(
            "gpt" to ModelMeta(displayName = "GPT", contextWindow = 128000, supportsVision = true, supportsReasoning = true)
        )
        val s = store(providers = listOf(provider("A", listOf("gpt"), meta)))
        val r = ListProvidersTool().execute(args(), ctx(s))
        assertTrue("displayName 应拼在 id 前: ${r.content}", r.content.contains("GPT(gpt)"))
        // compactContextLabel 有自己的舍入规则：128000 显示成 125K
        assertTrue("上下文窗口应有徽章: ${r.content}", r.content.contains("125K"))
        assertTrue("视觉能力应有徽章: ${r.content}", r.content.contains("视觉"))
        assertTrue("推理能力应有徽章: ${r.content}", r.content.contains("推理"))
    }

    @Test
    fun listProviders_showsProtocol() = runTest {
        val s = store(providers = listOf(provider("A", listOf("m"), protocol = ApiProtocol.ANTHROPIC_MESSAGES)))
        val r = ListProvidersTool().execute(args(), ctx(s))
        assertTrue("应显示协议: ${r.content}", r.content.contains("协议:"))
    }

    // ── switch_model ──

    @Test
    fun switchModel_missingParam_fails() = runTest {
        val r = SwitchModelTool().execute(args(), ctx(store(listOf(provider()))))
        assertFalse(r.success)
        assertTrue(r.content.contains("缺少 model"))
    }

    @Test
    fun switchModel_noProvider_fails() = runTest {
        val r = SwitchModelTool().execute(args("model" to "x"), ctx(store()))
        assertFalse(r.success)
        assertTrue(r.content.contains("尚未配置任何供应商"))
    }

    @Test
    fun switchModel_exactNameInCurrentProvider_switches() = runTest {
        val s = store(providers = listOf(provider("A", listOf("a1", "a2"))), providerIndex = 0, modelIndex = 0)
        val r = SwitchModelTool().execute(args("model" to "a2"), ctx(s))
        assertTrue(r.success)
        assertEquals(1, s.modelIndexState.value)
        assertTrue("切换必须落盘", s.saveAllCount > 0)
        assertTrue("应说明下一条消息生效: ${r.content}", r.content.contains("下一条消息生效"))
    }

    @Test
    fun switchModel_partialNameInCurrentProvider_switches() = runTest {
        val s = store(providers = listOf(provider("A", listOf("deepseek-chat", "deepseek-reasoner"))), providerIndex = 0, modelIndex = 0)
        val r = SwitchModelTool().execute(args("model" to "reasoner"), ctx(s))
        assertTrue("部分名应能匹配: ${r.content}", r.success)
        assertEquals(1, s.modelIndexState.value)
    }

    @Test
    fun switchModel_notInCurrent_fallsBackToGlobalSearch() = runTest {
        val s = store(
            providers = listOf(provider("A", listOf("a1")), provider("B", listOf("b1", "b2"))),
            providerIndex = 0, modelIndex = 0
        )
        val r = SwitchModelTool().execute(args("model" to "b2"), ctx(s))
        assertTrue("当前供应商没有时应全局找: ${r.content}", r.success)
        assertEquals("应切到 B", 1, s.providerIndexState.value)
        assertEquals(1, s.modelIndexState.value)
    }

    @Test
    fun switchModel_withProviderArg_targetsThatProvider() = runTest {
        val s = store(
            providers = listOf(provider("A", listOf("shared")), provider("B", listOf("shared"))),
            providerIndex = 0, modelIndex = 0
        )
        val r = SwitchModelTool().execute(args("model" to "shared", "provider" to "B"), ctx(s))
        assertTrue(r.success)
        assertEquals("应切到指定供应商", 1, s.providerIndexState.value)
    }

    @Test
    fun switchModel_providerArgByIndex_targetsThatProvider() = runTest {
        val s = store(providers = listOf(provider("A", listOf("a1")), provider("B", listOf("b1"))), providerIndex = 0)
        val r = SwitchModelTool().execute(args("model" to "b1", "provider" to "1"), ctx(s))
        assertTrue("序号应能定位供应商: ${r.content}", r.success)
        assertEquals(1, s.providerIndexState.value)
    }

    @Test
    fun switchModel_unknownProvider_fails() = runTest {
        val s = store(providers = listOf(provider("A", listOf("a1"))))
        val r = SwitchModelTool().execute(args("model" to "a1", "provider" to "不存在"), ctx(s))
        assertFalse(r.success)
        assertTrue(r.content.contains("未找到供应商"))
    }

    @Test
    fun switchModel_unknownModel_fails() = runTest {
        val s = store(providers = listOf(provider("A", listOf("a1"))))
        val r = SwitchModelTool().execute(args("model" to "nope"), ctx(s))
        assertFalse(r.success)
        assertTrue("应提示用 list_providers 查看: ${r.content}", r.content.contains("list_providers_and_models"))
    }

    // ── add_provider ──

    @Test
    fun addProvider_missingFields_fail() = runTest {
        val s = store()
        assertFalse(AddProviderTool().execute(args("base_url" to "u", "api_key" to "k"), ctx(s)).success)
        assertFalse(AddProviderTool().execute(args("name" to "n", "api_key" to "k"), ctx(s)).success)
        assertEquals("失败不该加供应商", 0, s.providers.size)
    }

    @Test
    fun addProvider_commaSeparatedModels_parsed() = runTest {
        val s = store()
        val r = AddProviderTool().execute(
            args("name" to "新站", "base_url" to "https://x.com/v1", "api_key" to "sk-1", "models" to "m1, m2，m3"),
            ctx(s)
        )
        assertTrue(r.success)
        assertEquals(1, s.providers.size)
        assertEquals("英文逗号与中文逗号都该切开", listOf("m1", "m2", "m3"), s.providers.first().models)
        assertTrue("添加必须落盘", s.saveAllCount > 0)
    }

    @Test
    fun addProvider_modelsAsJsonArray_parsed() = runTest {
        val s = store()
        val o = args("name" to "新站", "base_url" to "https://x.com", "api_key" to "k")
        val arr = JsonArray().apply { add("m1"); add("m2") }
        o.add("models", arr)
        val r = AddProviderTool().execute(o, ctx(s))
        assertTrue(r.success)
        assertEquals(listOf("m1", "m2"), s.providers.first().models)
    }

    @Test
    fun addProvider_trailingSlashTrimmed() = runTest {
        val s = store()
        AddProviderTool().execute(args("name" to "n", "base_url" to "https://x.com/v1/", "api_key" to "k"), ctx(s))
        assertEquals("尾斜杠应去掉，否则拼出 //", "https://x.com/v1", s.providers.first().baseUrl)
    }

    @Test
    fun addProvider_noModels_reportsEmpty() = runTest {
        val s = store()
        val r = AddProviderTool().execute(args("name" to "n", "base_url" to "u", "api_key" to "k"), ctx(s))
        assertTrue(r.success)
        assertTrue("应说明没有模型: ${r.content}", r.content.contains("（无）"))
    }

    // ── set_session_params ──

    @Test
    fun setSessionParams_noSession_fails() = runTest {
        val r = SetSessionParamsTool().execute(args("temperature" to 1.0f), ctx(store(), sessionId = "nope"))
        assertFalse(r.success)
        assertTrue(r.content.contains("找不到当前会话"))
    }

    @Test
    fun setSessionParams_noFields_failsWithNoChanges() = runTest {
        val s = store(sessions = listOf(session("s1")), activeSessionId = "s1")
        val r = SetSessionParamsTool().execute(args(), ctx(s, sessionId = "s1"))
        assertFalse("没给参数不该算成功", r.success)
        assertTrue(r.content.contains("未提供任何要修改的参数"))
    }

    @Test
    fun setSessionParams_temperature_coercedToRange() = runTest {
        val s = store(sessions = listOf(session("s1")), activeSessionId = "s1")
        // 超出 0~2 的值应被夹紧而不是照写
        SetSessionParamsTool().execute(args("temperature" to 99f), ctx(s, sessionId = "s1"))
        assertEquals(2f, s.sessions.first().sessionSettings.temperature, 0.001f)
        SetSessionParamsTool().execute(args("temperature" to -5f), ctx(s, sessionId = "s1"))
        assertEquals(0f, s.sessions.first().sessionSettings.temperature, 0.001f)
    }

    @Test
    fun setSessionParams_topP_coercedToZeroOne() = runTest {
        val s = store(sessions = listOf(session("s1")), activeSessionId = "s1")
        SetSessionParamsTool().execute(args("top_p" to 5f), ctx(s, sessionId = "s1"))
        assertEquals(1f, s.sessions.first().sessionSettings.topP, 0.001f)
    }

    @Test
    fun setSessionParams_maxTokens_coercedToBounds() = runTest {
        val s = store(sessions = listOf(session("s1")), activeSessionId = "s1")
        SetSessionParamsTool().execute(args("max_tokens" to 1), ctx(s, sessionId = "s1"))
        assertEquals("过小的 max_tokens 应被抬到下限", 256, s.sessions.first().sessionSettings.maxTokens)
        SetSessionParamsTool().execute(args("max_tokens" to 999999), ctx(s, sessionId = "s1"))
        assertEquals("过大的 max_tokens 应被压到上限", 128000, s.sessions.first().sessionSettings.maxTokens)
    }

    @Test
    fun setSessionParams_contextLimit_coercedAndZeroMeansUnlimited() = runTest {
        val s = store(sessions = listOf(session("s1")), activeSessionId = "s1")
        SetSessionParamsTool().execute(args("context_limit" to 0), ctx(s, sessionId = "s1"))
        assertEquals("0 应被保留（语义=无限制）", 0, s.sessions.first().sessionSettings.contextMessageLimit)
        SetSessionParamsTool().execute(args("context_limit" to -3), ctx(s, sessionId = "s1"))
        assertEquals("负值应夹到 0", 0, s.sessions.first().sessionSettings.contextMessageLimit)
    }

    @Test
    fun setSessionParams_thinkingMode_mapsAndDefaultsToOff() = runTest {
        val s = store(sessions = listOf(session("s1")), activeSessionId = "s1")
        for ((input, expected) in listOf(
            "low" to ThinkingMode.LOW,
            "medium" to ThinkingMode.MEDIUM,
            "high" to ThinkingMode.HIGH,
            "bogus" to ThinkingMode.OFF
        )) {
            SetSessionParamsTool().execute(args("thinking_mode" to input), ctx(s, sessionId = "s1"))
            assertEquals("thinking_mode=$input", expected, s.sessions.first().thinkingMode)
        }
    }

    @Test
    fun setSessionParams_partialUpdate_keepsOtherFields() = runTest {
        val s = store(sessions = listOf(session("s1")), activeSessionId = "s1")
        val before = s.sessions.first().sessionSettings
        SetSessionParamsTool().execute(args("temperature" to 1.5f), ctx(s, sessionId = "s1"))
        val after = s.sessions.first().sessionSettings
        assertEquals("只改温度", 1.5f, after.temperature, 0.001f)
        assertEquals("top_p 不该被动", before.topP, after.topP, 0.001f)
        assertEquals("max_tokens 不该被动", before.maxTokens, after.maxTokens)
        assertTrue("修改必须落盘", s.saveAllCount > 0)
    }

    @Test
    fun setSessionParams_reportsAllChanges() = runTest {
        val s = store(sessions = listOf(session("s1")), activeSessionId = "s1")
        val r = SetSessionParamsTool().execute(
            args("temperature" to 0.5f, "max_tokens" to 4096, "thinking_mode" to "high"),
            ctx(s, sessionId = "s1")
        )
        assertTrue(r.success)
        assertTrue("应报告温度: ${r.content}", r.content.contains("温度="))
        assertTrue("应报告 max_tokens: ${r.content}", r.content.contains("max_tokens="))
        assertTrue("应报告思考强度: ${r.content}", r.content.contains("思考="))
    }

    // ── 风险等级（驱动审批门）──

    @Test
    fun riskLevels_driveApprovalGate() {
        assertEquals("列供应商是只读", RiskLevel.READ, ListProvidersTool().risk)
        assertEquals("加供应商是写操作", RiskLevel.WRITE, AddProviderTool().risk)
        assertEquals("切模型是可逆切换", RiskLevel.LOW, SwitchModelTool().risk)
        assertEquals("调参数是可逆操作", RiskLevel.LOW, SetSessionParamsTool().risk)

        assertFalse("只读不该被拦", ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(ListProvidersTool().risk))
        assertTrue("加供应商应被默认策略拦", ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(AddProviderTool().risk))
        assertFalse("切模型不该被默认策略拦", ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(SwitchModelTool().risk))
        assertFalse("调参数不该被默认策略拦", ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(SetSessionParamsTool().risk))
    }
}
