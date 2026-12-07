package com.meta.calculator

import android.os.Bundle
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import java.text.DateFormat
import java.util.Date
import java.util.UUID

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
    var historySearch by rememberSaveable { mutableStateOf("") }
    var showArchivedHistory by rememberSaveable { mutableStateOf(false) }
    var historyMessage by rememberSaveable { mutableStateOf("") }
    var showClearHistoryDialog by rememberSaveable { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("meta_calculator", 0) }
    var angleMode by rememberSaveable {
        mutableStateOf(prefs.getString("angle_mode", "DEGREES") ?: "DEGREES")
    }
    val angleUnit = if (angleMode == "DEGREES") AngleUnit.DEGREES else AngleUnit.RADIANS
    val history = remember {
        mutableStateListOf<HistoryEntry>().apply {
            addAll(HistoryStore.load(prefs))
        }
    }

    fun persistHistory() {
        HistoryStore.save(prefs, history)
    }

    val exportHistoryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val output = context.contentResolver.openOutputStream(uri)
                    ?: error("Не удалось создать файл")
                output.bufferedWriter(Charsets.UTF_8).use {
                    it.write(HistoryStore.exportJson(history.toList()))
                }
            }.onSuccess {
                historyMessage = "Резервная копия сохранена"
            }.onFailure { error ->
                historyMessage = "Ошибка экспорта: ${error.message ?: "не удалось сохранить файл"}"
            }
        }
    }

    val importHistoryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: error("Не удалось открыть файл")
                stream.use { HistoryStore.importJson(it) }
            }.onSuccess { imported ->
                val merged = HistoryStore.merge(history.toList(), imported)
                history.clear()
                history.addAll(merged)
                persistHistory()
                historyMessage = "Импортировано записей: ${imported.size}"
            }.onFailure { error ->
                historyMessage = "Ошибка импорта: ${error.message ?: "неверный файл"}"
            }
        }
    }
    val operators = setOf('+', '-', '×', '÷', '^')

    fun push(token: String) {
        if (expr.length + token.length > 512) return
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
            if (expr.isNotEmpty() && (expr.last() == ')' || expr.last().isLetter())) {
                if (expr.length + 3 > 512) return
                expr += "×0."
                display = expr
                return
            }
            if (expr.isEmpty() || expr.last() in operators || expr.last() == '(') {
                expr += "0."
                display = expr
                return
            }
            val currentNumber = expr.takeLastWhile { it.isDigit() || it == '.' }
            if (currentNumber.contains('.')) return
        }
        // не даём два оператора подряд (кроме минуса после оператора как "отрицательное число" — упрощаем и режем)
        if (expr.isNotEmpty() && expr.last() == '(' && token in listOf("+", "×", "÷", "^")) return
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
        if (expr.isNotEmpty() && token.firstOrNull()?.isDigit() == true &&
            (expr.last() == ')' || expr.last().isLetter())
        ) {
            if (expr.length + token.length + 1 > 512) return
            expr += "×"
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
        if (last.isLetter()) {
            var start = expr.lastIndex
            if (start < 0) return
            while (start > 0 && expr[start - 1].isLetter()) start--
            val minusIndex = start - 1
            val hasUnaryMinus = minusIndex >= 0 && expr[minusIndex] == '-' &&
                (minusIndex == 0 || expr[minusIndex - 1] in operators || expr[minusIndex - 1] == '(')
            expr = if (hasUnaryMinus) {
                expr.removeRange(minusIndex, minusIndex + 1)
            } else {
                val previous = expr.getOrNull(start - 1)
                val needsMultiply = previous != null &&
                    (previous.isDigit() || previous.isLetter() || previous == ')')
                expr.substring(0, start) + (if (needsMultiply) "×-" else "-") + expr.substring(start)
            }
            display = expr
            return
        }
        if (last == ')') {
            var start = -1
            var depth = 0
            for (i in expr.lastIndex downTo 0) {
                when (expr[i]) {
                    ')' -> depth++
                    '(' -> {
                        depth--
                        if (depth == 0) {
                            start = i
                            break
                        }
                    }
                }
            }
            while (start > 0 && expr[start - 1].isLetter()) start--
            val minusIndex = start - 1
            val hasUnaryMinus = minusIndex >= 0 && expr[minusIndex] == '-' &&
                (minusIndex == 0 || expr[minusIndex - 1] in operators || expr[minusIndex - 1] == '(')
            expr = if (hasUnaryMinus) {
                expr.removeRange(minusIndex, minusIndex + 1)
            } else {
                val previous = expr.getOrNull(start - 1)
                val needsMultiply = previous != null &&
                    (previous.isDigit() || previous.isLetter() || previous == ')')
                expr.substring(0, start) + (if (needsMultiply) "×-" else "-") + expr.substring(start)
            }
            display = expr
            return
        }
        var index = expr.length - 1
        while (index >= 0 && (expr[index].isDigit() || expr[index] == '.')) index--
        val numberStart = index + 1
        val hasUnaryMinus = index >= 0 && expr[index] == '-' &&
            (index == 0 || expr[index - 1] in operators || expr[index - 1] == '(')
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
        runCatching {
            runCatching { DecimalEngine.applyPercent(expr) }
                .getOrElse { MathEngine.applyPercent(expr, angleUnit) }
        }.onSuccess {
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
            val decimalResult = runCatching { DecimalEngine.eval(raw) }.getOrNull()
            val resultText = if (decimalResult != null) {
                DecimalEngine.format(decimalResult)
            } else {
                val scientificResult = MathEngine.eval(raw, angleUnit)
                if (!scientificResult.isFinite()) {
                    display = "Error"
                    return
                }
                stripTrailingZeros(scientificResult)
            }
            expr = resultText
            display = expr
            justEvaluated = true
            val entry = HistoryEntry(
                id = UUID.randomUUID().toString(),
                expression = raw,
                result = display,
                timestamp = System.currentTimeMillis()
            )
            history.add(0, entry)
            while (history.size > HistoryStore.MAX_ENTRIES) {
                val removable = history.indexOfLast { !it.pinned }
                if (removable < 0) break
                history.removeAt(removable)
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
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { showHistory = !showHistory }) {
                        Text(if (showHistory) "Скрыть историю" else "История: ${history.size}")
                    }
                    if (showHistory) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = historySearch,
                                onValueChange = { historySearch = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("Поиск по истории") }
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !showArchivedHistory,
                                    onClick = { showArchivedHistory = false },
                                    label = { Text("Активные") }
                                )
                                FilterChip(
                                    selected = showArchivedHistory,
                                    onClick = { showArchivedHistory = true },
                                    label = { Text("Архив") }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = {
                                    exportHistoryLauncher.launch("metacalculator-history.json")
                                }) { Text("Сохранить JSON") }
                                TextButton(onClick = {
                                    historyMessage = ""
                                    importHistoryLauncher.launch("application/json")
                                }) { Text("Импорт") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = {
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_SUBJECT, "MetaCalculator — история")
                                        putExtra(Intent.EXTRA_TEXT, HistoryStore.exportJson(history.toList()))
                                    }
                                    context.startActivity(Intent.createChooser(send, "Поделиться историей"))
                                }) { Text("Поделиться") }
                                TextButton(onClick = { showClearHistoryDialog = true }) {
                                    Text("Очистить")
                                }
                            }
                            if (historyMessage.isNotBlank()) {
                                Text(historyMessage, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val query = historySearch.trim().lowercase()
                            val visibleEntries = history
                                .filter { it.archived == showArchivedHistory }
                                .filter {
                                    query.isBlank() ||
                                        it.expression.lowercase().contains(query) ||
                                        it.result.lowercase().contains(query)
                                }
                                .sortedWith(compareByDescending<HistoryEntry> { it.pinned }
                                    .thenByDescending { it.timestamp })
                            if (visibleEntries.isEmpty()) {
                                Text("Записей не найдено", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            visibleEntries.forEach { item ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                DateFormat.getDateTimeInstance(
                                                    DateFormat.SHORT, DateFormat.SHORT
                                                ).format(Date(item.timestamp)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (item.pinned) {
                                                Text("Закреплено", style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        Text(item.expression, style = MaterialTheme.typography.bodyMedium)
                                        Text(item.result, style = MaterialTheme.typography.titleLarge)
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TextButton(onClick = {
                                                expr = item.expression
                                                display = item.expression
                                                justEvaluated = false
                                            }) { Text("Повторить") }
                                            TextButton(onClick = {
                                                val index = history.indexOfFirst { it.id == item.id }
                                                if (index >= 0) history[index] = item.copy(pinned = !item.pinned)
                                                persistHistory()
                                            }) { Text(if (item.pinned) "Открепить" else "Закрепить") }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TextButton(onClick = {
                                                val index = history.indexOfFirst { it.id == item.id }
                                                if (index >= 0) history[index] = item.copy(archived = !item.archived)
                                                persistHistory()
                                            }) { Text(if (item.archived) "Вернуть" else "В архив") }
                                            TextButton(onClick = {
                                                history.removeAll { it.id == item.id }
                                                persistHistory()
                                            }) { Text("Удалить") }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        history.filter { !it.archived }
                            .sortedWith(compareByDescending<HistoryEntry> { it.pinned }
                                .thenByDescending { it.timestamp })
                            .take(3)
                            .forEach { item ->
                                Text(
                                    "${item.expression} = ${item.result}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                    }
                }
            }
        }

        if (showClearHistoryDialog) {
            AlertDialog(
                onDismissRequest = { showClearHistoryDialog = false },
                title = { Text("Очистить историю?") },
                text = { Text("Будут удалены все расчёты, включая закреплённые и архивные записи.") },
                confirmButton = {
                    TextButton(onClick = {
                        history.clear()
                        persistHistory()
                        historyMessage = "История очищена"
                        showClearHistoryDialog = false
                    }) { Text("Удалить") }
                },
                dismissButton = {
                    TextButton(onClick = { showClearHistoryDialog = false }) { Text("Отмена") }
                }
            )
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

        UnitConverterPanel()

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


@Composable
private fun UnitConverterPanel() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf(UnitConverter.categories.first()) }
    var fromUnit by rememberSaveable { mutableStateOf(UnitConverter.units(UnitConverter.categories.first()).first()) }
    var toUnit by rememberSaveable { mutableStateOf(UnitConverter.units(UnitConverter.categories.first())[1]) }
    var input by rememberSaveable { mutableStateOf("1") }
    val availableUnits = UnitConverter.units(category)
    val result = remember(input, category, fromUnit, toUnit) {
        runCatching { UnitConverter.convert(input, category, fromUnit, toUnit) }
            .getOrElse { "—" }
    }

    OutlinedButton(
        onClick = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(if (expanded) "Скрыть конвертер" else "Конвертер единиц")
    }
    if (expanded) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConverterDropdown(
                    label = "Категория",
                    selected = category,
                    options = UnitConverter.categories,
                    onSelected = { selected ->
                        category = selected
                        val units = UnitConverter.units(selected)
                        fromUnit = units.first()
                        toUnit = units.getOrElse(1) { units.first() }
                    }
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { if (it.length <= 64) input = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Значение") }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        ConverterDropdown(
                            label = "Из",
                            selected = fromUnit,
                            options = availableUnits,
                            onSelected = { fromUnit = it }
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        ConverterDropdown(
                            label = "В",
                            selected = toUnit,
                            options = availableUnits,
                            onSelected = { toUnit = it }
                        )
                    }
                }
                Text("Результат", style = MaterialTheme.typography.labelMedium)
                Text(
                    text = "$result $toUnit",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Работает автономно, без подключения к интернету.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ConverterDropdown(
    label: String,
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Box {
            OutlinedButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Text(selected, maxLines = 1)
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onSelected(option)
                            menuExpanded = false
                        }
                    )
                }
            }
        }
    }
}
