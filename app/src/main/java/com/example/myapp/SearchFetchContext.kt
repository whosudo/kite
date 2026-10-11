package com.example.myapp

/**
 * 发送路径里「联网搜索 + 网页抓取」的纯逻辑集中地。
 *
 * 从 `Screens.kt` 的 `sendMessage` 抽出：这些函数只做字符串与列表加工，
 * 不碰协程、不碰 Compose 状态、不碰网络，因此可被 JVM 单测直接覆盖。
 * 抽出的动机不只是"缩短方法"——原文里同一段「网页内容拼接」出现了两次
 * （搜索路径与抓取规则路径各一份），改一处漏一处的风险真实存在。
 */

// ── URL 提取 ────────────────────────────────────────

private val URL_REGEX = Regex("https?://[\\w./?=&%-]+")

/** 从用户输入里抓出所有 URL，去重且保持出现顺序。 */
fun extractUrls(text: String): List<String> =
    URL_REGEX.findAll(text).map { it.value }.distinct().toList()

// ── 联网搜索结果 ────────────────────────────────────

/**
 * 搜索结果的两份产物：拼进出站内容的上下文，与插进会话供人看的展示消息。
 *
 * 原文两者格式不同（上下文用纯文本编号，展示用 Markdown 链接），刻意保持不一致。
 * 注意拼接顺序：**用户原始内容在前、搜索上下文在后**（与网页抓取路径相反）。
 */
data class SearchContextText(
    /** 拼进 userMessageContent 后的完整文本。 */
    val apiContent: String,
    /** 作为 `search` 角色消息插进会话的展示文本。 */
    val displayMessage: String
)

/**
 * @param results     搜索结果；为空返回 null（调用方据此跳过整个分支）
 * @param userContent 原始用户内容（拼在搜索结果之前）
 */
fun buildSearchContext(results: List<SearchResult>, userContent: String): SearchContextText? {
    if (results.isEmpty()) return null
    val apiContext = "以下是搜索到的相关资料，请参考后回答用户问题：\n\n" +
        results.mapIndexed { i, r -> "[${i + 1}] ${r.title}\n${r.url}\n${r.content}" }
            .joinToString("\n\n")
    val display = "🔍 搜索结果：\n\n" +
        results.mapIndexed { i, r -> "**[${i + 1}] [${r.title}](${r.url})**\n${r.content}" }
            .joinToString("\n\n")
    return SearchContextText(apiContent = "$userContent\n\n$apiContext", displayMessage = display)
}

// ── 网页抓取内容 ────────────────────────────────────

/**
 * 抓取到的网页内容的两份产物，格式与 [buildSearchContext] 相同。
 *
 * 原文里这段拼接出现了两次（用户输入带 URL 的路径、抓取规则命中的路径），
 * 两边格式完全一致，因此收口到此处。
 */
data class FetchedLinkContext(
    val apiContent: String,
    val displayMessage: String
)

/**
 * @param fetched     (url, markdown) 列表；为空返回 null
 * @param userContent 已累积的用户内容（会被拼到抓取内容后面）
 */
fun buildFetchedLinkContext(
    fetched: List<Pair<String, String>>,
    userContent: String
): FetchedLinkContext? {
    if (fetched.isEmpty()) return null
    val block = fetched.joinToString("\n\n---\n\n") { (url, md) -> "## 网页: $url\n\n$md" }
    val apiContent = "以下是从网页中提取的内容，请参考后回答用户问题：\n\n$block\n\n---\n\n$userContent"
    return FetchedLinkContext(apiContent = apiContent, displayMessage = block)
}

/** 抓取失败时插进会话的状态消息。为空列表返回 null。 */
fun buildFetchErrorStatus(errors: List<String>): String? {
    if (errors.isEmpty()) return null
    return "⚠️ 以下网页抓取失败：\n" + errors.joinToString("\n") { "- $it" }
}

// ── 网页抓取规则匹配 ────────────────────────────────

/** 规则命中的结果：命中的规则本体，以及去重后待抓取的 URL。 */
data class MatchedFetchRules(
    val rules: List<WebFetchRule>,
    val urls: List<String>
)

/**
 * 按触发词匹配抓取规则（大小写不敏感），并汇总去重后的待抓 URL。
 *
 * 触发词为空的规则永不命中——空串会让 `contains("")` 恒为真，把全部 URL 都抓一遍。
 */
fun matchWebFetchRules(rules: List<WebFetchRule>, text: String): MatchedFetchRules {
    val matched = rules.filter { it.trigger.isNotBlank() && text.contains(it.trigger, ignoreCase = true) }
    val urls = matched.flatMap { it.urls }.filter { it.isNotBlank() }.distinct()
    return MatchedFetchRules(rules = matched, urls = urls)
}

// ── token 统计汇总 ──────────────────────────────────

/** token 统计的最终口径。 */
data class TokenStats(
    val prompt: Int,
    val completion: Int,
    val total: Int,
    /** true 表示拿到了真实统计；false 表示只能靠估算。 */
    val hasReal: Boolean
)

/**
 * 汇总一次请求的 token，服务端没给 usage 时用估算值兜底。
 *
 * 口径（两条路径共用）：
 * - `hasReal` = 三项里有任意一项非零。部分网关只给分项不给 total，仍算真实。
 * - total 优先用服务端值；为 0 时退回 prompt + completion。
 * - 走估算时，prompt / completion / total 全部换成估算值。
 *
 * @param total       服务端 total
 * @param prompt      服务端 prompt
 * @param completion  服务端 completion
 * @param promptEst   prompt 估算值（`estimateTokens(systemPrompt) + 出站消息之和`）
 * @param completionEst completion 估算值（`estimateTokens(正文) + estimateTokens(思考)`）
 */
fun resolveTokenStats(
    total: Int,
    prompt: Int,
    completion: Int,
    promptEst: Int = 0,
    completionEst: Int = 0
): TokenStats {
    val hasReal = total > 0 || prompt > 0 || completion > 0
    if (!hasReal) {
        // 全零：完全靠估算，total 也必须是估算出来的（不能是 0）
        return TokenStats(
            prompt = promptEst,
            completion = completionEst,
            total = promptEst + completionEst,
            hasReal = false
        )
    }
    val p = if (prompt > 0) prompt else promptEst
    val c = if (completion > 0) completion else completionEst
    val t = if (total > 0) total else p + c
    return TokenStats(prompt = p, completion = c, total = t, hasReal = true)
}
