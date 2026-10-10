package com.example.myapp.agent

import com.example.myapp.ApiProvider
import com.example.myapp.PresetTemplate
import com.example.myapp.ThinkingMode
import com.example.myapp.compactContextLabel
import com.example.myapp.getAllRolePresets
import com.example.myapp.loadCustomPresets
import com.example.myapp.metaOf
import com.example.myapp.pickKey
import com.example.myapp.saveCustomPresets
import com.example.myapp.testModel
import com.example.myapp.themePresets
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ═══════════════════════════════════════════════════
//  App 控制工具：让模型按需修改本应用的设置
//  （预设 CRUD / 主题外观 / 模型供应商 / 会话参数）
// ═══════════════════════════════════════════════════

// ── 预设角色 ────────────────────────────────────────

/** 列出全部角色预设（内置 + 自定义）。 */
class ListPresetsTool : Tool {
    override val name = "list_presets"
    override val description = "列出所有可用的角色预设（内置与自定义），包含 id、名称、分类与简介，以及当前会话使用的预设。"
    override val risk = RiskLevel.READ
    override val group = ToolGroup.PRESET
    override val parameters = mapOf("type" to "object", "properties" to emptyMap<String, Any>())

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val all = getAllRolePresets(ctx.prefs)
        val cur = ctx.vm.sessions.find { it.id == ctx.sessionId }?.presetId ?: ""
        val txt = all.joinToString("\n") {
            "- [${if (it.isBuiltIn) "内置" else "自定义"}] id=${it.id} | ${it.name} | ${it.category} | ${it.description}"
        }
        return ToolResult("当前会话预设 id=「$cur」\n\n全部预设（${all.size}）：\n$txt", true, "列出 ${all.size} 个预设")
    }
}

/** 新建自定义预设。 */
class CreatePresetTool : Tool {
    override val name = "create_preset"
    override val description = "创建一个新的自定义角色预设。需要提供名称与系统提示词（人设/行为规则），可选分类、简介、开场白。"
    override val risk = RiskLevel.WRITE
    override val group = ToolGroup.PRESET
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "name" to mapOf("type" to "string", "description" to "预设名称"),
            "system_prompt" to mapOf("type" to "string", "description" to "系统提示词，定义角色的人设与行为规则"),
            "category" to mapOf("type" to "string", "description" to "分类，如「🎭 角色扮演」，可留空"),
            "description" to mapOf("type" to "string", "description" to "一句话简介，可留空"),
            "opening_line" to mapOf("type" to "string", "description" to "开场白，可留空")
        ),
        "required" to listOf("name", "system_prompt")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val name = args.str("name") ?: return ToolResult("缺少 name 参数", false, "参数错误")
        val sysPrompt = args.str("system_prompt") ?: return ToolResult("缺少 system_prompt 参数", false, "参数错误")
        val preset = PresetTemplate(
            id = "custom_${System.currentTimeMillis()}",
            name = name,
            category = args.str("category") ?: "🎭 自定义",
            isBuiltIn = false,
            description = args.strOrEmpty("description"),
            systemPrompt = sysPrompt,
            openingLine = args.strOrEmpty("opening_line")
        )
        val custom = loadCustomPresets(ctx.prefs)
        saveCustomPresets(ctx.prefs, custom + preset)
        return ToolResult("已创建自定义预设「$name」(id=${preset.id})。", true, "创建预设「$name」")
    }
}

/** 修改已有自定义预设（内置预设不可改）。 */
class UpdatePresetTool : Tool {
    override val name = "update_preset"
    override val description = "修改一个已存在的自定义预设。通过 id 定位；仅提供需要修改的字段即可（内置预设不可修改）。"
    override val risk = RiskLevel.WRITE
    override val group = ToolGroup.PRESET
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "id" to mapOf("type" to "string", "description" to "要修改的自定义预设 id"),
            "name" to mapOf("type" to "string", "description" to "新名称（可选）"),
            "system_prompt" to mapOf("type" to "string", "description" to "新系统提示词（可选）"),
            "category" to mapOf("type" to "string", "description" to "新分类（可选）"),
            "description" to mapOf("type" to "string", "description" to "新简介（可选）"),
            "opening_line" to mapOf("type" to "string", "description" to "新开场白（可选）")
        ),
        "required" to listOf("id")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val id = args.str("id") ?: return ToolResult("缺少 id 参数", false, "参数错误")
        val custom = loadCustomPresets(ctx.prefs).toMutableList()
        val idx = custom.indexOfFirst { it.id == id }
        if (idx < 0) return ToolResult("未找到可编辑的自定义预设 id=$id（内置预设不可修改）。", false, "未找到")
        var p = custom[idx]
        args.str("name")?.let { p = p.copy(name = it) }
        args.str("system_prompt")?.let { p = p.copy(systemPrompt = it) }
        args.str("category")?.let { p = p.copy(category = it) }
        args.get("description")?.takeIf { !it.isJsonNull }?.let { p = p.copy(description = it.asString) }
        args.get("opening_line")?.takeIf { !it.isJsonNull }?.let { p = p.copy(openingLine = it.asString) }
        custom[idx] = p
        saveCustomPresets(ctx.prefs, custom)
        return ToolResult("已更新预设「${p.name}」(id=$id)。", true, "更新「${p.name}」")
    }
}

