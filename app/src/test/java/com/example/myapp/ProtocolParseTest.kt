package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 三条线协议的 SSE / 整体解析 JVM 单元测试（不需要设备、不需要真实密钥）。
 *
 * 为什么值得单测：协议层的错误表现为"token 统计永远走估算值""工具参数只拼上一半"
 * 这种在真机上几乎无法定位的症状。`tools/protocol_check.py` 用 Python 逐字节复刻了
 * 这里的逻辑，但那是第二份实现——**复刻件和实现同时错就会一起通过**。
 * 在 JVM 里直接驱动生产代码，才不会有这个盲区。
 */
class ProtocolParseTest {

    // ── Anthropic：文本与思考增量 ─────────────────────

    @Test
    fun anthropic_textDelta_accumulatesContent() {
        val st = StreamState()

        assertEquals("你", handleAnthropicData("""{"type":"content_block_start","content_block":{"type":"text","text":"你"}}""", st).content)
        assertEquals("好", handleAnthropicData("""{"type":"content_block_delta","delta":{"type":"text_delta","text":"好"}}""", st).content)
        assertEquals("世界", handleAnthropicData("""{"type":"content_block_delta","delta":{"type":"text_delta","text":"世界"}}""", st).content)

        assertEquals("你好世界", st.toResult().content)
    }

    @Test
    fun anthropic_thinkingDelta_accumulatesReasoningSeparately() {
        val st = StreamState()

        // Anthropic 规范：思考增量的字段是 delta.thinking（不是 delta.text）
        val d = handleAnthropicData("""{"type":"content_block_delta","delta":{"type":"thinking_delta","thinking":"让我想想"}}""", st)

        assertEquals("让我想想", d.reasoning)
        assertEquals("", d.content)          // 思考不算正文
        assertEquals("让我想想", st.toResult().reasoning)
    }

    @Test
    fun anthropic_thinkingDeltaInBlockStart_isAlsoRead() {
        val st = StreamState()
        // 有些网关在 content_block_start 里就把整段思考带上
        val d = handleAnthropicData("""{"type":"content_block_start","content_block":{"type":"thinking","thinking":"开头就想"}}""", st)
        assertEquals("开头就想", d.reasoning)
        assertEquals("开头就想", st.toResult().reasoning)
    }

    @Test
    fun anthropic_emptyTextDelta_doesNotEmit() {
        val st = StreamState()
        val d = handleAnthropicData("""{"type":"content_block_delta","delta":{"type":"text_delta","text":""}}""", st)
        assertEquals("", d.content)
        assertEquals("", d.reasoning)
    }

    // ── Anthropic：工具调用分片累积 ────────────────────

    @Test
    fun anthropic_toolUse_concatenatesPartialJson() {
        val st = StreamState()

        handleAnthropicData("""{"type":"content_block_start","content_block":{"type":"tool_use","id":"toolu_1","name":"web_search"}}""", st)
        handleAnthropicData("""{"type":"content_block_delta","delta":{"type":"input_json_delta","partial_json":"{\"query\""}}""", st)
        handleAnthropicData("""{"type":"content_block_delta","delta":{"type":"input_json_delta","partial_json":":\"今天天气\"}"}}""", st)

        val calls = st.toResult().toolCalls
        assertEquals(1, calls.size)
        assertEquals("toolu_1", calls[0].id)
        assertEquals("web_search", calls[0].function?.name)
        assertEquals("""{"query":"今天天气"}""", calls[0].function?.arguments)
    }

    @Test
    fun anthropic_multipleToolUseBlocks_keepSeparateSlots() {
        val st = StreamState()

        handleAnthropicData("""{"type":"content_block_start","content_block":{"type":"tool_use","id":"t1","name":"a"}}""", st)
        handleAnthropicData("""{"type":"content_block_delta","delta":{"type":"input_json_delta","partial_json":"{\"x\":1}"}}""", st)
        handleAnthropicData("""{"type":"content_block_start","content_block":{"type":"tool_use","id":"t2","name":"b"}}""", st)
        handleAnthropicData("""{"type":"content_block_delta","delta":{"type":"input_json_delta","partial_json":"{\"y\":2}"}}""", st)

        val calls = st.toResult().toolCalls
        assertEquals(2, calls.size)
        assertEquals("t1", calls[0].id)
        assertEquals("""{"x":1}""", calls[0].function?.arguments)
        assertEquals("t2", calls[1].id)
        assertEquals("""{"y":2}""", calls[1].function?.arguments)
    }

