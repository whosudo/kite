package com.example.myapp.agent

import com.example.myapp.agent.ApprovalPolicy
import com.example.myapp.agent.ExprEval
import com.example.myapp.agent.RiskLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 计算器表达式求值器与审批矩阵的 JVM 单元测试。
 *
 * ExprEval 是 33 个工具里唯一带算法复杂度的模块（优先级、右结合幂、函数表），
 * 而"算错一个数"在聊天界面里只会被当成模型胡说——必须在这里钉住。
 */
class CalculatorAndApprovalTest {

    private fun eval(expr: String): Double = ExprEval(expr).parse()

    private fun assertEval(expected: Double, expr: String) {
        assertEquals(expr, expected, eval(expr), 1e-9)
    }

    // ── 四则运算与优先级 ──────────────────────────────

    @Test
    fun basicArithmetic() {
        assertEval(3.0, "1+2")
        assertEval(7.0, "10-3")
        assertEval(12.0, "3*4")
        assertEval(2.5, "5/2")
        assertEval(1.0, "7%3")
    }

    @Test
    fun precedence_multiplicationBindsTighterThanAddition() {
        assertEval(7.0, "1+2*3")
        assertEval(9.0, "(1+2)*3")
        assertEval(1.0, "10-3*3")
    }

    @Test
    fun unaryMinus_andNestedParens() {
        assertEval(-5.0, "-5")
        assertEval(6.0, "-(2*-3)")
        assertEval(7.0, "3--4")          // 3 减负 4
        assertEval(12.0, "2*(3+(4-1))")   // 2*(3+3)
    }

    @Test
    fun power_isRightAssociative() {
        // 2^3^2 必须按 2^(3^2)=512 计算，而不是 (2^3)^2=64
        assertEval(512.0, "2^3^2")
        assertEval(8.0, "2^3")
    }

    @Test
    fun whitespaceIsIgnored() {
        assertEval(7.0, " 1 +   2 * 3 ")
        assertEval(9.0, "( 1 + 2 ) * 3")
    }

    // ── 常量与函数表 ──────────────────────────────────

    @Test
    fun constants() {
        assertEval(Math.PI, "pi")
        assertEval(Math.E, "e")
        assertEval(Math.PI * 2, "2*pi")
    }

    @Test
    fun functions() {
        assertEval(4.0, "sqrt(16)")
        assertEval(3.0, "abs(-3)")
        assertEval(2.0, "log(100)")
        assertEval(0.0, "ln(1)")
        assertEval(1.0, "exp(0)")
        assertEval(3.0, "floor(3.7)")
        assertEval(4.0, "ceil(3.2)")
        assertEval(4.0, "round(3.6)")
        assertEval(8.0, "pow(2,3)")
        assertEval(5.0, "max(3,5)")
        assertEval(2.0, "min(2,9)")
        assertEval(0.0, "sin(0)")
        assertEval(1.0, "cos(0)")
        assertEval(0.0, "tan(0)")
    }

    @Test
    fun functions_areCaseInsensitive() {
        assertEval(4.0, "SQRT(16)")
        assertEval(Math.PI, "PI")
    }

    @Test
    fun nestedFunctions() {
        assertEval(5.0, "sqrt(abs(-25))")
        assertEval(2.0, "max(1,min(2,3))")
    }

    // ── 错误处理：必须抛异常而不是返回错值 ──────────────

    @Test
    fun malformedExpressions_throw() {
        listOf(
            "1+",           // 不完整
            "(1+2",         // 缺少右括号
            "1+2)",         // 多余右括号
            "1++",          // 连续运算符
            "foo(1)",       // 未知函数
            "x",            // 未知标识符
            "1&2",          // 无效字符
            "",             // 空
            "  ",           // 只有空白
            "1 2"           // 多余字符
        ).forEach { expr ->
            try {
                eval(expr)
                throw AssertionError("应当抛异常: '$expr'")
            } catch (e: IllegalArgumentException) {
                // 期望的异常类型
            }
        }
    }

    @Test
    fun divisionByZero_yieldsInfinityRatherThanCrashing() {
        // 与 IEEE 754 一致：不抛异常，由上层决定怎么展示
        assertEval(Double.POSITIVE_INFINITY, "1/0")
    }

    // ── 审批矩阵（策略 × 风险）────────────────────────

    @Test
    fun approvalPolicy_autoAllNeverConfirms() {
        assertFalse(ApprovalPolicy.AUTO_ALL.requiresConfirmation(RiskLevel.READ))
        assertFalse(ApprovalPolicy.AUTO_ALL.requiresConfirmation(RiskLevel.DESTRUCTIVE))
    }

    @Test
    fun approvalPolicy_confirmDangerous_onlyWriteAndDestructive() {
        assertFalse(ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(RiskLevel.READ))
        assertFalse(ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(RiskLevel.LOW))
        assertTrue(ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(RiskLevel.WRITE))
        assertTrue(ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(RiskLevel.DESTRUCTIVE))
    }

    @Test
    fun approvalPolicy_confirmAll_onlySkipsRead() {
        assertFalse(ApprovalPolicy.CONFIRM_ALL.requiresConfirmation(RiskLevel.READ))
        assertTrue(ApprovalPolicy.CONFIRM_ALL.requiresConfirmation(RiskLevel.LOW))
        assertTrue(ApprovalPolicy.CONFIRM_ALL.requiresConfirmation(RiskLevel.WRITE))
        assertTrue(ApprovalPolicy.CONFIRM_ALL.requiresConfirmation(RiskLevel.DESTRUCTIVE))
    }

    @Test
    fun approvalPolicy_fromKey_defaultsToConfirmDangerous() {
        assertEquals(ApprovalPolicy.AUTO_ALL, ApprovalPolicy.fromKey("auto"))
        assertEquals(ApprovalPolicy.CONFIRM_ALL, ApprovalPolicy.fromKey("all"))
        // null / 空 / 无法识别的值都走"仅危险操作确认"这个默认策略
        assertEquals(ApprovalPolicy.CONFIRM_DANGEROUS, ApprovalPolicy.fromKey(null))
        assertEquals(ApprovalPolicy.CONFIRM_DANGEROUS, ApprovalPolicy.fromKey(""))
        assertEquals(ApprovalPolicy.CONFIRM_DANGEROUS, ApprovalPolicy.fromKey("nonsense"))
    }
}
