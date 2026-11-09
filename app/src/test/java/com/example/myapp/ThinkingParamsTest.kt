package com.example.myapp

import com.google.gson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 思考参数的方言映射。
 *
 * 这些断言直接对应各家官方文档：
 * - DeepSeek https://api-docs.deepseek.com/guides/thinking_mode
 * - 阿里百炼 https://help.aliyun.com/zh/model-studio/deep-thinking
 *
 * 重点是**关闭档**：旧实现关闭时什么都不发，服务端于是用默认值
 * （DeepSeek V4 / Qwen3.5 / GLM 默认开思考），用户看到「关了还在想」。
 */
class ThinkingParamsTest {

    private fun ThinkingRequest.thinking(): JsonObject =
        fields["thinking"] as? JsonObject ?: JsonObject()

    private fun ThinkingRequest.reasoning(): JsonObject =
        fields["reasoning"] as? JsonObject ?: JsonObject()

    // ── AUTO 方言识别 ──────────────────────────────

    @Test
    fun auto_dashscopeWinsOverModelName() {
        // 同一个 deepseek 模型走百炼时用 enable_thinking，而不是 DeepSeek 官方的 thinking.type
        assertEquals(
            ThinkingStyle.ENABLE_THINKING,
            resolveThinkingStyle(ThinkingStyle.AUTO, "https://dashscope.aliyuncs.com/compatible-mode/v1", "deepseek-v3.2")
        )
    }

    @Test
    fun auto_detectsByUrl() {
        assertEquals(
            ThinkingStyle.DEEPSEEK,
            resolveThinkingStyle(ThinkingStyle.AUTO, "https://api.deepseek.com", "anything")
        )
        assertEquals(
            ThinkingStyle.GLM,
            resolveThinkingStyle(ThinkingStyle.AUTO, "https://open.bigmodel.cn/api/paas/v4", "glm-4.6")
        )
        assertEquals(
            ThinkingStyle.KIMI,
            resolveThinkingStyle(ThinkingStyle.AUTO, "https://api.moonshot.cn/v1", "kimi-k2")
        )
        assertEquals(
            ThinkingStyle.REASONING_EFFORT,
            resolveThinkingStyle(ThinkingStyle.AUTO, "https://api.openai.com/v1", "gpt-5")
        )
    }

    @Test
    fun auto_detectsByModelNameOnGenericRelay() {
        assertEquals(
            ThinkingStyle.DEEPSEEK,
            resolveThinkingStyle(ThinkingStyle.AUTO, "https://relay.example.com/v1", "deepseek-v4-flash")
        )
        assertEquals(
            ThinkingStyle.GLM,
            resolveThinkingStyle(ThinkingStyle.AUTO, "https://relay.example.com/v1", "glm-5")
        )
        assertEquals(
            ThinkingStyle.KIMI,
            resolveThinkingStyle(ThinkingStyle.AUTO, "https://relay.example.com/v1", "kimi-k3")
        )
        assertEquals(
            ThinkingStyle.ENABLE_THINKING,
            resolveThinkingStyle(ThinkingStyle.AUTO, "https://relay.example.com/v1", "qwen3.8-max")
        )
        assertEquals(
            ThinkingStyle.REASONING_EFFORT,
            resolveThinkingStyle(ThinkingStyle.AUTO, "https://relay.example.com/v1", "o3-mini")
        )
    }

    @Test
    fun auto_unknownModelFallsBackToEnableThinking() {
        assertEquals(
            ThinkingStyle.ENABLE_THINKING,
            resolveThinkingStyle(ThinkingStyle.AUTO, "https://relay.example.com/v1", "sensenova-6.8-flash-lite")
        )
    }

    @Test
    fun explicitStyleIsNeverOverridden() {
        assertEquals(
            ThinkingStyle.NONE,
            resolveThinkingStyle(ThinkingStyle.NONE, "https://api.deepseek.com", "deepseek-v4-pro")
        )
    }

    // ── 关闭档：必须显式下发 ────────────────────────

    @Test
    fun off_deepseekSendsDisabled() {
        val req = thinkingRequest(
            ApiProtocol.CHAT_COMPLETIONS, ThinkingStyle.DEEPSEEK,
            "https://api.deepseek.com", "deepseek-v4-flash", ThinkingMode.OFF
        )
        assertEquals("disabled", req.thinking().get("type").asString)
        assertFalse(req.fields.containsKey("enable_thinking"))
    }

    @Test
    fun off_qwenSendsEnableThinkingFalse() {
        val req = thinkingRequest(
            ApiProtocol.CHAT_COMPLETIONS, ThinkingStyle.ENABLE_THINKING,
            "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen3.5-plus", ThinkingMode.OFF
        )
        assertEquals(false, req.fields["enable_thinking"])
        assertFalse(req.fields.containsKey("thinking_budget"))
    }

    @Test
    fun off_openAiSendsReasoningEffortNone() {
        val req = thinkingRequest(
            ApiProtocol.CHAT_COMPLETIONS, ThinkingStyle.REASONING_EFFORT,
            "https://api.openai.com/v1", "gpt-5", ThinkingMode.OFF
        )
        assertEquals("none", req.fields["reasoning_effort"])
    }

