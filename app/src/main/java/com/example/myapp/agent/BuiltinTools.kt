package com.example.myapp.agent

import com.example.myapp.fetchWebPage
import com.example.myapp.searchWeb
import com.google.gson.JsonObject

// ═══════════════════════════════════════════════════
//  内置只读 / 纯计算工具（RiskLevel.READ）
// ═══════════════════════════════════════════════════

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
        val session = ctx.vm.sessions.find { it.id == ctx.sessionId }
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
        return ToolResult(content = "《${doc.name}》完整内容：\n\n${doc.contentForApi}", success = true, summary = "读取《${doc.name}》")
    }
}

// ── 表达式求值器（递归下降） ────────────────────────────

private class ExprEval(private val s: String) {
    private var pos = 0

    fun parse(): Double {
        val v = parseExpr()
        skipWs()
        if (pos < s.length) throw IllegalArgumentException("多余字符「${s.substring(pos)}」")
        return v
    }

    private fun skipWs() { while (pos < s.length && s[pos].isWhitespace()) pos++ }

    private fun parseExpr(): Double { // 加减
        var v = parseTerm()
        while (true) {
            skipWs()
            if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) {
                val op = s[pos++]; val r = parseTerm()
                v = if (op == '+') v + r else v - r
            } else break
        }
        return v
    }

    private fun parseTerm(): Double { // 乘除模
        var v = parseFactor()
        while (true) {
            skipWs()
            if (pos < s.length && (s[pos] == '*' || s[pos] == '/' || s[pos] == '%')) {
                val op = s[pos++]; val r = parseFactor()
                v = when (op) { '*' -> v * r; '/' -> v / r; else -> v % r }
            } else break
        }
        return v
    }

    private fun parseFactor(): Double { // 一元 + 幂（右结合）
        skipWs()
        if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) {
            val op = s[pos++]; val v = parseFactor(); return if (op == '-') -v else v
        }
        var base = parsePrimary()
        skipWs()
        if (pos < s.length && s[pos] == '^') { pos++; val e = parseFactor(); base = Math.pow(base, e) }
        return base
    }

    private fun parsePrimary(): Double {
        skipWs()
        if (pos >= s.length) throw IllegalArgumentException("表达式不完整")
        val c = s[pos]
        if (c == '(') {
            pos++; val v = parseExpr(); skipWs()
            if (pos >= s.length || s[pos] != ')') throw IllegalArgumentException("缺少右括号")
            pos++; return v
        }
        if (c.isLetter()) {
            val start = pos
            while (pos < s.length && s[pos].isLetterOrDigit()) pos++
            val id = s.substring(start, pos).lowercase()
            skipWs()
            if (pos < s.length && s[pos] == '(') {
                pos++
                val a = parseExpr(); skipWs()
                var b = Double.NaN
                if (pos < s.length && s[pos] == ',') { pos++; b = parseExpr(); skipWs() }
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
