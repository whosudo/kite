@file:Suppress("MatchingDeclarationName")

package com.example.myapp

/**
 * 侧边栏会话搜索的纯逻辑。
 *
 * 抽成纯函数的原因：搜索命中规则（标题优先、只搜对话正文、片段截取）出错时不会抛异常，
 * 只会静默显示错误结果，靠真机肉眼验证成本极高；放在这里可以被 `app/src/test/` 直接覆盖。
 */

/** 搜索命中信息。 */
data class SessionSearchResult(
    val session: ChatSession,
    /** 命中的片段（标题命中时为空串） */
    val snippet: String = "",
    val titleMatched: Boolean = false
)

/** 参与正文搜索的角色。`agent_step` / `search` / `system` 等辅助消息不算对话内容。 */
private val SEARCHABLE_ROLES = setOf("user", "assistant")

private const val ELLIPSIS = "\u2026"

/**
 * 按关键词过滤会话：标题 + 消息正文（只搜 user/assistant）。
 * 空/空白查询返回全部会话。排序：置顶优先，然后 updatedAt 倒序。
 *
 * 纯函数，不修改 [sessions] 及其中的消息。
 */
fun searchSessions(sessions: List<ChatSession>, query: String): List<SessionSearchResult> {
    val keyword = query.trim()
    val results = if (keyword.isEmpty()) {
        sessions.map { SessionSearchResult(it) }
    } else {
        sessions.mapNotNull { session ->
            // 标题命中优先：此时不再生成正文片段
            if (session.title.contains(keyword, ignoreCase = true)) {
                SessionSearchResult(session, snippet = "", titleMatched = true)
            } else {
                val hit = session.messages.firstOrNull { message ->
                    message.role in SEARCHABLE_ROLES &&
                        message.content.contains(keyword, ignoreCase = true)
                }
                hit?.let { SessionSearchResult(session, snippet = excerptAround(it.content, keyword)) }
            }
        }
    }
    return results.sortedWith(
        compareByDescending<SessionSearchResult> { it.session.pinned }
            .thenByDescending { it.session.updatedAt }
    )
}

/**
 * 从长文本里截出关键词附近的片段，前后各留一点上下文，超长加省略号。
 *
 * 换行会被压成空格（侧边栏一行放不下多行文本）；找不到关键词时退化为前 `2 * radius` 个字符。
 */
fun excerptAround(text: String, query: String, radius: Int = 30): String {
    val r = if (radius > 0) radius else 0
    val flat = flattenForSnippet(text)
    val keyword = flattenForSnippet(query)
    if (keyword.isEmpty()) return flat.take(r * 2)

    val index = flat.indexOf(keyword, ignoreCase = true)
    if (index < 0) return flat.take(r * 2)

    val start = (index - r).coerceAtLeast(0)
    val end = (index + keyword.length + r).coerceAtMost(flat.length)
    val leading = if (start > 0) ELLIPSIS else ""
    val trailing = if (end < flat.length) ELLIPSIS else ""
    return leading + flat.substring(start, end) + trailing
}

private fun flattenForSnippet(text: String): String =
    text.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ')