    @Test
    fun off_anthropicProtocolSendsDisabledThinking() {
        val req = thinkingRequest(
            ApiProtocol.ANTHROPIC_MESSAGES, ThinkingStyle.AUTO,
            "https://api.anthropic.com", "claude-sonnet-5", ThinkingMode.OFF
        )
        assertEquals("disabled", req.thinking().get("type").asString)
        assertEquals(0, req.minMaxTokens)
    }

    @Test
    fun off_responsesProtocolSendsReasoningNone() {
        val req = thinkingRequest(
            ApiProtocol.OPENAI_RESPONSES, ThinkingStyle.AUTO,
            "https://api.openai.com/v1", "gpt-5", ThinkingMode.OFF
        )
        assertEquals("none", req.reasoning().get("effort").asString)
    }

    @Test
    fun off_noneStyleSendsNothing() {
        val req = thinkingRequest(
            ApiProtocol.CHAT_COMPLETIONS, ThinkingStyle.NONE,
            "https://relay.example.com/v1", "whatever", ThinkingMode.OFF
        )
        assertTrue(req.fields.isEmpty())
    }

    // ── 开启档：强度映射 ────────────────────────────

    @Test
    fun budgetsMapToDocumentedValues() {
        assertEquals(0, thinkingBudget(ThinkingMode.OFF))
        assertEquals(1024, thinkingBudget(ThinkingMode.LOW))
        assertEquals(4096, thinkingBudget(ThinkingMode.MEDIUM))
        assertEquals(16384, thinkingBudget(ThinkingMode.HIGH))
    }

    @Test
    fun effortMapsToDocumentedValues() {
        assertEquals("none", thinkingEffort(ThinkingMode.OFF))
        assertEquals("low", thinkingEffort(ThinkingMode.LOW))
        assertEquals("medium", thinkingEffort(ThinkingMode.MEDIUM))
        assertEquals("high", thinkingEffort(ThinkingMode.HIGH))
    }

    @Test
    fun on_qwenSendsBudget() {
        val req = thinkingRequest(
            ApiProtocol.CHAT_COMPLETIONS, ThinkingStyle.ENABLE_THINKING,
            "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen3.5-plus", ThinkingMode.HIGH
        )
        assertEquals(true, req.fields["enable_thinking"])
        assertEquals(16384, req.fields["thinking_budget"])
        assertEquals(0, req.minMaxTokens)
    }

    @Test
    fun on_deepseekSendsToggleAndEffort() {
        val req = thinkingRequest(
            ApiProtocol.CHAT_COMPLETIONS, ThinkingStyle.DEEPSEEK,
            "https://api.deepseek.com", "deepseek-v4-pro", ThinkingMode.MEDIUM
        )
        assertEquals("enabled", req.thinking().get("type").asString)
        assertEquals("medium", req.fields["reasoning_effort"])
    }

    @Test
    fun on_glmAndKimiOnlySendToggle() {
        val glm = thinkingRequest(
            ApiProtocol.CHAT_COMPLETIONS, ThinkingStyle.GLM,
            "https://open.bigmodel.cn/api/paas/v4", "glm-5", ThinkingMode.HIGH
        )
        assertEquals("enabled", glm.thinking().get("type").asString)
        assertFalse(glm.fields.containsKey("reasoning_effort"))

        val kimi = thinkingRequest(
            ApiProtocol.CHAT_COMPLETIONS, ThinkingStyle.KIMI,
            "https://api.moonshot.cn/v1", "kimi-k2", ThinkingMode.LOW
        )
        assertEquals("enabled", kimi.thinking().get("type").asString)
    }

    @Test
    fun on_anthropicReservesHeadroomForAnswer() {
        val req = thinkingRequest(
            ApiProtocol.ANTHROPIC_MESSAGES, ThinkingStyle.AUTO,
            "https://api.anthropic.com", "claude-sonnet-5", ThinkingMode.HIGH
        )
        assertEquals("enabled", req.thinking().get("type").asString)
        assertEquals(16384, req.thinking().get("budget_tokens").asInt)
        // 必须给最终回答留空间，否则预算吃满 max_tokens 会拿到空回复
        assertTrue(req.minMaxTokens > 16384)
    }

    @Test
    fun on_responsesSendsEffort() {
        val req = thinkingRequest(
            ApiProtocol.OPENAI_RESPONSES, ThinkingStyle.AUTO,
            "https://api.openai.com/v1", "gpt-5", ThinkingMode.LOW
        )
        assertEquals("low", req.reasoning().get("effort").asString)
    }

    // ── 只思考模型 ──────────────────────────────────

    @Test
    fun cannotDisableRecognizesThinkingOnlyModels() {
        assertTrue(cannotDisableThinking("deepseek-reasoner"))
        assertTrue(cannotDisableThinking("kimi-k2-thinking"))
        assertTrue(cannotDisableThinking("qwen3-235b-a22b-thinking-2507"))
        assertTrue(cannotDisableThinking("qwq-plus"))
        assertFalse(cannotDisableThinking("qwen3-8b"))
        assertFalse(cannotDisableThinking("deepseek-v4-flash"))
    }
}
