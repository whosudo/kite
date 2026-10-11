package com.example.myapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `estimateTokens` 的 JVM 回归。
 *
 * 这是服务端不返回 usage 时**唯一**的兜底口径，直接显示在消息气泡上。
 * 估错了用户会看到"明明很短却显示几千 token"，且无从判断是模型还是客户端的问题。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class EstimateTokensTest {

    @Test
    fun empty_isZero() {
        assertEquals(0, estimateTokens(""))
    }

    @Test
    fun pureAscii_fourCharsPerToken() {
        // 4 字符 = 1 token
        assertEquals(1, estimateTokens("abcd"))
        assertEquals(2, estimateTokens("abcdefgh"))
        // 不足 4 个也要算 1（上取整）
        assertEquals(1, estimateTokens("a"))
        assertEquals(1, estimateTokens("abc"))
    }

    @Test
    fun pureChinese_oneAndHalfPerChar() {
        // 1 字 = 1.5 token，上取整
        assertEquals(2, estimateTokens("中"))      // ceil(1.5) = 2
        assertEquals(3, estimateTokens("中文"))    // ceil(3.0) = 3
        assertEquals(5, estimateTokens("中文字"))  // ceil(4.5) = 5
    }

    @Test
    fun cjkCoversChineseJapaneseKorean() {
        // 三个区段都算 CJK：0x4E00-0x9FFF 汉字、0x3040-0x30FF 假名、0xAC00-0xD7A3 谚文
        val han = estimateTokens("中")
        val kana = estimateTokens("あ")   // ひらがな
        val hangul = estimateTokens("한")  // 谚文
        assertEquals("汉字", han, kana)
        assertEquals("假名", han, hangul)
    }

    @Test
    fun mixedText_countsSeparately() {
        // 中英混排：分开估算比混在一起准
        val mixed = estimateTokens("ab中")   // 2 个 other + 1 个 cjk
        // ceil(2/4 + 1*1.5) = ceil(0.5 + 1.5) = ceil(2.0) = 2
        assertEquals(2, mixed)
    }

    @Test
    fun mixedIsMoreAccurateThanSingleFormula() {
        // 纯中文短句若按 4 字符/token 会严重低估
        val text = "这是一段中文测试"
        val estimate = estimateTokens(text)
        // 8 个汉字 × 1.5 = 12
        assertEquals(12, estimate)
        assertTrue("中文不该被当成 4 字符 1 token（那会算成 2）", estimate > text.length / 4)
    }

    @Test
    fun alwaysRoundsUp() {
        // 任何小数都向上取整，不会出现 0 估非空串
        assertTrue(estimateTokens("x") >= 1)
        assertTrue(estimateTokens("中") >= 1)
        assertTrue(estimateTokens("a中b") >= 1)
    }

    @Test
    fun longerTextGrowsMonotonically() {
        var prev = 0
        for (n in 1..50) {
            val cur = estimateTokens("x".repeat(n))
            assertTrue("token 数应随长度单调不减: n=$n cur=$cur prev=$prev", cur >= prev)
            prev = cur
        }
    }

    @Test
    fun punctuationCountedAsOther() {
        // 。是 U+3002、，是 U+FF0C，都在 CJK 区（0x4E00-0x9FFF / 0x3040-0x30FF / 0xAC00-0xD7A3）
        // 之外，因此落 other 桶，按 4 字符 1 token 上取整
        assertEquals(1, estimateTokens("。。。"))      // 3 other → ceil(0.75) = 1
        assertEquals(1, estimateTokens("。。。。"))    // 4 other → ceil(1.0)  = 1
        assertEquals(2, estimateTokens("。。。。。。"))  // 6 other → ceil(1.5)  = 2
        assertEquals(2, estimateTokens("，，，，，"))  // 全角逗号同理
    }
}
