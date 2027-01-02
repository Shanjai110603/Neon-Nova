package org.nextgen.launcher.features.search

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Recursive-descent calculator: + - * / ^, brackets, sqrt(), percentages ("15% of 300", "200 + 10%")
 * and modulo ("10 % 3").
 */
internal object Calculator {

    private val MC = MathContext.DECIMAL128
    private const val MAX_LENGTH = 200
    private const val MAX_DEPTH = 50

    sealed class Result {
        data class Value(val text: String) : Result()
        object DivisionByZero : Result()
    }

    private class SyntaxError : Exception()
    private class DivideByZero : Exception()

    /** Returns null when [input] is not a calculation. */
    fun evaluate(input: String): Result? {
        val text = input.lowercase().replace('×', '*').replace('÷', '/').replace('−', '-').replace(",", "")
        if (text.length > MAX_LENGTH || text.none(Char::isDigit)) return null
        if (text.trim().toBigDecimalOrNull() != null) return null // a plain number is not a calculation
        return try {
            Result.Value(format(Parser(text).parse()))
        } catch (_: SyntaxError) {
            null
        } catch (_: DivideByZero) {
            Result.DivisionByZero
        } catch (_: ArithmeticException) {
            null
        }
    }

    private fun format(value: BigDecimal): String {
        val rounded = value.round(MathContext(15, RoundingMode.HALF_UP)).stripTrailingZeros()
        if (rounded.signum() == 0) return "0"
        // Exact integers keep all their digits; anything extremely large or small uses scientific notation.
        if (value.stripTrailingZeros().scale() <= 0 && value.precision() - value.scale() <= 30) {
            return value.setScale(0, RoundingMode.UNNECESSARY).toPlainString()
        }
        val exponent = rounded.precision() - rounded.scale()
        return if (exponent in -9..21) rounded.toPlainString() else rounded.toString()
    }

    private class Parser(private val s: String) {
        private var i = 0
        private var depth = 0

        /** A value and whether it was written as a bare percentage, as in "200 + 10%". */
        private inner class Term(val value: BigDecimal, val isPercent: Boolean = false)

        fun parse(): BigDecimal {
            val result = sum()
            if (peek() != null) throw SyntaxError()
            return result
        }

        private fun peek(): Char? {
            while (i < s.length && s[i].isWhitespace()) i++
            return s.getOrNull(i)
        }

        private fun accept(token: String): Boolean {
            peek()
            if (!s.startsWith(token, i)) return false
            i += token.length
            return true
        }

        private fun sum(): BigDecimal {
            if (++depth > MAX_DEPTH) throw SyntaxError()
            var left = product().value
            while (true) {
                val sign = when {
                    accept("+") -> BigDecimal.ONE
                    accept("-") -> BigDecimal.ONE.negate()
                    else -> break
                }
                val term = product()
                val amount = if (term.isPercent) left.multiply(term.value, MC) else term.value
                left = left.add(amount.multiply(sign), MC)
            }
            depth--
            return left
        }

        private fun product(): Term {
            var left = unary()
            while (true) {
                left = when {
                    accept("*") || accept("of") -> Term(left.value.multiply(unary().value, MC))
                    accept("/") -> Term(left.value.divide(nonZero(unary().value), MC))
                    else -> return left
                }
            }
        }

        private fun unary(): Term {
            if (++depth > MAX_DEPTH) throw SyntaxError()
            val result = when {
                accept("-") -> unary().let { Term(it.value.negate(), it.isPercent) }
                accept("+") -> unary()
                else -> percentage()
            }
            depth--
            return result
        }

        private fun percentage(): Term {
            val value = power()
            if (!accept("%")) return Term(value)
            val next = peek()
            return if (next != null && (next.isDigit() || next == '(')) {
                Term(value.remainder(nonZero(power()), MC))
            } else {
                Term(value.divide(BigDecimal(100), MC), isPercent = true)
            }
        }

        private fun power(): BigDecimal {
            val base = atom()
            if (!accept("^")) return base
            val exponent = unary().value
            val whole = try { exponent.intValueExact() } catch (_: ArithmeticException) { null }
            if (whole != null && whole in -999..999) {
                if (whole < 0) nonZero(base)
                return if (whole >= 0) base.pow(whole, MC) else BigDecimal.ONE.divide(base.pow(-whole, MC), MC)
            }
            return fromDouble(Math.pow(base.toDouble(), exponent.toDouble()))
        }

        private fun atom(): BigDecimal {
            if (accept("sqrt")) {
                if (!accept("(")) throw SyntaxError()
                return sqrt(closeBracket())
            }
            if (accept("(")) return closeBracket()
            peek()
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            return s.substring(start, i).toBigDecimalOrNull() ?: throw SyntaxError()
        }

        private fun closeBracket(): BigDecimal = sum().also { if (!accept(")")) throw SyntaxError() }

        private fun sqrt(value: BigDecimal): BigDecimal {
            if (value.signum() < 0) throw SyntaxError()
            if (value.signum() == 0) return BigDecimal.ZERO
            var x = fromDouble(Math.sqrt(value.toDouble()))
            if (x.signum() == 0) return x
            // Two Newton steps take the double estimate to full precision.
            repeat(2) { x = x.add(value.divide(x, MC), MC).divide(BigDecimal(2), MC) }
            return x
        }

        private fun nonZero(value: BigDecimal) = if (value.signum() == 0) throw DivideByZero() else value

        private fun fromDouble(value: Double): BigDecimal =
            if (value.isFinite()) BigDecimal(value, MC) else throw SyntaxError()
    }
}
