package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * baseUrl 归一化的 JVM 单元测试。
 *
 * 历史 bug：端点硬拼 `/v1/chat/completions`，而服务商模板大多自带版本段
 * （`/v1`、`/api/paas/v4`、`/api/v3`），于是拼出 `/v1/v1/...` → 404
 * （在真实中转站上复现过：`GET /v1/v1/models` 返回 404）。
 * 归一化规则后来统一收在 ApiService.kt，但一直只有手工实测、没有自动化测试。
 */
class BaseUrlNormalizationTest {

    // ── apiRoot：补 /v1 还是不补 ───────────────────────

    @Test
    fun apiRoot_appendsV1WhenMissing() {
        assertEquals("https://api.deepseek.com/v1", apiRoot("https://api.deepseek.com"))
        assertEquals("https://api.deepseek.com/v1", apiRoot("https://api.deepseek.com/"))
        assertEquals("https://api.deepseek.com/v1", apiRoot("  https://api.deepseek.com/  "))
        // 通义给的是 /compatible-mode，不带版本段，要补
        assertEquals("https://dashscope.aliyuncs.com/compatible-mode/v1", apiRoot("https://dashscope.aliyuncs.com/compatible-mode"))
    }

    @Test
    fun apiRoot_keepsExistingVersionSegment() {
        assertEquals("https://api.openai.com/v1", apiRoot("https://api.openai.com/v1"))
        assertEquals("https://open.bigmodel.cn/api/paas/v4", apiRoot("https://open.bigmodel.cn/api/paas/v4"))
        assertEquals("https://ark.cn-beijing.volces.com/api/v3", apiRoot("https://ark.cn-beijing.volces.com/api/v3"))
        // v1beta 也算版本段（Gemini 的 /v1beta/openai）
        assertEquals("https://generativelanguage.googleapis.com/v1beta/openai", apiRoot("https://generativelanguage.googleapis.com/v1beta/openai"))
        // /openai 是 OpenAI 兼容面，同样视为已就位
        assertEquals("https://api.groq.com/openai/v1", apiRoot("https://api.groq.com/openai/v1"))
    }

    @Test
    fun apiRoot_stripsUserSuppliedEndpointTails() {
        // 用户把完整端点粘进来的情况：尾巴要先剥掉再判断版本段
        assertEquals("https://api.deepseek.com/v1", apiRoot("https://api.deepseek.com/v1/chat/completions"))
        assertEquals("https://api.deepseek.com/v1", apiRoot("https://api.deepseek.com/chat/completions"))
        assertEquals("https://api.deepseek.com/v1", apiRoot("https://api.deepseek.com/completions"))
        assertEquals("https://api.deepseek.com/v1", apiRoot("https://api.deepseek.com/models"))
        assertEquals("https://api.deepseek.com/v1", apiRoot("https://api.deepseek.com/v1/models"))
    }

    @Test
    fun apiRoot_doesNotDoubleUpV1() {
        // 这是历史 404 的直接回归：绝不出现 /v1/v1
        listOf(
            "https://api.openai.com/v1",
            "https://api.openai.com/v1/",
            "https://api.openai.com/v1/chat/completions"
        ).forEach { input ->
            val root = apiRoot(input)
            assertEquals("不该出现 /v1/v1: $root", false, root.contains("/v1/v1"))
            assertEquals("https://api.openai.com/v1", root)
        }
    }

    // ── 三个端点构造器 ─────────────────────────────────

    @Test
    fun endpointBuilders_appendCorrectTails() {
        val base = "https://api.deepseek.com"
        assertEquals("https://api.deepseek.com/v1/chat/completions", chatCompletionsUrl(base))
        assertEquals("https://api.deepseek.com/v1/models", modelsUrl(base))
        assertEquals("https://api.deepseek.com/v1/messages", protocolRequestUrl(base, ApiProtocol.ANTHROPIC_MESSAGES))
        assertEquals("https://api.deepseek.com/v1/responses", protocolRequestUrl(base, ApiProtocol.OPENAI_RESPONSES))
        assertEquals("https://api.deepseek.com/v1/chat/completions", protocolRequestUrl(base, ApiProtocol.CHAT_COMPLETIONS))
    }

    @Test
    fun endpointBuilders_neverContainDoubleVersionSegment() {
        val bases = listOf(
            "https://api.deepseek.com",
            "https://api.deepseek.com/v1",
            "https://api.openai.com/v1/",
            "https://open.bigmodel.cn/api/paas/v4",
            "https://ark.cn-beijing.volces.com/api/v3",
            "https://dashscope.aliyuncs.com/compatible-mode",
            "https://api.groq.com/openai/v1",
            "https://generativelanguage.googleapis.com/v1beta/openai"
        )
        for (b in bases) {
            val urls = listOf(
                chatCompletionsUrl(b),
                modelsUrl(b),
                protocolRequestUrl(b, ApiProtocol.ANTHROPIC_MESSAGES),
                protocolRequestUrl(b, ApiProtocol.OPENAI_RESPONSES)
            )
            urls.forEach { u ->
                assertEquals("出现重复版本段: $u", false, u.contains("/v1/v1"))
                assertEquals("端点必须以 / 开头的一段路径结尾", true, u.startsWith("https://"))
                assertEquals("不应以 / 结尾: $u", false, u.endsWith("/"))
            }
        }
    }

    @Test
    fun endpointBuilders_areIdempotentForFullEndpointInput() {
        // 用户粘贴完整端点时应得到同一个 URL（粘错也不会 404）
        assertEquals(
            chatCompletionsUrl("https://api.deepseek.com"),
            chatCompletionsUrl("https://api.deepseek.com/v1/chat/completions")
        )
        assertEquals(
            modelsUrl("https://api.openai.com"),
            modelsUrl("https://api.openai.com/v1/models")
        )
    }

    // ── 多密钥相关纯函数 ───────────────────────────────

    @Test
    fun hasAnyKey_reflectsKeysNotMirrorField() {
        val withKey = ApiProvider(name = "a", baseUrl = "b", apiKey = "", keys = listOf(ApiKeyEntry(key = "sk-1")))
        val withoutKey = ApiProvider(name = "a", baseUrl = "b", apiKey = "", keys = emptyList())

        assertTrue(withKey.hasAnyKey())
        // 镜像字段为空但 keys 有值 → 仍然算"有密钥"（这就是不能用 apiKey.isBlank() 判断的原因）
        assertFalse(withoutKey.hasAnyKey())
    }

    @Test
    fun effectiveKeys_fallsBackToLegacySingleKey() {
        val legacy = ApiProvider(name = "a", baseUrl = "https://api.deepseek.com", apiKey = "sk-legacy", keys = emptyList())
        val keys = legacy.effectiveKeys()

        assertEquals(1, keys.size)
        assertEquals("sk-legacy", keys[0].key)
        // id 由 baseUrl 派生，保证重启后状态不丢
        assertTrue(keys[0].id.isNotBlank())
    }

    @Test
    fun effectiveKeys_prefersExplicitList() {
        val p = ApiProvider(
            name = "a", baseUrl = "https://api.deepseek.com", apiKey = "sk-mirror",
            keys = listOf(ApiKeyEntry(id = "k1", key = "sk-a"), ApiKeyEntry(id = "k2", key = "sk-b"))
        )
        val keys = p.effectiveKeys()
        assertEquals(listOf("k1", "k2"), keys.map { it.id })
        assertEquals(listOf("sk-a", "sk-b"), keys.map { it.key })
    }
}
