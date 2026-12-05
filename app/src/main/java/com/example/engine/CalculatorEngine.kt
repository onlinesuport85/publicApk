package com.example.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class AngleUnit {
    DEG,
    RAD
}

sealed interface EvalResult {
    data class Success(val value: BigDecimal, val formatted: String) : EvalResult
    data class Error(val message: String) : EvalResult
    data object Empty : EvalResult
}

object CalculatorEngine {

    private val mathContext = MathContext(16, RoundingMode.HALF_UP)
    private val piDecimal = BigDecimal(PI.toString(), mathContext)
    private val eDecimal = BigDecimal(kotlin.math.E.toString(), mathContext)
    private val plainFormatter = DecimalFormat("#,##0.############", DecimalFormatSymbols(Locale.US))

    fun evaluate(
        expression: String,
        angleUnit: AngleUnit = AngleUnit.DEG,
        autoCloseParentheses: Boolean = false
    ): EvalResult {
        val cleaned = expression.trim()
        if (cleaned.isEmpty()) return EvalResult.Empty

        val normalized = if (autoCloseParentheses) {
            balanceParentheses(cleaned)
        } else {
            cleaned
        }

        return try {
            val tokens = tokenize(normalized)
            if (tokens.isEmpty()) return EvalResult.Empty
            val parser = Parser(tokens, angleUnit)
            val result = parser.parseExpression()
            if (parser.hasMore()) {
                return EvalResult.Error("Syntax error")
            }
            EvalResult.Success(result, formatNumber(result))
        } catch (e: CalcException) {
            EvalResult.Error(e.message ?: "Error")
        } catch (_: ArithmeticException) {
            EvalResult.Error("Math error")
        } catch (_: Exception) {
            EvalResult.Error("Syntax error")
        }
    }

    fun formatNumber(value: BigDecimal): String {
        val stripped = value.stripTrailingZeros()
        if (stripped.compareTo(BigDecimal.ZERO) == 0) return "0"

        val absVal = stripped.abs()
        val tooLarge = absVal >= BigDecimal("1E12")
        val tooSmall = absVal < BigDecimal("1E-9") && absVal > BigDecimal.ZERO

        if (tooLarge || tooSmall) {
            val sciFormatter = DecimalFormat("0.########E0", DecimalFormatSymbols(Locale.US))
            return sciFormatter.format(stripped)
        }

        val rounded = stripped.setScale(10, RoundingMode.HALF_UP).stripTrailingZeros()
        return plainFormatter.format(rounded)
    }

    fun formatRaw(value: BigDecimal): String {
        val stripped = value.stripTrailingZeros()
        return if (stripped.compareTo(BigDecimal.ZERO) == 0) "0" else stripped.toPlainString()
    }

    private fun balanceParentheses(input: String): String {
        var openCount = 0
        for (ch in input) {
            if (ch == '(') openCount++
            else if (ch == ')' && openCount > 0) openCount--
        }
        return if (openCount > 0) input + ")".repeat(openCount) else input
    }

    private sealed interface Token {
        data class Num(val value: BigDecimal) : Token
        data class Op(val symbol: Char) : Token
        data class Func(val name: String) : Token
        data object LParen : Token
        data object RParen : Token
        data object Percent : Token
        data object Factorial : Token
    }

