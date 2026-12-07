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
    var angleMode by rememberSaveable {
        mutableStateOf(prefs.getString("angle_mode", "DEGREES") ?: "DEGREES")
    }
    val angleUnit = if (angleMode == "DEGREES") AngleUnit.DEGREES else AngleUnit.RADIANS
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
        runCatching { MathEngine.applyPercent(expr, angleUnit) }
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
            val res = MathEngine.eval(raw, angleUnit)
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
            Text("Угловая мера", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = angleMode == "DEGREES",
                    onClick = {
                        angleMode = "DEGREES"
                        prefs.edit().putString("angle_mode", angleMode).apply()
                    },
                    label = { Text("DEG") }
                )
                FilterChip(
                    selected = angleMode == "RADIANS",
                    onClick = {
                        angleMode = "RADIANS"
                        prefs.edit().putString("angle_mode", angleMode).apply()
                    },
                    label = { Text("RAD") }
                )
            }
            Text(
                if (angleUnit == AngleUnit.DEGREES)
                    "Тригонометрия: градусы. Обратные функции возвращают градусы."
                else
                    "Тригонометрия: радианы. Обратные функции возвращают радианы.",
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