    @Test
    fun anthropic_toolSlotWithoutArgs_fallsBackToEmptyObject() {
        val st = StreamState()
        handleAnthropicData("""{"type":"content_block_start","content_block":{"type":"tool_use","id":"t1","name":"no_args"}}""", st)

        // 空 arguments 会害得部分服务商报错，必须是合法的空 JSON 对象
        assertEquals("{}", st.toResult().toolCalls[0].function?.arguments)
    }

    // ── Anthropic：用量口径（AGENTS.md 坑 #7）──────────

    @Test
    fun anthropic_inputTokens_onlyFromNonZeroSource() {
        val st = StreamState()

        // 实测：中转站的 message_start.message.usage.input_tokens 恒为 0
        handleAnthropicData("""{"type":"message_start","message":{"usage":{"input_tokens":0,"output_tokens":0}}}""", st)
        assertEquals(0, st.toResult().promptTokens)

        // 真实累计值在 message_delta.usage——只按官方文档读 message_start 会永远落到估算分支
        handleAnthropicData("""{"type":"message_delta","delta":{"stop_reason":"end_turn"},"usage":{"input_tokens":1523,"output_tokens":88}}""", st)

        val r = st.toResult()
        assertEquals(1523, r.promptTokens)
        assertEquals(88, r.completionTokens)
        assertEquals(1611, r.totalTokens)
        assertEquals("end_turn", r.finishReason)
    }

    @Test
    fun anthropic_messageStartWithRealTokens_isAlsoHonored() {
        val st = StreamState()
        handleAnthropicData("""{"type":"message_start","message":{"usage":{"input_tokens":12,"output_tokens":3}}}""", st)
        assertEquals(12, st.toResult().promptTokens)
    }

    // ── Responses：文本 / 推理 / 工具 / 用量 ────────────

    @Test
    fun responses_textDelta_accumulatesContent() {
        val st = StreamState()
        assertEquals("Hel", handleResponsesData("""{"type":"response.output_text.delta","delta":"Hel"}""", st).content)
        assertEquals("lo", handleResponsesData("""{"type":"response.output_text.delta","delta":"lo"}""", st).content)
        assertEquals("Hello", st.toResult().content)
    }

    @Test
    fun responses_reasoningSummaryAndText_bothFeedReasoning() {
        val st = StreamState()
        handleResponsesData("""{"type":"response.reasoning_summary_text.delta","delta":"第一步"}""", st)
        handleResponsesData("""{"type":"response.reasoning_text.delta","delta":"第二步"}""", st)
        assertEquals("第一步第二步", st.toResult().reasoning)
    }

    @Test
    fun responses_functionCall_collectsIdNameAndArguments() {
        val st = StreamState()

        handleResponsesData("""{"type":"response.output_item.added","item":{"type":"function_call","call_id":"call_1","name":"calculator"}}""", st)
        handleResponsesData("""{"type":"response.function_call_arguments.delta","delta":"{\"expr\""}""", st)
        handleResponsesData("""{"type":"response.function_call_arguments.delta","delta":":\"1+1\"}"}""", st)

        val calls = st.toResult().toolCalls
        assertEquals(1, calls.size)
        assertEquals("call_1", calls[0].id)
        assertEquals("calculator", calls[0].function?.name)
        assertEquals("""{"expr":"1+1"}""", calls[0].function?.arguments)
    }

    @Test
    fun responses_functionCall_inlineArgumentsInAddedEvent() {
        val st = StreamState()
        handleResponsesData(
            """{"type":"response.output_item.added","item":{"type":"function_call","id":"c1","name":"f","arguments":"{\"a\":1}"}}""",
            st
        )
        assertEquals("""{"a":1}""", st.toResult().toolCalls[0].function?.arguments)
    }

    @Test
    fun responses_completed_carriesUsageAndStatus() {
        val st = StreamState()
        handleResponsesData("""{"type":"response.output_text.delta","delta":"hi"}""", st)
        handleResponsesData(
            """{"type":"response.completed","response":{"status":"completed","usage":{"input_tokens":10,"output_tokens":5,"total_tokens":15}}}""",
            st
        )

        val r = st.toResult()
        assertEquals(10, r.promptTokens)
        assertEquals(5, r.completionTokens)
        assertEquals(15, r.totalTokens)
        assertEquals("completed", r.finishReason)
    }

