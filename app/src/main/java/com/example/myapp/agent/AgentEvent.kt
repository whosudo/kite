package com.example.myapp.agent

// ═══════════════════════════════════════════════════
//  引擎 → UI 的过程事件
// ═══════════════════════════════════════════════════

/** Agent 引擎向 UI 发出的过程事件。 */
sealed class AgentEvent {
    /** 新一轮推理开始（1 起）。 */
    data class RoundStarted(val round: Int) : AgentEvent()

    /** 流式文本增量。content=最终回答增量，reasoning=思考增量。 */
    data class Delta(val content: String, val reasoning: String) : AgentEvent()

    /** 某工具调用开始。 */
    data class ToolStarted(
        val callId: String,
        val tool: String,
        val argsPretty: String,
        val risk: RiskLevel
    ) : AgentEvent()

    /** 某工具调用结束。 */
    data class ToolFinished(
        val callId: String,
        val tool: String,
        val summary: String,
        val success: Boolean
    ) : AgentEvent()

    /** 引擎出错（网络/达到最大轮数等）。 */
    data class Failed(val message: String) : AgentEvent()
}

/**
 * 持久化在消息（role = "agent_step"）content 中的结构化步骤数据（Gson JSON）。
 * status: "running" | "done" | "error" | "cancelled"
 * risk:   RiskLevel.name
 */
data class AgentStepData(
    val tool: String,
    val args: String,
    val status: String,
    val summary: String = "",
    val risk: String = "READ"
)
