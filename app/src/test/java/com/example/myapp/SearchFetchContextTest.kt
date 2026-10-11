package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `SearchFetchContext` 的 JVM 回归——`sendMessage` 里联网搜索与网页抓取的纯逻辑。
 *
 * 这些格式字符串在真机上只在「模型真的调了搜索」时才走到，极易烂在无人区。
 * 另外原文里「网页内容拼接」出现了两次（搜索路径与抓取规则路径各一份），
 * 现收口到 `buildFetchedLinkContext`，两条路径的格式一致性由这里保证。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class SearchFetchContextTest {

    private fun result(title: String, url: String, content: String) = SearchResult(title, url, content)

    // ── extractUrls ──

    @Test
    fun extractUrls_findsHttpAndHttps() {
        val urls = extractUrls("看下 http://a.com/x 和 https://b.org/y?z=1")
        assertEquals(listOf("http://a.com/x", "https://b.org/y?z=1"), urls)
    }

    @Test
    fun extractUrls_dedupesKeepingFirstOccurrence() {
        val urls = extractUrls("https://a.com 然后 https://b.com 再 https://a.com")
        assertEquals(listOf("https://a.com", "https://b.com"), urls)
    }

    @Test
    fun extractUrls_emptyWhenNone() {
        assertTrue(extractUrls("没有链接的普通文本").isEmpty())
        assertTrue(extractUrls("").isEmpty())
    }

    @Test
    fun extractUrls_stopsAtWhitespace() {
        // 正则不含空白，URL 在空格处截断
        val urls = extractUrls("https://a.com/x 后面的文字")
        assertEquals(listOf("https://a.com/x"), urls)
    }

    @Test
    fun extractUrls_handlesPunctuationAdjacent() {
        // 句点、逗号不在字符类里，会被排除
        val urls = extractUrls("详见https://a.com/doc。下一步")
        assertEquals(listOf("https://a.com/doc"), urls)
    }

    // ── buildSearchContext ──

    @Test
    fun buildSearchContext_emptyReturnsNull() {
        assertNull(buildSearchContext(emptyList(), "问题"))
    }

    @Test
    fun buildSearchContext_apiContentNumbersPlainly() {
        val ctx = buildSearchContext(
            listOf(result("标题一", "https://a.com", "内容一"), result("标题二", "https://b.com", "内容二")),
            "原始问题"
        )!!
        // 出站上下文用纯文本编号，不带 Markdown
        assertTrue("第 1 条格式不对: ${ctx.apiContent}",
            ctx.apiContent.contains("[1] 标题一\nhttps://a.com\n内容一"))
        assertTrue("第 2 条格式不对: ${ctx.apiContent}",
            ctx.apiContent.contains("[2] 标题二\nhttps://b.com\n内容二"))
        // 用户原始内容在前、搜索上下文在后（与网页抓取路径顺序相反）
        assertTrue("用户内容应拼在前面: ${ctx.apiContent}", ctx.apiContent.startsWith("原始问题\n\n"))
        assertTrue("应有引导语: ${ctx.apiContent}",
            ctx.apiContent.contains("以下是搜索到的相关资料，请参考后回答用户问题：\n\n"))
        // 出站上下文不该带 emoji 或 Markdown 链接
        assertTrue("出站上下文不该有 emoji: ${ctx.apiContent}", !ctx.apiContent.contains("🔍"))
    }

    @Test
    fun buildSearchContext_displayUsesMarkdownLinks() {
        val ctx = buildSearchContext(listOf(result("标题", "https://a.com", "内容")), "q")!!
        assertTrue(ctx.displayMessage.startsWith("🔍 搜索结果：\n\n"))
        assertTrue("展示消息应做成 Markdown 链接: ${ctx.displayMessage}",
            ctx.displayMessage.contains("**[1] [标题](https://a.com)**\n内容"))
    }

    @Test
    fun buildSearchContext_twoFormatsDifferDeliberately() {
        val ctx = buildSearchContext(listOf(result("T", "https://a.com", "C")), "q")!!
        // 出站上下文与展示消息格式刻意不同，不能误改成同一份
        assertFalse(ctx.apiContent.contains("🔍"))
        assertFalse(ctx.displayMessage.contains("以下是搜索到的相关资料"))
    }

    @Test
    fun buildSearchContext_orderDiffersFromFetchPath() {
        // 搜索路径是「用户内容在前」，网页抓取路径是「抓取内容在前、用户内容在后」。
        // 这个差异极易在重构时被抹平，故显式钉住。
        val search = buildSearchContext(listOf(result("T", "u", "C")), "USER")!!
        assertTrue("搜索：用户内容在前", search.apiContent.startsWith("USER\n\n"))

        val fetched = buildFetchedLinkContext(listOf("https://a.com" to "甲"), "USER")!!
        assertTrue("抓取：用户内容在后", fetched.apiContent.endsWith("\n\n---\n\nUSER"))
        assertFalse("抓取：用户内容不在最前", fetched.apiContent.startsWith("USER"))
    }

    // ── buildFetchedLinkContext ──

    @Test
    fun buildFetchedLinkContext_emptyReturnsNull() {
        assertNull(buildFetchedLinkContext(emptyList(), "已有内容"))
    }

    @Test
    fun buildFetchedLinkContext_wrapsWithHeaderAndSeparator() {
        val ctx = buildFetchedLinkContext(
            listOf("https://a.com" to "甲内容", "https://b.com" to "乙内容"),
            "原始问题"
        )!!
        assertTrue(ctx.apiContent.startsWith("以下是从网页中提取的内容，请参考后回答用户问题：\n\n"))
        assertTrue("每条网页应有二级标题: ${ctx.apiContent}", ctx.apiContent.contains("## 网页: https://a.com\n\n甲内容"))
        assertTrue("多条之间应有分隔线: ${ctx.apiContent}", ctx.apiContent.contains("\n\n---\n\n"))
        // 原始内容拼在最后
        assertTrue(ctx.apiContent.endsWith("\n\n---\n\n原始问题"))
        // 展示消息就是中间的 block 本身
        assertEquals("## 网页: https://a.com\n\n甲内容\n\n---\n\n## 网页: https://b.com\n\n乙内容", ctx.displayMessage)
    }

    @Test
    fun buildFetchedLinkContext_singleEntryHasNoSeparator() {
        val ctx = buildFetchedLinkContext(listOf("https://a.com" to "甲"), "q")!!
        assertFalse("单条不该出现分隔线: ${ctx.displayMessage}", ctx.displayMessage.contains("---"))
    }

    // ── buildFetchErrorStatus ──

    @Test
    fun buildFetchErrorStatus_emptyReturnsNull() {
        assertNull(buildFetchErrorStatus(emptyList()))
    }

    @Test
    fun buildFetchErrorStatus_formatsAsBulletList() {
        val msg = buildFetchErrorStatus(listOf("https://a.com: 超时", "https://b.com: 404"))!!
        assertTrue(msg.startsWith("⚠️ 以下网页抓取失败：\n"))
        assertTrue(msg.contains("- https://a.com: 超时"))
        assertTrue(msg.contains("- https://b.com: 404"))
    }

    // ── matchWebFetchRules ──

    @Test
    fun matchWebFetchRules_blankTriggerNeverMatches() {
        // 空触发词会让 contains("") 恒真，把全部 URL 都抓一遍
        val rules = listOf(WebFetchRule(trigger = "", urls = listOf("https://a.com")))
        val m = matchWebFetchRules(rules, "任意文本")
        assertTrue(m.rules.isEmpty())
        assertTrue(m.urls.isEmpty())
    }

    @Test
    fun matchWebFetchRules_matchesCaseInsensitively() {
        val rules = listOf(WebFetchRule(trigger = "天气", urls = listOf("https://a.com")))
        val m = matchWebFetchRules(rules, "今天天气怎么样")
        assertEquals(1, m.rules.size)
        assertEquals(listOf("https://a.com"), m.urls)
    }

    @Test
    fun matchWebFetchRules_collectsUrlsAcrossMatchedRulesDeduped() {
        val rules = listOf(
            WebFetchRule(trigger = "A", urls = listOf("https://x.com", "https://y.com")),
            WebFetchRule(trigger = "B", urls = listOf("https://y.com", "https://z.com")),
            WebFetchRule(trigger = "C", urls = listOf("https://never.com"))
        )
        val m = matchWebFetchRules(rules, "文本含 A 和 B")
        assertEquals(2, m.rules.size)
        assertEquals("跨规则汇总并去重", listOf("https://x.com", "https://y.com", "https://z.com"), m.urls)
    }

    @Test
    fun matchWebFetchRules_dropsBlankUrls() {
        val rules = listOf(WebFetchRule(trigger = "A", urls = listOf("https://ok.com", "", "  ")))
        assertEquals(listOf("https://ok.com"), matchWebFetchRules(rules, "A").urls)
    }

    @Test
    fun matchWebFetchRules_noMatchReturnsEmpty() {
        val rules = listOf(WebFetchRule(trigger = "触发词", urls = listOf("https://a.com")))
        val m = matchWebFetchRules(rules, "完全不相关的文本")
        assertTrue(m.rules.isEmpty())
        assertTrue(m.urls.isEmpty())
    }

    // ── resolveTokenStats ──

    @Test
    fun resolveTokenStats_prefersServerValues() {
        val s = resolveTokenStats(total = 500, prompt = 100, completion = 400)
        assertEquals(100, s.prompt)
        assertEquals(400, s.completion)
        assertEquals(500, s.total)
        assertTrue(s.hasReal)
    }

    @Test
    fun resolveTokenStats_fallsBackToSumWhenTotalZero() {
        // 部分网关只给分项不给 total
        val s = resolveTokenStats(total = 0, prompt = 120, completion = 380)
        assertEquals(500, s.total)
        assertTrue("有分项也算真实统计", s.hasReal)
    }

    @Test
    fun resolveTokenStats_allZeroMeansEstimated() {
        val s = resolveTokenStats(total = 0, prompt = 0, completion = 0, promptEst = 30, completionEst = 70)
        assertEquals(30, s.prompt)
        assertEquals(70, s.completion)
        assertEquals("total 也必须是估算出来的，不能是 0", 100, s.total)
        assertFalse("全零说明只能估算", s.hasReal)
    }

    @Test
    fun resolveTokenStats_partialCountsStillCountAsReal() {
        assertTrue(resolveTokenStats(0, 5, 0).hasReal)
        assertTrue(resolveTokenStats(0, 0, 7).hasReal)
    }

    @Test
    fun resolveTokenStats_missingPromptUsesEstimate() {
        // 服务端给了 completion 与 total 但漏了 prompt：prompt 用估算补，
        // total 仍以服务端为准（不重算，否则会和服务端对不上）
        val s = resolveTokenStats(total = 500, prompt = 0, completion = 400, promptEst = 90)
        assertEquals(90, s.prompt)
        assertEquals(400, s.completion)
        assertEquals(500, s.total)
        assertTrue(s.hasReal)
    }

    @Test
    fun resolveTokenStats_missingCompletionUsesEstimate() {
        val s = resolveTokenStats(total = 0, prompt = 120, completion = 0, completionEst = 60)
        assertEquals(120, s.prompt)
        assertEquals(60, s.completion)
        assertEquals("total 由估算后的分项相加", 180, s.total)
        assertTrue(s.hasReal)
    }
}
