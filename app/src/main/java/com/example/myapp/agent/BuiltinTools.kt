package com.example.myapp.agent

import com.example.myapp.MessageAttachment
import com.example.myapp.fetchWebPage
import com.example.myapp.searchWeb
import com.google.gson.JsonObject

// ═══════════════════════════════════════════════════
//  内置只读 / 纯计算工具（RiskLevel.READ）
// ═══════════════════════════════════════════════════

/**
 * ExprEval 的最大递归深度。
 *
 * 表达式来自**模型输出**，完全可能出现数千层嵌套括号或 `2^2^2^…` 右结合长链。
 * 没有上限时栈被打爆抛 `StackOverflowError`——它是 `Error` 不是 `Exception`，
 * 计算器工具和 AgentEngine 的两层 `catch (e: Exception)` 都拦不住，
 * 最终逃逸到协程默认 handler：**应用崩溃，或 isStreaming 永不复位导致一直转圈**。
 *
 * 200 层远超任何正常表达式的需要（人手写不出、模型正常输出也不会到），
 * 却远低于默认 1MB 栈的打爆点（每层约 4 帧，1MB 栈约能扛几千层）。
 */
private const val EXPR_MAX_DEPTH = 200

/** 联网搜索。复用现有多引擎 searchWeb。 */
class WebSearchTool : Tool {
    override val name = "web_search"
    override val description = "在互联网上搜索信息。当需要最新资讯、事实核查、或你不确定的知识时使用；返回若干条标题、链接与摘要。"
    override val risk = RiskLevel.READ
    override val group = ToolGroup.BUILTIN
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "query" to mapOf("type" to "string", "description" to "搜索关键词，简洁精准")
        ),
        "required" to listOf("query")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val query = args.str("query") ?: return ToolResult("缺少 query 参数", false, "参数错误")
        val results = try { searchWeb(query, ctx.searchConfig) } catch (_: Exception) { emptyList() }
        if (results.isEmpty()) return ToolResult("未找到「$query」的相关结果。", true, "「$query」无结果")
        val text = results.take(6).mapIndexed { i, r ->
            "[${i + 1}] ${r.title}\n${r.url}\n${r.content}"
        }.joinToString("\n\n")
        return ToolResult(content = "搜索「$query」结果：\n\n$text", success = true, summary = "搜索「$query」→ ${results.size} 条")
    }
}

/** 抓取网页正文。复用现有 fetchWebPage。 */
class FetchUrlTool : Tool {
    override val name = "fetch_url"
    override val description = "抓取指定网页的正文内容并转为文本。当用户给出链接、或需要读取某个具体网页的完整内容时使用。"
    override val risk = RiskLevel.READ
    override val group = ToolGroup.BUILTIN
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "url" to mapOf("type" to "string", "description" to "要抓取的完整 URL（含 http:// 或 https://）")
        ),
        "required" to listOf("url")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val url = args.str("url") ?: return ToolResult("缺少 url 参数", false, "参数错误")
        val r = fetchWebPage(url)
        return if (r.success) {
            val body = if (r.content.length > 8000) r.content.take(8000) + "\n\n…（内容过长已截断）" else r.content
            ToolResult(content = "网页《$url》内容：\n\n$body", success = true, summary = "已抓取 $url")
        } else {
            ToolResult(content = "抓取失败：${r.error}", success = false, summary = "抓取失败")
        }
    }
}

/** 计算器：支持四则运算、幂、括号与常用函数。 */
class CalculatorTool : Tool {
    override val name = "calculator"
    override val description = "计算数学表达式。支持 + - * / % ^、括号、一元正负，以及 sqrt/abs/sin/cos/tan/log/ln/exp/floor/ceil/round/pow/max/min 与常量 pi、e。用于需要精确数值的场景。"
    override val risk = RiskLevel.READ
    override val group = ToolGroup.BUILTIN
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "expression" to mapOf("type" to "string", "description" to "要计算的表达式，例如 (1+2)*3、sqrt(16)+sin(pi/2)、pow(2,10)")
        ),
        "required" to listOf("expression")
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val expr = args.str("expression") ?: return ToolResult("缺少 expression 参数", false, "参数错误")
        return try {
            val v = ExprEval(expr).parse()
            val out = when {
                v.isNaN() -> "NaN"
                v.isInfinite() -> if (v > 0) "∞" else "-∞"
                v == Math.floor(v) && Math.abs(v) < 1e15 -> v.toLong().toString()
                else -> v.toString()
            }
            ToolResult(content = "$expr = $out", success = true, summary = "$expr = $out")
        } catch (e: Exception) {
            ToolResult(content = "表达式无法计算：${e.message}", success = false, summary = "计算失败")
        }
    }
}