/** 删除自定义预设（不可逆）。 */
class DeletePresetTool : Tool {
    override val name = "delete_preset"
    override val description = "删除一个自定义预设（不可逆，内置预设不可删除）。"
    override val risk = RiskLevel.DESTRUCTIVE
    override val group = ToolGroup.PRESET
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf("id" to mapOf("type" to "string", "description" to "要删除的自定义预设 id")),
        "required" to listOf("id")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val id = args.str("id") ?: return ToolResult("缺少 id 参数", false, "参数错误")
        val custom = loadCustomPresets(ctx.prefs)
        val target = custom.firstOrNull { it.id == id }
            ?: return ToolResult("未找到自定义预设 id=$id。", false, "未找到")
        saveCustomPresets(ctx.prefs, custom.filter { it.id != id })
        // 若当前会话正在使用该预设，清空引用
        withContext(Dispatchers.Main) {
            ctx.vm.sessions.find { it.id == ctx.sessionId }?.let {
                if (it.presetId == id) { it.presetId = ""; ctx.vm.saveAll() }
            }
        }
        return ToolResult("已删除自定义预设「${target.name}」。", true, "删除「${target.name}」")
    }
}

/** 将当前会话切换到指定预设。 */
class ApplyPresetTool : Tool {
    override val name = "apply_preset"
    override val description = "把当前会话切换到指定的角色预设（通过 id 或名称）。"
    override val risk = RiskLevel.LOW
    override val group = ToolGroup.PRESET
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf("id" to mapOf("type" to "string", "description" to "预设 id 或名称")),
        "required" to listOf("id")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val key = args.str("id") ?: return ToolResult("缺少 id 参数", false, "参数错误")
        val all = getAllRolePresets(ctx.prefs)
        val p = all.firstOrNull { it.id == key } ?: all.firstOrNull { it.name == key }
            ?: return ToolResult("未找到预设「$key」。", false, "未找到")
        withContext(Dispatchers.Main) {
            ctx.vm.sessions.find { it.id == ctx.sessionId }?.let { it.presetId = p.id; ctx.vm.saveAll() }
        }
        return ToolResult("已将当前会话预设切换为「${p.name}」。新人设将在下一条消息生效。", true, "应用「${p.name}」")
    }
}

// ── 主题与外观 ──────────────────────────────────────

/** 列出可用主题。 */
class ListThemesTool : Tool {
    override val name = "list_themes"
    override val description = "列出所有内置主题（id 与名称）以及当前主题、深色模式状态。"
    override val risk = RiskLevel.READ
    override val group = ToolGroup.THEME
    override val parameters = mapOf("type" to "object", "properties" to emptyMap<String, Any>())

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val cfg = withContext(Dispatchers.Main) { ctx.getAppConfig() }
        val txt = themePresets.joinToString("\n") { "- id=${it.id} | ${it.name}" }
        val mode = when {
            cfg.followSystemTheme -> "跟随系统"
            cfg.isDarkMode -> "深色"
            else -> "浅色"
        }
        return ToolResult("当前主题 id=${cfg.themeId}，深色模式=$mode。\n\n可用主题：\n$txt\n（另可用 set_accent_color 设置自定义主色）", true, "列出 ${themePresets.size} 个主题")
    }
}