    @Test
    fun responses_doneSentinel_isIgnored() {
        val st = StreamState()
        handleResponsesData("[DONE]", st)
        val r = st.toResult()
        assertEquals("", r.content)
        assertEquals(0, r.promptTokens)
    }

    // ── 健壮性 ───────────────────────────────────────

    @Test
    fun malformedPayloads_doNotCrash() {
        val st = StreamState()
        // 残缺 JSON、非对象、空串都应当安静返回空增量，而不是把整条流带崩
        listOf("{ not json", "[]", "null", "", "{\"type\":123}").forEach { payload ->
            val d = handleData(ApiProtocol.ANTHROPIC_MESSAGES, payload, st)
            assertEquals("", d.content)
            assertEquals("", d.reasoning)
        }
        assertEquals("", st.toResult().content)
    }

    @Test
    fun unknownEventTypes_areIgnored() {
        val st = StreamState()
        handleAnthropicData("""{"type":"ping"}""", st)
        handleAnthropicData("""{"type":"content_block_stop"}""", st)
        handleResponsesData("""{"type":"response.created"}""", st)
        assertEquals("", st.toResult().content)
    }

    @Test
    fun handleData_dispatchesByProtocol() {
        val a = StreamState(); val r = StreamState()
        val payload = """{"type":"content_block_delta","delta":{"type":"text_delta","text":"x"}}"""

        // 同一个载荷只有按 Anthropic 解释才产出内容；按 Responses 解释应被忽略
        assertEquals("x", handleData(ApiProtocol.ANTHROPIC_MESSAGES, payload, a).content)
        assertEquals("", handleData(ApiProtocol.OPENAI_RESPONSES, payload, r).content)
    }

    // ── 非流式整体解析 ────────────────────────────────

    @Test
    fun parseFull_anthropic_extractsTextThinkingAndToolUse() {
        val json = """
            {"type":"message","stop_reason":"tool_use",
             "content":[
               {"type":"text","text":"我来搜一下"},
               {"type":"thinking","thinking":"先想一下"},
               {"type":"tool_use","id":"toolu_9","name":"web_search","input":{"query":"天气"}}
             ],
             "usage":{"input_tokens":100,"output_tokens":20}}
        """.trimIndent()

        val r = parseFull(ApiProtocol.ANTHROPIC_MESSAGES, json)

        assertEquals("我来搜一下", r.content)
        assertEquals("先想一下", r.reasoning)
        assertEquals(1, r.toolCalls.size)
        assertEquals("toolu_9", r.toolCalls[0].id)
        assertEquals("web_search", r.toolCalls[0].function?.name)
        assertEquals("""{"query":"天气"}""", r.toolCalls[0].function?.arguments)
        assertEquals("tool_use", r.finishReason)
        assertEquals(100, r.promptTokens)
        assertEquals(20, r.completionTokens)
        assertEquals(120, r.totalTokens)
    }

    @Test
    fun parseFull_responses_extractsOutputTextAndFunctionCall() {
        val json = """
            {"object":"response","status":"completed",
             "output":[
               {"type":"message","content":[{"type":"output_text","text":"答案是 2"}]},
               {"type":"reasoning","summary":[{"type":"summary_text","text":"推理中"}]},
               {"type":"function_call","call_id":"c9","name":"calculator","arguments":"{\"expr\":\"1+1\"}"}
             ],
             "usage":{"input_tokens":8,"output_tokens":4,"total_tokens":12}}
        """.trimIndent()

        val r = parseFull(ApiProtocol.OPENAI_RESPONSES, json)

        assertEquals("答案是 2", r.content)
        assertEquals("推理中", r.reasoning)
        assertEquals("c9", r.toolCalls[0].id)
        assertEquals("calculator", r.toolCalls[0].function?.name)
        assertEquals("""{"expr":"1+1"}""", r.toolCalls[0].function?.arguments)
        assertEquals("completed", r.finishReason)
        assertEquals(12, r.totalTokens)
    }

    @Test
    fun parseFull_responses_withoutTotalTokens_derivesFromParts() {
        val json = """{"output":[],"usage":{"input_tokens":7,"output_tokens":3}}"""
        val r = parseFull(ApiProtocol.OPENAI_RESPONSES, json)
        assertEquals(10, r.totalTokens)
    }

    @Test
    fun parseFull_emptyOutput_isNotAnError() {
        val r = parseFull(ApiProtocol.ANTHROPIC_MESSAGES, """{"content":[]}""")
        assertEquals("", r.content)
        assertEquals("", r.error)
        assertTrue(r.toolCalls.isEmpty())
    }
}