/**
 * read_document 单次返回的字符预算。
 *
 * 与 fetch_url 的 8000 字符对齐。文档全文可能到 10 万字符以上（POI 解析的长文档），
 * 原样注入会让请求体瞬间超过模型上下文窗口，服务端返回 400，
 * 用户只看到「⚠️ 请求失败」而不知道是文档太大。
 */
private const val READ_DOC_MAX_CHARS = 8000

/** 按需读取当前会话已上传文档的完整内容。 */
class ReadDocumentTool : Tool {
    override val name = "read_document"
    override val description = "读取用户在本次会话中上传的文档的完整内容。name 留空时列出所有可读文档名；随后可用具体文件名读取全文。"
    override val risk = RiskLevel.READ
    override val group = ToolGroup.BUILTIN
    override val parameters = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "name" to mapOf("type" to "string", "description" to "要读取的文档文件名；留空则列出所有可读文档")
        ),
        "required" to emptyList<String>()
    )

    override suspend fun execute(args: JsonObject, ctx: ToolContext): ToolResult {
        val name = args.strOrEmpty("name").trim()
        val session = ctx.store.sessions.find { it.id == ctx.sessionId }
        val docs = session?.messages
            ?.flatMap { it.attachments }
            ?.filter { !it.isImage && it.contentForApi.isNotBlank() }
            ?.distinctBy { it.name }
            ?: emptyList()
        if (docs.isEmpty()) return ToolResult("本次会话没有可读的文档。", true, "无文档")
        if (name.isEmpty()) {
            val names = docs.joinToString("\n") { "- ${it.name}（约 ${it.contentForApi.length} 字符）" }
            return ToolResult("本次会话可读文档：\n$names", true, "列出 ${docs.size} 个文档")
        }
        val doc = docs.firstOrNull { it.name == name }
            ?: docs.firstOrNull { it.name.contains(name, ignoreCase = true) }
            ?: return ToolResult(
                "未找到文档「$name」。可读文档：${docs.joinToString(", ") { it.name }}",
                false, "未找到"
            )
        return readWithBudget(doc)
    }

    /**
     * 按字符预算读取文档。
     *
     * 文档全文可能远超模型上下文窗口，原样注入只会换来一个服务端 400
     *（用户侧表现为「⚠️ 请求失败」且看不出原因）。
     * 截断时明确告知还有多少没给，让模型知道可以换更具体的问题追问。
     */
    private fun readWithBudget(doc: MessageAttachment): ToolResult {
        val full = doc.contentForApi
        if (full.length <= READ_DOC_MAX_CHARS) {
            return ToolResult(
                content = "《${doc.name}》完整内容：\n\n$full",
                success = true,
                summary = "读取《${doc.name}》"
            )
        }
        val shown = full.take(READ_DOC_MAX_CHARS)
        return ToolResult(
            content = "《${doc.name}》（共 ${full.length} 字符，已展示前 $READ_DOC_MAX_CHARS 字符）：\n\n$shown\n\n" +
                "【文档还有 ${full.length - READ_DOC_MAX_CHARS} 字符未展示。" +
                "请基于已展示内容回答，或换更具体的问题以聚焦相关部分。】",
            success = true,
            summary = "读取《${doc.name}》（截断 ${full.length}→$READ_DOC_MAX_CHARS）"
        )
    }
}

// ── 表达式求值器（递归下降） ────────────────────────────

/**
 * 计算器工具的表达式求值器。
 *
 * internal 而不是 private：这是 33 个工具里唯一带算法复杂度的模块（优先级、右结合幂、
 * 函数表、错误恢复），而"算错一个数"在聊天界面里极难被发现。做成 internal 后由
 * `app/src/test/` 的 JVM 单测直接覆盖。
 */
internal class ExprEval(private val s: String) {
    private var pos = 0