/** 切换主题。 */
class SetThemeTool : Tool {
    override val name = "set_theme"
    override val description = "切换应用主题为指定内置主题（通过 id 或名称）。"
    override val risk = RiskLevel.LOW
    override val group = ToolGroup.THEME
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf("theme_id" to mapOf("type" to "string", "description" to "主题 id 或名称，如 purple、ocean、经典紫")),
        "required" to listOf("theme_id")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val key = args.str("theme_id") ?: return ToolResult("缺少 theme_id 参数", false, "参数错误")
        val theme = themePresets.firstOrNull { it.id == key } ?: themePresets.firstOrNull { it.name == key }
            ?: return ToolResult("未知主题「$key」。可用：${themePresets.joinToString { it.id }}", false, "未知主题")
        withContext(Dispatchers.Main) {
            ctx.applyAppConfig(ctx.getAppConfig().copy(themeId = theme.id, useDynamicColor = false))
        }
        return ToolResult("已切换主题为「${theme.name}」。", true, "主题→${theme.name}")
    }
}

/** 设置深色/浅色/跟随系统。 */
class SetDarkModeTool : Tool {
    override val name = "set_dark_mode"
    override val description = "设置应用的明暗模式。mode 取值：dark（深色）、light（浅色）、system（跟随系统）。"
    override val risk = RiskLevel.LOW
    override val group = ToolGroup.THEME
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf("mode" to mapOf("type" to "string", "enum" to listOf("dark", "light", "system"), "description" to "明暗模式")),
        "required" to listOf("mode")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val mode = args.str("mode")?.lowercase() ?: return ToolResult("缺少 mode 参数", false, "参数错误")
        withContext(Dispatchers.Main) {
            val c = ctx.getAppConfig()
            val updated = when (mode) {
                "dark" -> c.copy(isDarkMode = true, followSystemTheme = false, useDynamicColor = false)
                "light" -> c.copy(isDarkMode = false, followSystemTheme = false, useDynamicColor = false)
                else -> c.copy(followSystemTheme = true, useDynamicColor = false)
            }
            ctx.applyAppConfig(updated)
        }
        val label = when (mode) { "dark" -> "深色"; "light" -> "浅色"; else -> "跟随系统" }
        return ToolResult("已切换为${label}模式。", true, "→$label")
    }
}

/** 设置自定义主色。 */
class SetAccentColorTool : Tool {
    override val name = "set_accent_color"
    override val description = "把主题主色设置为指定的十六进制颜色（如 #7C4DFF），会切换到自定义主题。"
    override val risk = RiskLevel.LOW
    override val group = ToolGroup.THEME
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf("color" to mapOf("type" to "string", "description" to "十六进制颜色，如 #7C4DFF")),
        "required" to listOf("color")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val raw = args.str("color") ?: return ToolResult("缺少 color 参数", false, "参数错误")
        val hex = if (raw.startsWith("#")) raw else "#$raw"
        if (!Regex("^#[0-9a-fA-F]{6}$").matches(hex)) return ToolResult("颜色格式无效，应为 #RRGGBB。", false, "格式错误")
        withContext(Dispatchers.Main) {
            ctx.applyAppConfig(ctx.getAppConfig().copy(themeId = "custom", customPrimary = hex.uppercase(), useDynamicColor = false))
        }
        return ToolResult("已将主色设置为 ${hex.uppercase()}。", true, "主色→${hex.uppercase()}")
    }
}

// ── 模型与供应商 ────────────────────────────────────

/** 列出供应商与模型。 */
class ListProvidersTool : Tool {
    override val name = "list_providers_and_models"
    override val description = "列出所有已配置的 API 供应商及其模型，标出当前选中的供应商与模型，" +
        "并附上协议、上下文窗口、是否支持图片/推理、是否已停用等标记。"

    override val risk = RiskLevel.READ
    override val group = ToolGroup.MODEL
    override val parameters = mapOf("type" to "object", "properties" to emptyMap<String, Any>())

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val provs = ctx.vm.providers.toList()
        val pIdx = ctx.vm.providerIndexState.value
        val mIdx = ctx.vm.modelIndexState.value
        if (provs.isEmpty()) return ToolResult("尚未配置任何供应商。", true, "无供应商")
        val txt = provs.mapIndexed { i, p ->
            val models = p.models.mapIndexed { j, m ->
                val meta = p.metaOf(m)
                val title = if (meta.displayName.isNotBlank()) "${meta.displayName}($m)" else m
                val flags = buildString {
                    if (!meta.enabled) append("停用")
                    if (meta.contextWindow > 0) {
                        if (isNotEmpty()) append("/")
                        append(compactContextLabel(meta.contextWindow))
                    }
                    if (meta.supportsVision) { if (isNotEmpty()) append("/"); append("视觉") }
                    if (meta.supportsReasoning) { if (isNotEmpty()) append("/"); append("推理") }
                }
                val decorated = if (flags.isNotEmpty()) "$title[$flags]" else title
                if (i == pIdx && j == mIdx) "【$decorated】" else decorated
            }.joinToString(", ")
            "[$i] ${p.name} (${p.baseUrl}) 协议: ${p.protocol.label} 模型: $models"
        }.joinToString("\n")
        val cur = provs.getOrNull(pIdx)?.let { "${it.name} / ${it.models.getOrNull(mIdx) ?: "?"}" } ?: "无"
        return ToolResult("当前选中：$cur\n\n供应商列表：\n$txt", true, "列出 ${provs.size} 个供应商")
    }
}

