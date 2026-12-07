package com.meta.calculator

import java.math.BigDecimal
import kotlin.math.*

/** Angle convention used by trigonometric functions. */
enum class AngleUnit {
    DEGREES,
    RADIANS;

    fun toRadians(value: Double): Double =
        if (this == DEGREES) Math.toRadians(value) else value

    fun fromRadians(value: Double): Double =
        if (this == DEGREES) Math.toDegrees(value) else value
}

/**
 * Standalone mathematical engine. It has no Android or Compose dependencies,
 * so it can be tested on the JVM and reused by other Meta applications.
 */
object MathEngine {
    fun eval(input: String, angleUnit: AngleUnit = AngleUnit.RADIANS): Double {
        require(input.length <= 512) { "Expression is too long" }
        val parser = Parser(input, angleUnit)
        val result = parser.parseExpression()
        parser.skipWhitespace()
        require(parser.atEnd()) { "Unexpected character at position ${parser.position}" }
        return result
    }

    fun applyPercent(input: String, angleUnit: AngleUnit = AngleUnit.RADIANS): String {
        require(input.isNotBlank() && input.length <= 512) { "Invalid expression" }
        val source = input.trim()
        require(source.last() !in setOf('+', '-', '×', '÷', '^', '.')) { "Incomplete expression" }
        var index = source.lastIndex
        while (index >= 0 && (source[index].isDigit() || source[index] == '.')) index--
        val numberStart = index + 1
        val unaryMinus = index >= 0 && source[index] == '-' &&
            (index == 0 || source[index - 1] in setOf('+', '-', '×', '÷', '^', '('))
        val signedStart = if (unaryMinus) index else numberStart
        val number = source.substring(signedStart).toDoubleOrNull()
            ?: throw IllegalArgumentException("Number expected")

        var depth = 0
        var lastBinaryIndex = -1
        var lastBinaryOperator: Char? = null
        for (i in 0 until signedStart) {
            when (source[i]) {
                '(' -> depth++
                ')' -> depth--
                '+', '-', '×', '÷' -> {
                    val unary = i == 0 || source[i - 1] in setOf('+', '-', '×', '÷', '^', '(')
                    if (depth == 0 && !unary) {
                        lastBinaryIndex = i
                        lastBinaryOperator = source[i]
                    }
                }
            }
        }
        val percent = if (lastBinaryOperator == '+' || lastBinaryOperator == '-') {
            eval(source.substring(0, lastBinaryIndex), angleUnit) * number / 100.0
        } else number / 100.0
        require(percent.isFinite()) { "Percent result is not finite" }
        return source.substring(0, signedStart) + stripTrailingZeros(percent)
    }

    private class Parser(
        private val source: String,
        private val angleUnit: AngleUnit
    ) {
        var position: Int = 0
            private set
        private var recursionDepth = 0

        private fun enterDepth() {
            recursionDepth++
            require(recursionDepth <= 64) { "Expression nesting is too deep" }
        }

        private fun leaveDepth() {
            recursionDepth--
        }

        fun atEnd() = position >= source.length
        fun skipWhitespace() {
            while (!atEnd() && source[position].isWhitespace()) position++
        }

        fun parseExpression(): Double {
            var value = parseTerm()
            while (true) {
                skipWhitespace()
                value = when {
                    consume('+') -> value + parseTerm()
                    consume('-') -> value - parseTerm()
                    else -> return value
                }
            }
        }

        private fun parseTerm(): Double {
            var value = parseUnary()
            while (true) {
                skipWhitespace()
                value = when {
                    consume('×') || consume('*') -> value * parseUnary()
                    consume('÷') || consume('/') -> value / parseUnary()
                    startsPrimary() -> value * parseUnary()
                    else -> return value
                }
            }
        }

        private fun parseUnary(): Double {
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
            val value = parsePower()
            return if (negative) -value else value
        }

        private fun parsePower(): Double {
            enterDepth()
            try {
                val base = parsePrimary()
                skipWhitespace()
                return if (consume('^')) base.pow(parseUnary()) else base
            } finally {
                leaveDepth()
            }
        }

        private fun parsePrimary(): Double {
            skipWhitespace()
            if (consume('(')) {
                val value = parseExpression()
                skipWhitespace()
                require(consume(')')) { "Missing closing parenthesis" }
                return value
            }
            if (!atEnd() && source[position].isLetter()) return parseIdentifier()
            return parseNumber()
        }

        private fun parseIdentifier(): Double {
            val start = position
            while (!atEnd() && source[position].isLetter()) position++
            val name = source.substring(start, position).lowercase()
            if (name == "pi") return Math.PI
            if (name == "e") return Math.E
            skipWhitespace()
            require(consume('(')) { "Function argument expected" }
            val x = parseExpression()
            skipWhitespace()
            require(consume(')')) { "Missing closing parenthesis" }
            val radians = angleUnit.toRadians(x)
            return when (name) {
                "sin" -> sin(radians)
                "cos" -> cos(radians)
                "tan" -> tan(radians)
                "asin" -> angleUnit.fromRadians(asin(x))
                "acos" -> angleUnit.fromRadians(acos(x))
                "atan" -> angleUnit.fromRadians(atan(x))
                "sqrt" -> sqrt(x)
                "ln" -> ln(x)
                "log" -> log10(x)
                "abs" -> abs(x)
                "exp" -> exp(x)
                else -> throw IllegalArgumentException("Unknown function: $name")
            }
        }

        private fun parseNumber(): Double {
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
            val value = source.substring(start, position).toDoubleOrNull()
            require(value != null && value.isFinite()) { "Invalid number" }
            return value
        }

        private fun startsPrimary(): Boolean =
            !atEnd() && (source[position] == '(' || source[position].isLetter())

        private fun consume(char: Char): Boolean {
            if (!atEnd() && source[position] == char) {
                position++
                return true
            }
            return false
        }
    }
}

fun stripTrailingZeros(x: Double): String {
    if (!x.isFinite()) return "Error"
    return BigDecimal.valueOf(x).stripTrailingZeros().toPlainString()
}
