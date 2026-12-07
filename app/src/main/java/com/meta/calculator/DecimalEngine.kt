package com.meta.calculator

import java.math.BigDecimal
import java.math.MathContext

/**
 * Decimal arithmetic for everyday calculations.
 * Addition, subtraction and multiplication are exact. Division uses
 * DECIMAL128 (34 significant digits) for repeating decimal expansions.
 */
object DecimalEngine {
    const val MAX_INPUT_LENGTH = 512
    private const val MAX_PRECISION = 4096
    private const val MAX_ABS_SCALE = 4096
    private val DIVISION_CONTEXT = MathContext.DECIMAL128

    fun eval(input: String): BigDecimal {
        require(input.isNotBlank() && input.length <= MAX_INPUT_LENGTH) {
            "Expression is empty or too long"
        }
        val parser = Parser(input)
        val result = parser.parseExpression()
        parser.skipWhitespace()
        require(parser.atEnd()) { "Unsupported decimal expression at position ${parser.position}" }
        return checked(result)
    }

    fun applyPercent(input: String): String {
        require(input.isNotBlank() && input.length <= MAX_INPUT_LENGTH) { "Invalid expression" }
        val source = input.trim()
        val atomStart = findLastAtomStart(source)
        val operand = eval(source.substring(atomStart))
        var depth = 0
        var operatorIndex = -1
        var operator: Char? = null
        for (i in 0 until atomStart) {
            when (source[i]) {
                '(' -> depth++
                ')' -> depth--
                '+', '-' -> {
                    val unary = i == 0 || source[i - 1] in setOf('+', '-', '×', '÷', '*', '/', '(')
                    if (depth == 0 && !unary) {
                        operatorIndex = i
                        operator = source[i]
                    }
                }
            }
        }
        val percent = if (operator == '+' || operator == '-') {
            val base = eval(source.substring(0, operatorIndex))
            checked(base.multiply(operand).divide(BigDecimal("100"), DIVISION_CONTEXT))
        } else checked(operand.divide(BigDecimal("100"), DIVISION_CONTEXT))
        return source.substring(0, atomStart) + format(percent)
    }

    fun format(value: BigDecimal): String {
        val normalized = value.stripTrailingZeros()
        val output = if (normalized.scale() < 0) normalized.setScale(0).toPlainString()
            else normalized.toPlainString()
        require(output.length <= 4096) { "Result is too large to display" }
        return if (output == "-0") "0" else output
    }

    private fun findLastAtomStart(source: String): Int {
        var end = source.lastIndex
        while (end >= 0 && source[end].isWhitespace()) end--
        require(end >= 0) { "Number expected" }
        var start = if (source[end] == ')') {
            var depth = 0
            var found = -1
            for (i in end downTo 0) {
                when (source[i]) {
                    ')' -> depth++
                    '(' -> {
                        depth--
                        if (depth == 0) {
                            found = i
                            break
                        }
                    }
                }
            }
            require(found >= 0) { "Unbalanced parentheses" }
            found
        } else {
            var i = end
            while (i >= 0 && (source[i].isDigit() || source[i] == '.')) i--
            i + 1
        }
        require(start <= end) { "Number expected" }
        if (start > 0 && source[start - 1] == '-') {
            val beforeMinus = start - 2
            if (beforeMinus < 0 || source[beforeMinus] in setOf('+', '-', '×', '÷', '*', '/', '(')) {
                start--
            }
        }
        return start
    }

    private fun checked(value: BigDecimal): BigDecimal {
        require(value.precision() <= MAX_PRECISION) { "Decimal precision limit exceeded" }
        require(kotlin.math.abs(value.scale()) <= MAX_ABS_SCALE) { "Decimal scale limit exceeded" }
        return value
    }

    private class Parser(private val source: String) {
        var position = 0
            private set
        private var depth = 0

        fun atEnd() = position >= source.length
        fun skipWhitespace() {
            while (!atEnd() && source[position].isWhitespace()) position++
        }

        fun parseExpression(): BigDecimal {
            var value = parseTerm()
            while (true) {
                skipWhitespace()
                value = when {
                    consume('+') -> checked(value.add(parseTerm()))
                    consume('-') -> checked(value.subtract(parseTerm()))
                    else -> return value
                }
            }
        }

        private fun parseTerm(): BigDecimal {
            var value = parseUnary()
            while (true) {
                skipWhitespace()
                value = when {
                    consume('×') || consume('*') -> checked(value.multiply(parseUnary()))
                    consume('÷') || consume('/') -> checked(value.divide(parseUnary(), DIVISION_CONTEXT))
                    startsParenthesis() -> checked(value.multiply(parseUnary()))
                    else -> return value
                }
            }
        }

        private fun parseUnary(): BigDecimal {
            skipWhitespace()
            var negative = false
            while (true) {
                when {
                    consume('+') -> Unit
                    consume('-') -> negative = !negative
                    else -> break
                }
                skipWhitespace()
            }
            val value = parsePrimary()
            return if (negative) checked(value.negate()) else value
        }

        private fun parsePrimary(): BigDecimal {
            skipWhitespace()
            if (consume('(')) {
                depth++
                require(depth <= 64) { "Expression nesting is too deep" }
                try {
                    val value = parseExpression()
                    skipWhitespace()
                    require(consume(')')) { "Missing closing parenthesis" }
                    return value
                } finally {
                    depth--
                }
            }
            return parseNumber()
        }

        private fun parseNumber(): BigDecimal {
            skipWhitespace()
            val start = position
            var digits = 0
            while (!atEnd() && source[position].isDigit()) {
                position++
                digits++
            }
            if (!atEnd() && source[position] == '.') {
                position++
                while (!atEnd() && source[position].isDigit()) {
                    position++
                    digits++
                }
            }
            require(digits > 0) { "Number expected at position $start" }
            return checked(BigDecimal(source.substring(start, position)))
        }

        private fun startsParenthesis() = !atEnd() && source[position] == '('
        private fun consume(char: Char): Boolean {
            if (!atEnd() && source[position] == char) {
                position++
                return true
            }
            return false
        }
    }
}