/** 测试模型连通性。 */
class TestModelTool : Tool {
    override val name = "test_model"
    override val description = "测试某个模型是否可用（发起一次极小的请求）。不填参数则测试当前选中的模型。"
    override val risk = RiskLevel.READ
    override val group = ToolGroup.MODEL
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "provider_index" to mapOf("type" to "integer", "description" to "供应商序号（可选，默认当前）"),
            "model" to mapOf("type" to "string", "description" to "模型名（可选，默认当前）")
        ),
        "required" to emptyList<String>()
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val pIdx = args.intOrNull("provider_index") ?: ctx.vm.providerIndexState.value
        val prov = ctx.vm.providers.getOrNull(pIdx)
            ?: return ToolResult("供应商序号 $pIdx 不存在。", false, "无供应商")
        val model = args.str("model") ?: prov.models.getOrNull(ctx.vm.modelIndexState.value) ?: prov.models.firstOrNull() ?: ""
        if (model.isEmpty()) return ToolResult("该供应商没有可测试的模型。", false, "无模型")
        val r = testModel(prov.baseUrl, prov.pickKey(), model, prov.protocol)
        val status = if (r.success) "✅ 可用" else "❌ 不可用"
        return ToolResult("$status ${prov.name}/$model：${r.message}（${r.latencyMs}ms）", r.success, "$status $model")
    }
}

/** 切换当前使用的模型。 */
class SwitchModelTool : Tool {
    override val name = "switch_model"
    override val description = "切换当前使用的模型。提供模型名（必要时提供供应商名或序号）；仅在已配置的供应商/模型中选择。"
    override val risk = RiskLevel.LOW
    override val group = ToolGroup.MODEL
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "model" to mapOf("type" to "string", "description" to "要切换到的模型名"),
            "provider" to mapOf("type" to "string", "description" to "供应商名或序号（可选）")
        ),
        "required" to listOf("model")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val model = args.str("model") ?: return ToolResult("缺少 model 参数", false, "参数错误")
        val provs = ctx.vm.providers.toList()
        if (provs.isEmpty()) return ToolResult("尚未配置任何供应商。", false, "无供应商")

        val providerArg = args.str("provider")
        var pIdx = -1
        var mIdx = -1
        if (providerArg != null) {
            pIdx = providerArg.toIntOrNull()
                ?: provs.indexOfFirst { it.name == providerArg }.takeIf { it >= 0 }
                ?: provs.indexOfFirst { it.name.contains(providerArg, true) }
            if (pIdx < 0 || pIdx >= provs.size) return ToolResult("未找到供应商「$providerArg」。", false, "未找到")
            mIdx = provs[pIdx].models.indexOfFirst { it == model }.takeIf { it >= 0 }
                ?: provs[pIdx].models.indexOfFirst { it.contains(model, true) }
        } else {
            // 先在当前供应商找，再全局找
            val curP = ctx.vm.providerIndexState.value
            val inCur = provs.getOrNull(curP)?.models?.indexOfFirst { it == model || it.contains(model, true) } ?: -1
            if (inCur >= 0) { pIdx = curP; mIdx = inCur }
            else {
                outer@ for (i in provs.indices) {
                    val j = provs[i].models.indexOfFirst { it == model || it.contains(model, true) }
                    if (j >= 0) { pIdx = i; mIdx = j; break@outer }
                }
            }
        }
        if (pIdx < 0 || mIdx < 0) return ToolResult("在已配置的供应商中未找到模型「$model」。可先用 list_providers_and_models 查看。", false, "未找到")
        withContext(Dispatchers.Main) {
            ctx.vm.providerIndexState.value = pIdx
            ctx.vm.modelIndexState.value = mIdx
            ctx.vm.saveAll()
        }
        val finalModel = provs[pIdx].models.getOrNull(mIdx)
            ?: return ToolResult(
                "供应商「${provs[pIdx].name}」的模型列表里没有第 ${mIdx + 1} 个模型（可能刚被删掉）。" +
                    "可用 list_providers_and_models 重新查看。",
                false, "未找到"
            )
        return ToolResult("已切换到 ${provs[pIdx].name} / $finalModel。将在下一条消息生效。", true, "模型→$finalModel")
    }
}