    /**
     * 递归深度计数器。
     *
     * 表达式来自**模型输出**，长度只受 JSON 字符串限制，所以完全可能出现
     * `((((…1…))))` 数千层、`2^2^2^…` 右结合长链或 `----1` 一元链这类病态输入。
     * 每层括号要走 parseExpr→parseTerm→parseFactor→parsePrimary 四帧，
     * 栈被打爆时抛的是 `StackOverflowError`——它是 `Error` 不是 `Exception`，
     * `BuiltinTools.kt` 计算器工具的 `catch (e: Exception)` 和 `AgentEngine` 的那层都拦不住，
     * 最终逃逸到协程默认 handler：**应用崩溃，或 isStreaming 永不复位导致一直转圈**。
     *
     * 200 层远超任何正常表达式的需要，却远低于默认 1MB 栈的打爆点，属于安全余量。
     */
    private var depth = 0

    private fun <T> withDepth(block: () -> T): T {
        require(depth < EXPR_MAX_DEPTH) { "表达式嵌套过深（超过 $EXPR_MAX_DEPTH 层）" }
        depth++
        try {
            return block()
        } finally {
            depth--
        }
    }

    fun parse(): Double {
        val v = parseExpr()
        skipWs()
        require(pos >= s.length) { "多余字符「${s.substring(pos)}」" }
        return v
    }

    private fun skipWs() { while (pos < s.length && s[pos].isWhitespace()) pos++ }

    private fun parseExpr(): Double = withDepth { // 加减
        var v = parseTerm()
        while (true) {
            skipWs()
            if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) {
                val op = s[pos++]; val r = parseTerm()
                v = if (op == '+') v + r else v - r
            } else break
        }
        v
    }

    private fun parseTerm(): Double = withDepth { // 乘除模
        var v = parseFactor()
        while (true) {
            skipWs()
            if (pos < s.length && (s[pos] == '*' || s[pos] == '/' || s[pos] == '%')) {
                val op = s[pos++]; val r = parseFactor()
                v = when (op) { '*' -> v * r; '/' -> v / r; else -> v % r }
            } else break
        }
        v
    }

    private fun parseFactor(): Double = withDepth { // 一元 + 幂（右结合）
        skipWs()
        if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) {
            val op = s[pos++]; val v = parseFactor(); return@withDepth if (op == '-') -v else v
        }
        var base = parsePrimary()
        skipWs()
        if (pos < s.length && s[pos] == '^') { pos++; val e = parseFactor(); base = Math.pow(base, e) }
        base
    }

    private fun parsePrimary(): Double {
        skipWs()
        require(pos < s.length) { "表达式不完整" }
        val c = s[pos]
        if (c == '(') {
            pos++
            val v = withDepth { parseExpr() }
            skipWs()
            require(pos < s.length && s[pos] == ')') { "缺少右括号" }
            pos++
            return v
        }
        if (c.isLetter()) {
            val start = pos
            while (pos < s.length && s[pos].isLetterOrDigit()) pos++
            val id = s.substring(start, pos).lowercase()
            skipWs()
            if (pos < s.length && s[pos] == '(') {
                pos++
                val a = withDepth { parseExpr() }
                skipWs()
                var b = Double.NaN
                if (pos < s.length && s[pos] == ',') { pos++; b = withDepth { parseExpr() }; skipWs() }
                if (pos >= s.length || s[pos] != ')') throw IllegalArgumentException("缺少右括号")
                pos++
                return applyFunc(id, a, b)
            }
            return when (id) {
                "pi" -> Math.PI
                "e" -> Math.E
                else -> throw IllegalArgumentException("未知标识符「$id」")
            }
        }
        val start = pos
        while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
        if (start == pos) throw IllegalArgumentException("无效字符「$c」")
        return s.substring(start, pos).toDouble()
    }

    private fun applyFunc(id: String, a: Double, b: Double): Double = when (id) {
        "sqrt" -> Math.sqrt(a); "abs" -> Math.abs(a)
        "sin" -> Math.sin(a); "cos" -> Math.cos(a); "tan" -> Math.tan(a)
        "log" -> Math.log10(a); "ln" -> Math.log(a); "exp" -> Math.exp(a)
        "floor" -> Math.floor(a); "ceil" -> Math.ceil(a); "round" -> Math.round(a).toDouble()
        "pow" -> Math.pow(a, b); "max" -> Math.max(a, b); "min" -> Math.min(a, b)
        else -> throw IllegalArgumentException("未知函数「$id」")
    }
}
