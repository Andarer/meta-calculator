package com.meta.calculator

import android.os.Bundle
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
    var expr by rememberSaveable { mutableStateOf("") }
    var display by rememberSaveable { mutableStateOf("0") }
    var justEvaluated by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateStatus by remember { mutableStateOf("Проверка обновлений доступна вручную") }
    var updateBusy by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("meta_calculator", 0) }
    val history = remember {
        mutableStateListOf<String>().apply {
            runCatching {
                val saved = org.json.JSONArray(prefs.getString("history", "[]") ?: "[]")
                for (i in 0 until saved.length()) add(saved.getString(i))
            }
        }
    }

    fun persistHistory() {
        val saved = org.json.JSONArray()
        history.forEach { saved.put(it) }
        prefs.edit().putString("history", saved.toString()).apply()
    }
    val operators = setOf('+', '-', '×', '÷')

    fun push(token: String) {
        if (expr.length >= 512) return
        if (display == "Error") {
            expr = ""
            display = "0"
            justEvaluated = false
        }
        if (justEvaluated && (token == "." || token.firstOrNull()?.isDigit() == true)) {
            expr = ""
            display = "0"
        }
        justEvaluated = false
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
        justEvaluated = false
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
        if (last in operators) {
            val isUnaryMinus = last == '-' &&
                (expr.length == 1 || expr[expr.lastIndex - 1] in operators)
            if (isUnaryMinus) {
                expr = expr.dropLast(1)
                display = if (expr.isEmpty()) "0" else expr
            } else {
                expr += "-"
                display = expr
            }
            return
        }
        if (last == '.') return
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
        justEvaluated = false
        if (display == "Error" || expr.isBlank()) return
        if (expr.last() in operators || expr.last() == '.') return

        var index = expr.lastIndex
        while (index >= 0 && (expr[index].isDigit() || expr[index] == '.')) index--
        val numberStart = index + 1
        val unaryMinus = index >= 0 && expr[index] == '-' &&
            (index == 0 || expr[index - 1] in operators)
        val signedStart = if (unaryMinus) index else numberStart
        val number = expr.substring(signedStart).toDoubleOrNull() ?: return

        var depth = 0
        var lastBinaryIndex = -1
        var lastBinaryOperator: Char? = null
        for (i in 0 until signedStart) {
            when (expr[i]) {
                '(' -> depth++
                ')' -> depth--
                '+', '-', '×', '÷' -> {
                    val unary = i == 0 || expr[i - 1] in operators || expr[i - 1] == '('
                    if (depth == 0 && !unary) {
                        lastBinaryIndex = i
                        lastBinaryOperator = expr[i]
                    }
                }
            }
        }
        val value = if (lastBinaryOperator == '+' || lastBinaryOperator == '-') {
            val base = ExpressionParser.eval(expr.substring(0, lastBinaryIndex))
            base * number / 100.0
        } else {
            number / 100.0
        }
        if (!value.isFinite()) return
        expr = expr.substring(0, signedStart) + stripTrailingZeros(value)
        display = expr
    }

    fun clearAll() {
        justEvaluated = false
        expr = ""
        display = "0"
    }

    fun backspace() {
        justEvaluated = false
        if (expr.isNotEmpty()) {
            expr = expr.dropLast(1)
            display = if (expr.isEmpty()) "0" else expr
        }
    }

    fun evaluate() {
        val raw = expr.trim()
        if (raw.isBlank()) return
        try {
            val res = ExpressionParser.eval(raw)
            if (!res.isFinite()) {
                display = "Error"
                return
            }
            expr = stripTrailingZeros(res)
            display = expr
            justEvaluated = true
            val entry = "$raw = $display"
            history.add(0, entry)
            if (history.size > 50) {
                history.removeLast()
            }
            persistHistory()
        } catch (_: Exception) {
            justEvaluated = false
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
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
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

        OutlinedButton(
            onClick = {
                val pending = updateInfo
                if (pending != null) {
                    updateBusy = true
                    UpdateManager.install(context, pending) { message ->
                        updateStatus = message
                        updateBusy = false
                    }
                } else {
                    updateBusy = true
                    updateStatus = "Проверяю GitHub Releases…"
                    UpdateManager.check(context) { result ->
                        updateBusy = false
                        result.fold(
                            onSuccess = { info ->
                                updateInfo = info
                                updateStatus = if (info == null) "Установлена последняя версия"
                                    else "Доступна версия ${info.versionName}"
                            },
                            onFailure = { error ->
                                updateStatus = "Проверка не удалась: ${error.message ?: "ошибка сети"}"
                            }
                        )
                    }
                }
            },
            enabled = !updateBusy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (updateInfo == null) "Проверить обновления" else "Установить ${updateInfo?.versionName}")
        }
        Text(updateStatus, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)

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
        require(input.length <= 512) { "Expression is too long" }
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
    if (!x.isFinite()) return "Error"
    return BigDecimal.valueOf(x).stripTrailingZeros().toPlainString()
}
