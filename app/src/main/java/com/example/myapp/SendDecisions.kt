package com.example.myapp

/**
 * 流式回答被中断时追加在正文末尾的标记（幂等：已带标记就不重复追加）。
 *
 * 用于让用户能分辨「回答本来就这么短」与「生成被中断了」。
 * 放在顶层而非 Screens.kt 内部，便于单测引用。
 */
const val STREAM_INTERRUPTED_MARK = "⏹ 已中断"

// ═══════════════════ sendMessage 的判定 ═══════════════════
//
// `Screens.kt` 的 `sendMessage`（435 行）里有十来处"决定接下来怎么做"的小判定。
// 它们每一处都满足：**错了不抛异常、不报警，只是行为静默地偏掉**——
// 比如该自动命名时没命名、该剔除图片时没剔除、流式失败后留一个空气泡。
// 收口到这里，让这些判定可被 JVM 单测钉住。
//
// 这些函数**不持有任何状态**，只接收值、返回结论；
// 状态所有权仍在 Composable 里，因此抽取它们不改变旋屏等任何运行时行为。
// （`SendTarget` 在独立的 `SendTarget.kt`——detekt 的 MatchingDeclarationName
//   要求"文件只有一个顶层类时文件名匹配类名"，故单独放。）

/**
 * 从持久化的供应商列表 + 选中下标解析出「这次要发给谁、发什么模型」。
 *
 * 原实现的兜底链（逐级降级，任何一级失效都不抛异常）：
 * 1. `providers[providerIndex]`，下标越界则取第一条；
 * 2. 连第一条都没有 → 构造一个 `ApiProvider("未配置", "")` 占位；
 * 3. 模型：`provider.models[modelIndex]`，越界则空串（由调用方判空并提示）。
 *
 * @param providers     从 prefs 读出的供应商列表（可能为空）
 * @param providerIndex 持久化的供应商下标（可能越界）
 * @param modelIndex    持久化的模型下标（可能越界）
 */
fun resolveSendTarget(
    providers: List<ApiProvider>,
    providerIndex: Int,
    modelIndex: Int
): SendTarget {
    val provider = providers.getOrElse(providerIndex) {
        providers.firstOrNull() ?: ApiProvider("未配置", "")
    }
    val model = provider.models.getOrElse(modelIndex) { "" }
    return SendTarget(provider, model)
}

/**
 * 发送前的校验，返回**用户可见的错误文案**；返回 null 表示可以发送。
 *
 * 顺序有含义：先查密钥再查模型——两者都缺时提示密钥（配密钥是第一步）。
 */
fun validateSendTarget(provider: ApiProvider, model: String): String? = when {
    !provider.hasAnyKey() -> "请先在设置中配置 API Key"
    model.isBlank() -> "请先在设置中配置模型"
    else -> null
}

/**
 * 是否该在发送前提示「本条消息的图片不会发送」。
 *
 * 这条判定编码了项目的核心约定 **未知 ≠ 不支持**：
 * 只有**明确登记** `supportsVision = false` 时才提示（并后续真的剔除），
 * 元数据未登记（`isKnown()` 为 false）时一律放行，不因"没收录"误伤用户的图。
 *
 * 另外要求**确实带了图片**——没有图片时即使模型不支持看图也不该弹这条。
 */
fun shouldWarnVisionStripped(attachedFiles: List<AttachedFile>, meta: ModelMeta): Boolean =
    attachedFiles.any { it.isImage } && meta.isKnown() && !meta.supportsVision

/**
 * 首轮对话的自动命名：返回新标题，返回 null 表示不该改。
 *
 * 原实现的判据是「**消息数不超过 2** 且标题仍是默认的"新对话"」——
 * 2 条正好是"用户一条 + AI 占位一条"，即第一轮刚发出去的状态。
 * 超过 2 条说明用户已经聊过，此时不能把标题改成最新一句。
 *
 * 标题文本：**存全量**（只把换行/连续空白压成单个空格）。
 *
 * 早期这里是 `text.take(20)`，硬切 20 个字符且**不加省略号**，
 * 于是侧边栏里会出现「write a long detaile」「ping test one two th」这种
 * 半截词——看起来像被挤掉了，实际是存进 prefs 时就只有 20 字，永远长不回来。
 * 现在不截：显示层用 `maxLines = 1 + TextOverflow.Ellipsis` 按实际宽度自适应，
 * 窄屏自动省略、宽屏能看到更多，且用户重新打开时标题仍是完整的。
 *
 * 输入为空（纯附件）时用 "📎 附件" 兜底。
 */
