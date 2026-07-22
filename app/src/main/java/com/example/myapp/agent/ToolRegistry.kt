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

    /** App 控制工具（预设 / 主题 / 模型 / 会话参数）。 */
    fun appControlTools(): List<Tool> = listOf(
        // 预设
        ListPresetsTool(), CreatePresetTool(), UpdatePresetTool(), DeletePresetTool(), ApplyPresetTool(),
        // 主题外观
        ListThemesTool(), SetThemeTool(), SetDarkModeTool(), SetAccentColorTool(),
        // 模型供应商
        ListProvidersTool(), TestModelTool(), SwitchModelTool(), AddProviderTool(),
        // 会话参数
        SetSessionParamsTool()
    )

    /**
     * 根据设置组装最终工具集。
     * @param appControlEnabled 是否启用 app 控制工具
     */
    fun buildTools(appControlEnabled: Boolean): List<Tool> {
        val list = ArrayList<Tool>(builtinTools())
        if (appControlEnabled) list.addAll(appControlTools())
        return list
    }
}
