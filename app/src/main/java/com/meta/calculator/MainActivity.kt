package com.meta.calculator

import android.os.Bundle
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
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
import kotlin.math.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MetaCalculatorApp() }
    }
}

@Composable
fun MetaCalculatorApp() {
    val context = LocalContext.current
    val settings = remember { context.getSharedPreferences("meta_calculator_settings", 0) }
    var themeMode by rememberSaveable {
        mutableStateOf(settings.getString("theme_mode", "light") ?: "light")
    }
    val darkTheme = when (themeMode) {
        "dark" -> true
        "system" -> isSystemInDarkTheme()
        else -> false
    }
    MaterialTheme(colorScheme = if (darkTheme) darkColorScheme() else lightColorScheme()) {
        CalculatorScreen(themeMode, onThemeModeChange = { selected ->
            themeMode = selected
            settings.edit().putString("theme_mode", selected).apply()
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(themeMode: String, onThemeModeChange: (String) -> Unit) {
    var expr by rememberSaveable { mutableStateOf("") }
    var display by rememberSaveable { mutableStateOf("0") }
    var justEvaluated by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateStatus by remember { mutableStateOf("Проверка обновлений доступна вручную") }
    var updateBusy by remember { mutableStateOf(false) }
    var scientificMode by rememberSaveable { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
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
    val operators = setOf('+', '-', '×', '÷', '^')

    fun push(token: String) {
        if (expr.length >= 512) return
        if (display == "Error") {
            expr = ""
            display = "0"
            justEvaluated = false
        }
        if (justEvaluated && (token == "." || token.firstOrNull()?.isDigit() == true || token.firstOrNull()?.isLetter() == true || token == "(")) {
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
        if (expr.isNotEmpty() && token in listOf("+", "-", "×", "÷", "^")) {
            val last = expr.last().toString()
            if (last in listOf("+", "-", "×", "÷", "^", ".")) {
                if (last == "." && token == "-") {
                    return
                }
                if (token == "-" && last in listOf("+", "×", "÷", "^")) {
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
        runCatching { ExpressionParser.applyPercent(expr) }
            .onSuccess {
                expr = it
                display = expr
            }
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
                    TextButton(onClick = { showHistory = !showHistory }) {
                        Text(if (showHistory) "Скрыть историю" else "История: ${history.size}")
                    }
                    if (showHistory) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            history.forEach { item ->
                                Text(item, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = {
                                history.clear()
                                persistHistory()
                            }) { Text("Очистить историю") }
                        }
                    } else {
                        history.take(3).forEach { item ->
                            Text(item, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        TextButton(onClick = { showSettings = !showSettings }) {
            Text(if (showSettings) "Скрыть настройки" else "Настройки")
        }
        if (showSettings) {
            Text("Оформление", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("light" to "Светлая", "dark" to "Тёмная", "system" to "Система").forEach { (key, title) ->
                    FilterChip(
                        selected = themeMode == key,
                        onClick = { onThemeModeChange(key) },
                        label = { Text(title) }
                    )
                }
            }
        }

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

        OutlinedButton(
            onClick = { scientificMode = !scientificMode },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (scientificMode) "Скрыть инженерные функции" else "Инженерный режим")
        }
        if (scientificMode) {
            val scientificRows = listOf(
                listOf("sin", "cos", "tan", "√"),
                listOf("ln", "log", "abs", "exp"),
                listOf("xʸ", "(", ")", "π"),
                listOf("e", "asin", "acos", "atan")
            )
            scientificRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { label ->
                        Button(
                            onClick = {
                                val token = when (label) {
                                    "sin" -> "sin("
                                    "cos" -> "cos("
                                    "tan" -> "tan("
                                    "√" -> "sqrt("
                                    "ln" -> "ln("
                                    "log" -> "log("
                                    "abs" -> "abs("
                                    "exp" -> "exp("
                                    "xʸ" -> "^"
                                    "π" -> "pi"
                                    "asin" -> "asin("
                                    "acos" -> "acos("
                                    "atan" -> "atan("
                                    else -> label
                                }
                                push(token)
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            contentPadding = PaddingValues(2.dp),
                            colors = ButtonDefaults.filledTonalButtonColors()
                        ) { Text(label) }
                    }
                }
            }
            Text(
                "Тригонометрические функции используют радианы",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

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
        require(parser.atEnd()) { "Unexpected character at position \${parser.position}" }
        return result
    }

    fun applyPercent(input: String): String {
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
            eval(source.substring(0, lastBinaryIndex)) * number / 100.0
        } else number / 100.0
        require(percent.isFinite()) { "Percent result is not finite" }
        return source.substring(0, signedStart) + stripTrailingZeros(percent)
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
                    startsPrimary() -> value * parseUnary()
                    else -> return value
                }
            }
        }

        private fun parseUnary(): Double {
            skipWhitespace()
            return when {
                consume('+') -> parseUnary()
                consume('-') -> -parseUnary()
                else -> parsePower()
            }
        }

        private fun parsePower(): Double {
            val base = parsePrimary()
            skipWhitespace()
            return if (consume('^')) base.pow(parseUnary()) else base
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
            return when (name) {
                "sin" -> sin(x)
                "cos" -> cos(x)
                "tan" -> tan(x)
                "asin" -> asin(x)
                "acos" -> acos(x)
                "atan" -> atan(x)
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
