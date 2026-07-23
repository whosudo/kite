package com.example.myapp.agent

// ═══════════════════════════════════════════════════
//  工具注册表：按设置组装启用的工具集
// ═══════════════════════════════════════════════════

object ToolRegistry {

    /** 内置只读 / 纯计算工具（Agent 模式开启时始终可用）。 */
    fun builtinTools(): List<Tool> = listOf(
        WebSearchTool(),
        FetchUrlTool(),
        CalculatorTool(),
        ReadDocumentTool()
    )

    /** App 控制工具（预设 / 主题 / 模型 / 会话参数 / 会话管控）。 */
    fun appControlTools(): List<Tool> = listOf(
        // 预设
        ListPresetsTool(), CreatePresetTool(), UpdatePresetTool(), DeletePresetTool(), ApplyPresetTool(),
        // 主题外观
        ListThemesTool(), SetThemeTool(), SetDarkModeTool(), SetAccentColorTool(),
        // 模型供应商
        ListProvidersTool(), TestModelTool(), SwitchModelTool(), AddProviderTool(),
        // 会话参数
        SetSessionParamsTool(),
        // 会话管控（增删查改，含内容）
        ListSessionsTool(), ReadSessionTool(), SearchSessionsTool(),
        CreateSessionTool(), SwitchSessionTool(), RenameSessionTool(),
        PinSessionTool(), DeleteSessionTool(),
        EditSessionMessageTool(), DeleteSessionMessageTool()
    )

    /** 记忆工具（主动记忆库的增删查改；仅在记忆系统开启时提供）。 */
    fun memoryTools(): List<Tool> = listOf(
        SaveMemoryTool(), RecallMemoryTool(), ListMemoryTool(), UpdateMemoryTool(), ForgetMemoryTool()
    )

    /**
     * 根据设置组装最终工具集。
     * @param appControlEnabled 是否启用 app 控制工具（含会话管控）
     * @param memoryEnabled     是否启用记忆工具
     */
    fun buildTools(appControlEnabled: Boolean, memoryEnabled: Boolean): List<Tool> {
        val list = ArrayList<Tool>(builtinTools())
        if (appControlEnabled) list.addAll(appControlTools())
        if (memoryEnabled) list.addAll(memoryTools())
        return list
    }
}