/** 添加新的 API 供应商（含密钥，敏感）。 */
class AddProviderTool : Tool {
    override val name = "add_provider"
    override val description = "添加一个新的 API 供应商（OpenAI 兼容）。需要名称、base_url、api_key 与模型列表。"
    override val risk = RiskLevel.WRITE
    override val group = ToolGroup.MODEL
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "name" to mapOf("type" to "string", "description" to "供应商名称"),
            "base_url" to mapOf("type" to "string", "description" to "API 基础地址，如 https://api.deepseek.com"),
            "api_key" to mapOf("type" to "string", "description" to "API 密钥"),
            "models" to mapOf("type" to "string", "description" to "模型名列表，用英文逗号分隔")
        ),
        "required" to listOf("name", "base_url", "api_key")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val name = args.str("name") ?: return ToolResult("缺少 name 参数", false, "参数错误")
        val baseUrl = args.str("base_url") ?: return ToolResult("缺少 base_url 参数", false, "参数错误")
        val apiKey = args.strOrEmpty("api_key")
        val models = when {
            args.get("models")?.isJsonArray == true ->
                args.getAsJsonArray("models").mapNotNull { runCatching { it.asString }.getOrNull() }.filter { it.isNotBlank() }
            args.str("models") != null ->
                args.str("models")!!.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
            else -> emptyList()
        }
        withContext(Dispatchers.Main) {
            ctx.vm.providers.add(ApiProvider(name = name, baseUrl = baseUrl.trimEnd('/'), apiKey = apiKey, models = models))
            ctx.vm.saveAll()
        }
        return ToolResult("已添加供应商「$name」，模型：${models.joinToString().ifEmpty { "（无）" }}。", true, "添加供应商「$name」")
    }
}

// ── 会话参数 ────────────────────────────────────────

/** 调整当前会话的生成参数。 */
class SetSessionParamsTool : Tool {
    override val name = "set_session_params"
    override val description = "调整当前会话的生成参数：temperature(0~2)、top_p(0~1)、max_tokens、context_limit（上下文消息数，0=无限制）、thinking_mode(off/low/medium/high)。仅提供需要修改的项。"
    override val risk = RiskLevel.LOW
    override val group = ToolGroup.SESSION
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "temperature" to mapOf("type" to "number", "description" to "采样温度 0~2"),
            "top_p" to mapOf("type" to "number", "description" to "核采样 0~1"),
            "max_tokens" to mapOf("type" to "integer", "description" to "最大输出 token"),
            "context_limit" to mapOf("type" to "integer", "description" to "上下文消息数，0=无限制"),
            "thinking_mode" to mapOf("type" to "string", "enum" to listOf("off", "low", "medium", "high"), "description" to "思考强度")
        ),
        "required" to emptyList<String>()
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val session = ctx.vm.sessions.find { it.id == ctx.sessionId }
            ?: return ToolResult("找不到当前会话。", false, "无会话")
        val changes = mutableListOf<String>()
        withContext(Dispatchers.Main) {
            var ss = session.sessionSettings
            args.floatOrNull("temperature")?.let { val v = it.coerceIn(0f, 2f); ss = ss.copy(temperature = v); changes.add("温度=$v") }
            args.floatOrNull("top_p")?.let { val v = it.coerceIn(0f, 1f); ss = ss.copy(topP = v); changes.add("top_p=$v") }
            args.intOrNull("max_tokens")?.let { val v = it.coerceIn(256, 128000); ss = ss.copy(maxTokens = v); changes.add("max_tokens=$v") }
            args.intOrNull("context_limit")?.let { val v = it.coerceIn(0, 1000); ss = ss.copy(contextMessageLimit = v); changes.add("上下文=$v") }
            session.sessionSettings = ss
            args.str("thinking_mode")?.let { m ->
                val mode = when (m.lowercase()) {
                    "low" -> ThinkingMode.LOW; "medium" -> ThinkingMode.MEDIUM; "high" -> ThinkingMode.HIGH; else -> ThinkingMode.OFF
                }
                session.thinkingMode = mode; changes.add("思考=${mode.label}")
            }
            ctx.vm.saveAll()
        }
        if (changes.isEmpty()) return ToolResult("未提供任何要修改的参数。", false, "无改动")
        return ToolResult("已更新会话参数：${changes.joinToString("，")}。", true, changes.joinToString("，"))
    }
}