fun autoTitleFor(text: String, messageCount: Int, currentTitle: String): String? {
    if (messageCount > 2) return null
    if (currentTitle != "新对话") return null
    // 换行必须压掉：标题在侧边栏是单行显示，多行文本会让 maxLines=1 的省略位置很难看
    val flattened = text.replace(Regex("\\s+"), " ").trim()
    return flattened.ifEmpty { "📎 附件" }
}

/** 是否该生成本轮追问。会话开关与会话设置开关是**或**的关系（任一开即生成）。 */
fun shouldGenerateFollowup(followupQuestions: Boolean, autoGenerateReplies: Boolean): Boolean =
    followupQuestions || autoGenerateReplies

/**
 * 是否该调一次模型来生成标题。
 *
 * 判据是「**用户与 AI 各恰好一条**且有内容」——即第一轮对话刚结束。
 * 之后用户继续聊就不该再改标题了。
 */
fun shouldAutoTitle(userMessageCount: Int, aiMessageCount: Int): Boolean =
    userMessageCount == 1 && aiMessageCount == 1

/**
 * 是否该移除末尾的「空 assistant 占位消息」。
 *
 * 流式失败/取消时，气泡可能停在 content 与 reasoningContent **都为空**的状态，
 * 此时留着就是一个空白气泡。两者有一个非空就说明有实际产出，不能删。
 */
fun shouldRemoveTrailingEmptyAssistant(last: ChatMessage?): Boolean =
    last != null && last.role == "assistant" &&
        last.content.isEmpty() && last.reasoningContent.isEmpty()

/**
 * Agent 失败时是否该把错误文案填进末尾气泡。
 *
 * **与 [shouldRemoveTrailingEmptyAssistant] 的条件刻意不同**：这里只看 `content` 为空，
 * 不管 reasoning。因为 reasoning 是"思考过程"，用户要的是回答——没有回答就该显示错误，
 * 思考内容留着无害。若沿用"两者皆空"的条件，会出现"有思考、无回答、也无错误提示"的空洞气泡。
 */
fun shouldFillFailedBubble(last: ChatMessage?): Boolean =
    last != null && last.role == "assistant" && last.content.isEmpty()

/**
 * 是否该做「主动记忆提炼」。
 *
 * 三个条件同时满足：总开关开、自动提炼开、且本轮用户与 AI 都有实际内容
 * （空内容提炼不出事实，只会浪费一次请求）。
 */
fun shouldCaptureMemory(
    memoryEnabled: Boolean,
    memoryAutoCapture: Boolean,
    lastUser: String,
    lastAi: String
): Boolean = memoryEnabled && memoryAutoCapture && lastUser.isNotBlank() && lastAi.isNotBlank()

/**
 * Agent 新一轮开始（`RoundStarted` 且 round > 1）时是否该清空已累积正文。
 *
 * 语义：新一轮开始意味着上一轮以工具调用结束，其正文只是「前言」。
 * 不清空的话最终气泡会把前言的 Markdown 和最后一轮的回答拼在一起。
 * 仅在正文**非空**时才需要清（空则无可清）。
 */
fun shouldClearBodyOnNewRound(round: Int, last: ChatMessage?): Boolean =
    round > 1 && last != null && last.role == "assistant" && last.content.isNotEmpty()

/** 是否走 Agent 引擎：会话开了 Agent 模式、且手动联网搜索关闭（两者互斥）。 */
fun shouldUseAgent(agentModeEnabled: Boolean, searchEnabled: Boolean): Boolean =
    agentModeEnabled && !searchEnabled