    private fun tokenize(input: String): List<Token> {
        val rawTokens = mutableListOf<Token>()
        var i = 0
        val len = input.length

        while (i < len) {
            val c = input[i]
            when {
                c.isWhitespace() || c == ',' -> i++
                c.isDigit() || c == '.' -> {
                    val start = i
                    var dotCount = 0
                    while (i < len && (input[i].isDigit() || input[i] == '.')) {
                        if (input[i] == '.') dotCount++
                        if (dotCount > 1) throw CalcException("Invalid number")
                        i++
                    }
                    // Support scientific E notation like 1.5E-4
                    if (i < len && (input[i] == 'E' || input[i] == 'e')) {
                        val next = input.getOrNull(i + 1)
                        if (next != null && (next.isDigit() || next == '+' || next == '-')) {
                            i++
                            if (input[i] == '+' || input[i] == '-') i++
                            if (i >= len || !input[i].isDigit()) throw CalcException("Invalid exponent")
                            while (i < len && input[i].isDigit()) i++
                        }
                    }
                    val numStr = input.substring(start, i)
                    val bd = numStr.toBigDecimalOrNull() ?: throw CalcException("Invalid number")
                    rawTokens.add(Token.Num(bd))
                }
                c == 'π' -> {
                    rawTokens.add(Token.Num(piDecimal))
                    i++
                }
                c == 'e' -> {
                    rawTokens.add(Token.Num(eDecimal))
                    i++
                }
                c == '√' -> {
                    rawTokens.add(Token.Func("sqrt"))
                    i++
                }
                c.isLetter() -> {
                    val start = i
                    while (i < len && input[i].isLetter()) i++
                    val word = input.substring(start, i).lowercase(Locale.US)
                    when (word) {
                        "sin", "cos", "tan", "asin", "acos", "atan", "ln", "log", "sqrt" ->
                            rawTokens.add(Token.Func(word))
                        "pi" -> rawTokens.add(Token.Num(piDecimal))
                        else -> throw CalcException("Unknown function: $word")
                    }
                }
                c == '(' -> {
                    rawTokens.add(Token.LParen)
                    i++
                }
                c == ')' -> {
                    rawTokens.add(Token.RParen)
                    i++
                }
                c == '%' -> {
                    rawTokens.add(Token.Percent)
                    i++
                }
                c == '!' -> {
                    rawTokens.add(Token.Factorial)
                    i++
                }
                c == '+' -> {
                    rawTokens.add(Token.Op('+'))
                    i++
                }
                c == '-' || c == '−' -> {
                    rawTokens.add(Token.Op('-'))
                    i++
                }
                c == '*' || c == '×' -> {
                    rawTokens.add(Token.Op('*'))
                    i++
                }
                c == '/' || c == '÷' -> {
                    rawTokens.add(Token.Op('/'))
                    i++
                }
                c == '^' -> {
                    rawTokens.add(Token.Op('^'))
                    i++
                }
                else -> throw CalcException("Unexpected character: $c")
            }
        }

        // Insert implicit multiplication where mathematically standard
        val finalTokens = mutableListOf<Token>()
        for (token in rawTokens) {
            val prev = finalTokens.lastOrNull()
            if (prev != null && needsImplicitMultiply(prev, token)) {
                finalTokens.add(Token.Op('*'))
            }
            finalTokens.add(token)
        }
        return finalTokens
    }

    private fun needsImplicitMultiply(prev: Token, next: Token): Boolean {
        val prevEndsValue = prev is Token.Num || prev is Token.RParen || prev is Token.Percent || prev is Token.Factorial
        val nextStartsValue = next is Token.Num || next is Token.LParen || next is Token.Func
        return prevEndsValue && nextStartsValue
    }

