package com.example.qingji.data

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

const val MAX_AMOUNT_EXPRESSION_LENGTH = 32
const val MAX_AMOUNT_WHOLE_DIGITS = 7
const val MAX_AMOUNT_DECIMAL_DIGITS = 2

private val EXPRESSION_OPERATORS = setOf('+', '-', '*', '/')
private val CALCULATION = MathContext.DECIMAL128
private val MAX_AMOUNT_VALUE: BigDecimal = BigDecimal.valueOf(MAX_AMOUNT_FEN, 2)

/**
 * Appends one key from the in-app calculator.
 *
 * The expression uses ASCII operators internally (`+ - * /`) so it is easy to evaluate.
 * Invalid key sequences are ignored instead of producing an error state the user has to fix.
 */
fun appendCalculatorToken(current: String, token: String): String {
    if (token.length != 1 || current.length > MAX_AMOUNT_EXPRESSION_LENGTH) return current
    val char = token[0]
    if (char.isDigit() || char == '.') return appendExpressionNumber(current, char)
    if (char !in EXPRESSION_OPERATORS || current.isEmpty()) return current

    val last = current.last()
    if (last in EXPRESSION_OPERATORS) return current.dropLast(1) + char
    if (last == '.') return current.dropLast(1) + char
    if (current.length >= MAX_AMOUNT_EXPRESSION_LENGTH) return current
    return current + char
}

private fun appendExpressionNumber(current: String, char: Char): String {
    val operatorIndex = current.indexOfLast { it in EXPRESSION_OPERATORS }
    val numberStart = if (operatorIndex == -1) 0 else operatorIndex + 1
    val prefix = current.substring(0, numberStart)
    val number = current.substring(numberStart)
    val next = appendDecimalToken(
        current = number,
        token = char.toString(),
        maxIntegerDigits = MAX_AMOUNT_WHOLE_DIGITS,
        maxDecimals = MAX_AMOUNT_DECIMAL_DIGITS,
        maxLength = MAX_AMOUNT_EXPRESSION_LENGTH - prefix.length
    )
    return if (next == number) current else prefix + next
}

/** Appends digits or one decimal point for a plain positive decimal number. */
fun appendDecimalToken(
    current: String,
    token: String,
    maxIntegerDigits: Int,
    maxDecimals: Int = 2,
    maxLength: Int = 12
): String {
    if (token.length != 1) return current
    val char = token[0]
    if (!char.isDigit() && char != '.') return current

    if (char == '.') {
        if (current.contains('.')) return current
        val candidate = if (current.isEmpty()) "0." else "$current."
        return if (candidate.length <= maxLength) candidate else current
    }

    if (current.contains('.')) {
        val decimals = current.substringAfter('.').length
        if (decimals >= maxDecimals) return current
        val candidate = current + char
        return if (candidate.length <= maxLength) candidate else current
    }

    if (current.isEmpty()) {
        return if (1 <= maxLength) char.toString() else current
    }
    if (current == "0") return char.toString()
    if (current.length >= maxIntegerDigits) return current
    val candidate = current + char
    return if (candidate.length <= maxLength) candidate else current
}

fun backspaceInput(current: String): String = current.dropLast(1)

/** Turns the stored ASCII operators into the signs printed on the keypad. */
fun prettyAmountExpression(raw: String): String =
    raw.replace('*', '×').replace('/', '÷').replace('-', '−')

/**
 * Evaluates a positive expense expression with normal operator precedence.
 * Money is rounded to fen only at the end; intermediate division keeps DECIMAL128 precision.
 */
fun parseAmountExpression(raw: String): FieldResult<Long> {
    val input = normalizeExpression(raw)
    if (input.isEmpty()) return FieldResult.Invalid("请输入金额")
    if (input.length > MAX_AMOUNT_EXPRESSION_LENGTH ||
        !input.all { it.isDigit() || it == '.' || it in EXPRESSION_OPERATORS }
    ) {
        return FieldResult.Invalid("请输入正确的算式，支持 + − × ÷")
    }

    return try {
        val parser = AmountExpressionParser(input)
        val value = parser.parse()
        if (parser.remaining != 0) return FieldResult.Invalid("请输入正确的算式，支持 + − × ÷")
        if (value.signum() <= 0) return FieldResult.Invalid("金额计算结果必须大于 0")
        if (value > MAX_AMOUNT_VALUE) return FieldResult.Invalid("金额不能超过 9,999,999.99 元")
        val fen = value.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
        if (fen <= 0L) return FieldResult.Invalid("金额计算结果必须大于 0")
        FieldResult.Valid(fen)
    } catch (error: AmountExpressionException) {
        FieldResult.Invalid(error.message ?: "请输入正确的算式，支持 + − × ÷")
    } catch (error: ArithmeticException) {
        FieldResult.Invalid("金额超出可记录范围")
    }
}

private fun normalizeExpression(raw: String): String =
    raw.trim().replace('×', '*').replace('÷', '/').replace('−', '-')

private class AmountExpressionException(message: String) : Exception(message)

private class AmountExpressionParser(private val source: String) {
    private var index = 0
    val remaining: Int get() = source.length - index

    fun parse(): BigDecimal {
        var value = parseTerm()
        while (index < source.length && (source[index] == '+' || source[index] == '-')) {
            val operator = source[index++]
            val right = parseTerm()
            value = if (operator == '+') {
                value.add(right, CALCULATION)
            } else {
                value.subtract(right, CALCULATION)
            }
        }
        return value
    }

    private fun parseTerm(): BigDecimal {
        var value = parseNumber()
        while (index < source.length && (source[index] == '*' || source[index] == '/')) {
            val operator = source[index++]
            val right = parseNumber()
            value = if (operator == '*') {
                value.multiply(right, CALCULATION)
            } else {
                if (right.signum() == 0) throw AmountExpressionException("不能除以 0")
                value.divide(right, CALCULATION)
            }
        }
        return value
    }

    private fun parseNumber(): BigDecimal {
        val start = index
        var dots = 0
        while (index < source.length && (source[index].isDigit() || source[index] == '.')) {
            if (source[index] == '.') {
                dots++
                if (dots > 1) throw AmountExpressionException("请输入正确的算式，支持 + − × ÷")
            }
            index++
        }
        if (start == index) {
            throw AmountExpressionException(
                if (index >= source.length) "请输入完整的算式" else "请输入正确的算式，支持 + − × ÷"
            )
        }
        val number = source.substring(start, index)
        if (number == "." || number.endsWith(".")) throw AmountExpressionException("请输入完整的算式")
        return try {
            BigDecimal(number)
        } catch (error: NumberFormatException) {
            throw AmountExpressionException("请输入正确的算式，支持 + − × ÷")
        }
    }
}
