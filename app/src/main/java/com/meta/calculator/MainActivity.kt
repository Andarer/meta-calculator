package com.meta.calculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.math.BigDecimal

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CalculatorScreen() }
    }
}

@Composable
fun CalculatorScreen() {
    var expr by remember { mutableStateOf("") }
    var display by remember { mutableStateOf("0") }
    val history = remember { mutableStateListOf<String>() }
    val operators = setOf('+', '-', '×', '÷')

    fun push(token: String) {
        if (display == "Error") {
            expr = ""
            display = "0"
        }
        // аккуратно: не даём начать с оператора (кроме "-")
        if (expr.isEmpty() && token in listOf("+", "×", "÷")) return
        if (token == ".") {
            if (expr.isEmpty() || expr.last() in operators) {
                expr += "0."
                display = expr
                return
            }
            val currentNumber = expr.takeLastWhile { it.isDigit() || it == '.' }
            if (currentNumber.contains('.')) return
        }
        // не даём два оператора подряд (кроме минуса после оператора как "отрицательное число" — упрощаем и режем)
        if (expr.isNotEmpty() && token in listOf("+", "-", "×", "÷")) {
            val last = expr.last().toString()
            if (last in listOf("+", "-", "×", "÷", ".")) {
                if (last == "." && token == "-") {
                    return
                }
                if (token == "-" && last in listOf("+", "×", "÷")) {
                    expr += token
                } else {
                    expr = expr.dropLast(1) + token
                }
                display = expr
                return
            }
        }
        expr += token
        display = expr
    }

    fun toggleSign() {
        if (display == "Error") {
            expr = ""
            display = "0"
        }
        if (expr.isEmpty()) {
            expr = "-"
            display = expr
            return
        }
        val last = expr.last()
        if (last in operators || last == '.') {
            if (last in operators) {
                expr += "-"
                display = expr
            }
            return
        }
        var index = expr.length - 1
        while (index >= 0 && (expr[index].isDigit() || expr[index] == '.')) {
            index--
        }
        val numberStart = index + 1
        val hasUnaryMinus = index >= 0 &&
            expr[index] == '-' &&
            (index == 0 || expr[index - 1] in operators)
        expr = if (hasUnaryMinus) {
            expr.removeRange(index, index + 1)
        } else {
            expr.substring(0, numberStart) + "-" + expr.substring(numberStart)
        }
        display = expr
    }

    fun applyPercent() {
        if (display == "Error" || expr.isBlank()) return
        val last = expr.last()
        if (last in operators || last == '.') return
        var index = expr.length - 1
        while (index >= 0 && (expr[index].isDigit() || expr[index] == '.')) {
            index--
        }
        val numberStart = index + 1
        val hasUnaryMinus = index >= 0 &&
            expr[index] == '-' &&
            (index == 0 || expr[index - 1] in operators)
        val signedStart = if (hasUnaryMinus) index else numberStart
        val number = expr.substring(signedStart).toDoubleOrNull() ?: return
        val percent = stripTrailingZeros(number / 100)
        expr = expr.substring(0, signedStart) + percent
        display = expr
    }

    fun clearAll() {
        expr = ""
        display = "0"
    }

    fun backspace() {
        if (expr.isNotEmpty()) {
            expr = expr.dropLast(1)
            display = if (expr.isEmpty()) "0" else expr
        }
    }

    fun evaluate() {
        val raw = expr.trimEnd { it in operators || it == '.' }
        if (raw.isBlank()) return
        try {
            val res = ExpressionParser.eval(raw)
            if (!res.isFinite()) {
                display = "Error"
                return
            }
            expr = stripTrailingZeros(res)
            display = expr
            val entry = "$raw = $display"
            history.add(0, entry)
            if (history.size > 5) {
                history.removeLast()
            }
        } catch (_: Exception) {
            display = "Error"
        }
    }

    val buttons = listOf(
        listOf("C", "⌫", "±", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "%", "=")
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            tonalElevation = 2.dp,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = if (expr.isBlank()) " " else expr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = display,
                    style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
                if (history.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        history.take(3).forEach { item ->
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        buttons.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { label ->
                    val weight = when (label) {
                        "0" -> 2f
                        else -> 1f
                    }
                    val colors = when (label) {
                        "C", "⌫" -> ButtonDefaults.filledTonalButtonColors()
                        "+", "-", "×", "÷", "=" -> ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                        else -> ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            when (label) {
                                "C" -> clearAll()
                                "⌫" -> backspace()
                                "=" -> evaluate()
                                "±" -> toggleSign()
                                "%" -> applyPercent()
                                else -> push(label)
                            }
                        },
                        shape = MaterialTheme.shapes.large,
                        colors = colors,
                        modifier = Modifier.weight(weight).height(54.dp)
                    ) {
                        Text(label)
                    }
                }
            }
        }
    }
}

/**
 * Мини-парсер: + - × ÷ и десятичные числа.
 * Поддерживает приоритет операций: ×/÷ выше +/-
 */
object ExpressionParser {
    fun eval(input: String): Double {
        val parser = Parser(input)
        val result = parser.parseExpression()
        parser.skipWhitespace()
        require(parser.atEnd()) { "Unexpected character at position ${parser.position}" }
        return result
    }

    private class Parser(private val source: String) {
        var position: Int = 0
            private set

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
                    else -> return value
                }
            }
        }

        private fun parseUnary(): Double {
            skipWhitespace()
            return when {
                consume('+') -> parseUnary()
                consume('-') -> -parseUnary()
                else -> parsePrimary()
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
            return parseNumber()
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
            val number = source.substring(start, position).toDoubleOrNull()
            require(number != null && number.isFinite()) { "Invalid number" }
            return number
        }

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
    // аккуратно приводим 2.0 -> "2", 2.5000 -> "2.5"
    val s = x.toString()
    return if (s.contains('.')) s.trimEnd('0').trimEnd('.') else s
}