    private class Parser(
        private val tokens: List<Token>,
        private val angleUnit: AngleUnit
    ) {
        private var pos = 0

        fun hasMore(): Boolean = pos < tokens.size

        private fun peek(): Token? = tokens.getOrNull(pos)

        private fun consume(): Token = tokens[pos++]

        fun parseExpression(): BigDecimal {
            var left = parseTerm()
            while (true) {
                val op = (peek() as? Token.Op)?.symbol
                if (op == '+' || op == '-') {
                    consume()
                    val rightTerm = parseTermWithPercentAwareness()
                    left = if (rightTerm.wasPercent) {
                        val delta = left.multiply(rightTerm.value, mathContext)
                        if (op == '+') left.add(delta, mathContext)
                        else left.subtract(delta, mathContext)
                    } else {
                        if (op == '+') left.add(rightTerm.value, mathContext)
                        else left.subtract(rightTerm.value, mathContext)
                    }
                } else {
                    break
                }
            }
            return left
        }

        private data class TermResult(val value: BigDecimal, val wasPercent: Boolean)

        private fun parseTermWithPercentAwareness(): TermResult {
            val startPos = pos
            val valResult = parseTerm()
            // Only apply additive percentage semantics if term was directly a single percentage like `10%`
            val endedWithPercent = pos > startPos && tokens.getOrNull(pos - 1) is Token.Percent &&
                tokens.subList(startPos, pos).none { it is Token.Op }
            return TermResult(valResult, endedWithPercent)
        }

        private fun parseTerm(): BigDecimal {
            var left = parsePower()
            while (true) {
                val op = (peek() as? Token.Op)?.symbol
                if (op == '*' || op == '/') {
                    consume()
                    val right = parsePower()
                    left = if (op == '*') {
                        left.multiply(right, mathContext)
                    } else {
                        if (right.compareTo(BigDecimal.ZERO) == 0) {
                            throw CalcException("Cannot divide by zero")
                        }
                        left.divide(right, mathContext)
                    }
                } else {
                    break
                }
            }
            return left
        }

        private fun parsePower(): BigDecimal {
            val base = parseUnary()
            val op = (peek() as? Token.Op)?.symbol
            return if (op == '^') {
                consume()
                val exponent = parsePower()
                computePower(base, exponent)
            } else {
                base
            }
        }

        private fun parseUnary(): BigDecimal {
            val op = (peek() as? Token.Op)?.symbol
            return when (op) {
                '+' -> {
                    consume()
                    parseUnary()
                }
                '-' -> {
                    consume()
                    parseUnary().negate()
                }
                else -> parsePostfix()
            }
        }

        private fun parsePostfix(): BigDecimal {
            var value = parsePrimary()
            while (true) {
                when (peek()) {
                    is Token.Percent -> {
                        consume()
                        value = value.divide(BigDecimal(100), mathContext)
                    }
                    is Token.Factorial -> {
                        consume()
                        value = computeFactorial(value)
                    }
                    else -> break
                }
            }
            return value
        }

        private fun parsePrimary(): BigDecimal {
            return when (val token = peek()) {
                is Token.Num -> {
                    consume()
                    token.value
                }
                is Token.LParen -> {
                    consume()
                    val inner = parseExpression()
                    if (peek() !is Token.RParen) throw CalcException("Missing closing )")
                    consume()
                    inner
                }
                is Token.Func -> {
                    consume()
                    val arg = if (peek() is Token.LParen) {
                        consume()
                        val expr = parseExpression()
                        if (peek() !is Token.RParen) throw CalcException("Missing closing )")
                        consume()
                        expr
                    } else {
                        parseUnary()
                    }
                    applyFunction(token.name, arg)
                }
                else -> throw CalcException("Incomplete expression")
            }
        }

        private fun applyFunction(name: String, arg: BigDecimal): BigDecimal {
            val d = arg.toDouble()
            val rad = if (angleUnit == AngleUnit.DEG) Math.toRadians(d) else d

            val resDouble = when (name) {
                "sin" -> {
                    val raw = sin(rad)
                    if (kotlin.math.abs(raw) < 1e-12) 0.0 else raw
                }
                "cos" -> {
                    val raw = cos(rad)
                    if (kotlin.math.abs(raw) < 1e-12) 0.0 else raw
                }
                "tan" -> {
                    val cosVal = cos(rad)
                    if (kotlin.math.abs(cosVal) < 1e-12) throw CalcException("Undefined (tan 90°)")
                    val raw = tan(rad)
                    if (kotlin.math.abs(raw) < 1e-12) 0.0 else raw
                }
                "asin" -> {
                    if (d < -1.0 || d > 1.0) throw CalcException("Domain error")
                    val r = asin(d)
                    if (angleUnit == AngleUnit.DEG) Math.toDegrees(r) else r
                }
                "acos" -> {
                    if (d < -1.0 || d > 1.0) throw CalcException("Domain error")
                    val r = acos(d)
                    if (angleUnit == AngleUnit.DEG) Math.toDegrees(r) else r
                }
                "atan" -> {
                    val r = atan(d)
                    if (angleUnit == AngleUnit.DEG) Math.toDegrees(r) else r
                }
                "ln" -> {
                    if (d <= 0.0) throw CalcException("Domain error")
                    ln(d)
                }
                "log" -> {
                    if (d <= 0.0) throw CalcException("Domain error")
                    log10(d)
                }
                "sqrt" -> {
                    if (d < 0.0) throw CalcException("Negative square root")
                    sqrt(d)
                }
                else -> throw CalcException("Unknown function")
            }

            if (resDouble.isNaN() || resDouble.isInfinite()) {
                throw CalcException("Overflow")
            }
            return BigDecimal(resDouble.toString(), mathContext)
        }

        private fun computePower(base: BigDecimal, exponent: BigDecimal): BigDecimal {
            val strippedExp = exponent.stripTrailingZeros()
            if (strippedExp.scale() <= 0) {
                val intExp = try {
                    strippedExp.intValueExact()
                } catch (_: ArithmeticException) {
                    null
                }
                if (intExp != null && intExp in -999..999) {
                    if (base.compareTo(BigDecimal.ZERO) == 0 && intExp < 0) {
                        throw CalcException("Cannot divide by zero")
                    }
                    return base.pow(intExp, mathContext)
                }
            }
            val result = base.toDouble().pow(exponent.toDouble())
            if (result.isNaN() || result.isInfinite()) {
                throw CalcException("Domain error")
            }
            return BigDecimal(result.toString(), mathContext)
        }

        private fun computeFactorial(value: BigDecimal): BigDecimal {
            val stripped = value.stripTrailingZeros()
            if (stripped.scale() > 0 || stripped < BigDecimal.ZERO) {
                throw CalcException("Factorial requires non-negative integer")
            }
            val n = try {
                stripped.intValueExact()
            } catch (_: ArithmeticException) {
                throw CalcException("Too large")
            }
            if (n > 170) throw CalcException("Overflow")
            var acc = BigDecimal.ONE
            for (k in 2..n) {
                acc = acc.multiply(BigDecimal(k), mathContext)
            }
            return acc
        }
    }

    private class CalcException(message: String) : RuntimeException(message)
}
