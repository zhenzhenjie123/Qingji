package com.example.qingji.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmountExpressionTest {
    @Test
    fun calculatorKeypadBuildsExpressionsAndHandlesTrailingOperators() {
        var expression = ""
        listOf("3", "5", ".", "5", "+", "1", "2", ".", "8", "*", "2").forEach {
            expression = appendCalculatorToken(expression, it)
        }
        assertEquals("35.5+12.8*2", expression)

        expression = appendCalculatorToken(expression, "-")
        assertEquals("35.5+12.8*2-", expression)
        expression = appendCalculatorToken(expression, "*")
        assertEquals("35.5+12.8*2*", expression)
        expression = appendCalculatorToken(expression, ".")
        assertEquals("35.5+12.8*2*0.", expression)
        assertEquals("35.5+12.8*2*0", backspaceInput(expression))
        assertEquals("35.5+12.8*2*0+", appendCalculatorToken(expression, "+"))
    }

    @Test
    fun calculatorKeypadKeepsNumbersNormalizedAndBounded() {
        var expression = ""
        listOf("0", "0", "5").forEach { expression = appendCalculatorToken(expression, it) }
        assertEquals("5", expression)

        listOf(".", "2", "3", "4").forEach { expression = appendCalculatorToken(expression, it) }
        assertEquals("5.23", expression)
        assertEquals("5.23", appendCalculatorToken(expression, "."))
        assertEquals("", appendCalculatorToken("", "+"))
        assertEquals("", appendCalculatorToken("", "*"))
        assertEquals("1234567", appendCalculatorToken("1234567", "8"))
        assertEquals("1234567.", appendCalculatorToken("1234567", "."))
        assertEquals("1234567.8", appendCalculatorToken("1234567.", "8"))
        assertEquals("1234567.89", appendCalculatorToken("1234567.8", "9"))
        assertEquals("1234567.89", appendCalculatorToken("1234567.89", "0"))

        // Operators are allowed to bring the expression up to 32 characters, never beyond it.
        var maxed = ""
        repeat(16) { maxed = appendCalculatorToken(maxed, "1"); maxed = appendCalculatorToken(maxed, "+") }
        assertEquals(MAX_AMOUNT_EXPRESSION_LENGTH, maxed.length)
        assertEquals(maxed, appendCalculatorToken(maxed, "9"))
    }

    @Test
    fun weightKeypadOnlyAcceptsPlainDecimals() {
        var text = ""
        listOf("6", "8", ".", "4", "0").forEach {
            text = appendDecimalToken(text, it, maxIntegerDigits = 3, maxDecimals = 2, maxLength = 8)
        }
        assertEquals("68.40", text)
        assertEquals("68.40", appendDecimalToken("68.40", "5", 3, 2, 8))
        assertEquals("0.", appendDecimalToken("", ".", 3, 2, 8))
        assertEquals("7", appendDecimalToken("0", "7", 3, 2, 8))
        assertEquals("300", appendDecimalToken(appendDecimalToken("30", "0", 3, 2, 8), "0", 3, 2, 8))
        assertEquals("300", appendDecimalToken("300", "0", 3, 2, 8))

        for (unsupported in listOf("+", "-", "*", "/", "=")) {
            assertEquals("68.40", appendDecimalToken("68.40", unsupported, 3, 2, 8))
        }
    }

    @Test
    fun evaluatorAppliesPrecedenceAndDecimalArithmetic() {
        assertEquals(FieldResult.Valid(1400L), parseAmountExpression("2+3*4"))
        assertEquals(FieldResult.Valid(200L), parseAmountExpression("10-3+2-8+1"))
        assertEquals(FieldResult.Valid(100L), parseAmountExpression("8/4/2"))
        assertEquals(FieldResult.Valid(1400L), parseAmountExpression("2+4×3"))
        assertEquals(FieldResult.Valid(1000L), parseAmountExpression("10÷2+2.5*2"))
        assertEquals(FieldResult.Valid(125L), parseAmountExpression("1.25"))
        assertEquals(FieldResult.Valid(4830L), parseAmountExpression("35.50+12.80"))
        assertEquals("35.5+12.8×2", prettyAmountExpression("35.5+12.8*2"))
    }

    @Test
    fun evaluatorRoundsOnlyFinalResultToFen() {
        assertEquals(FieldResult.Valid(333L), parseAmountExpression("10/3"))
        assertEquals(FieldResult.Valid(1000L), parseAmountExpression("10/3*3"))
        assertEquals(FieldResult.Valid(1L), parseAmountExpression("0.005"))
        assertEquals(FieldResult.Valid(1L), parseAmountExpression("0.01/3+0.01"))
        assertTrue(parseAmountExpression("0.01/10") is FieldResult.Invalid)
    }

    @Test
    fun evaluatorRejectsIncompleteZeroNegativeAndOverflowExpressions() {
        assertEquals("请输入金额", (parseAmountExpression("") as FieldResult.Invalid).message)
        assertEquals("请输入完整的算式", (parseAmountExpression("12+") as FieldResult.Invalid).message)
        assertEquals("请输入完整的算式", (parseAmountExpression("12*") as FieldResult.Invalid).message)
        assertEquals("不能除以 0", (parseAmountExpression("100/0") as FieldResult.Invalid).message)
        assertEquals("不能除以 0", (parseAmountExpression("1/0.0") as FieldResult.Invalid).message)
        assertEquals("金额计算结果必须大于 0", (parseAmountExpression("5-8") as FieldResult.Invalid).message)
        assertEquals("金额计算结果必须大于 0", (parseAmountExpression("0*100") as FieldResult.Invalid).message)

        assertEquals(FieldResult.Valid(MAX_AMOUNT_FEN), parseAmountExpression("9999999.99"))
        assertTrue(parseAmountExpression("10000000") is FieldResult.Invalid)
        assertTrue(parseAmountExpression("9999999.99+0.01") is FieldResult.Invalid)
        assertTrue(parseAmountExpression("2..3") is FieldResult.Invalid)
        assertTrue(parseAmountExpression("12.") is FieldResult.Invalid)
        assertTrue(parseAmountExpression("abc") is FieldResult.Invalid)
        assertTrue(parseAmountExpression("1+(2)") is FieldResult.Invalid)
    }

    @Test
    fun calculatorResultCanBeUsedAsTheBaseOfAnotherExpression() {
        var expression = ""
        listOf("1", "0", "0", "-", "2", "5").forEach {
            expression = appendCalculatorToken(expression, it)
        }
        val result = parseAmountExpression(expression)
        assertTrue(result is FieldResult.Valid)
        expression = "75+5"
        assertEquals(FieldResult.Valid(8000L), parseAmountExpression(expression))
        assertEquals(expression, appendCalculatorToken(expression, "="))
    }
}
