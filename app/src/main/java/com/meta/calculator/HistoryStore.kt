package com.meta.calculator

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.Charset

data class HistoryEntry(
    val id: String,
    val expression: String,
    val result: String,
    val timestamp: Long,
    val pinned: Boolean = false,
    val archived: Boolean = false
)

/** Versioned, bounded history persistence and portable JSON backup. */
object HistoryStore {
    const val MAX_ENTRIES = 500
    private const val STORAGE_KEY = "history_v2"
    private const val LEGACY_KEY = "history"
    private const val MAX_IMPORT_BYTES = 1024 * 1024
    private const val MAX_EXPRESSION_LENGTH = 512
    private const val MAX_RESULT_LENGTH = 400

    fun load(prefs: SharedPreferences): List<HistoryEntry> {
        val current = prefs.getString(STORAGE_KEY, null)
        if (current != null && current.length <= MAX_IMPORT_BYTES) {
            val decoded = runCatching { decodeDocument(current) }.getOrNull()
            if (decoded != null) return decoded
        }

        val legacyText = prefs.getString(LEGACY_KEY, "[]") ?: "[]"
        if (legacyText.length > MAX_IMPORT_BYTES) return emptyList()
        val legacy = runCatching { JSONArray(legacyText) }.getOrNull() ?: return emptyList()
        val migrated = ArrayList<HistoryEntry>()
        val now = System.currentTimeMillis()
        for (i in 0 until minOf(legacy.length(), MAX_ENTRIES)) {
            val line = legacy.optString(i, "").take(700)
            if (line.isBlank()) continue
            val separator = line.lastIndexOf(" = ")
            val expression = if (separator >= 0) line.substring(0, separator) else line
            val result = if (separator >= 0) line.substring(separator + 3) else ""
            migrated.add(
                HistoryEntry(
                    id = "legacy-$now-$i",
                    expression = expression.take(MAX_EXPRESSION_LENGTH),
                    result = result.take(MAX_RESULT_LENGTH),
                    timestamp = now - i
                )
            )
        }
        if (migrated.isNotEmpty()) save(prefs, migrated)
        return migrated
    }

    fun save(prefs: SharedPreferences, entries: List<HistoryEntry>) {
        prefs.edit().putString(STORAGE_KEY, encode(entries)).apply()
    }

    fun exportJson(entries: List<HistoryEntry>): String = encode(entries)

    fun importJson(input: InputStream): List<HistoryEntry> {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= MAX_IMPORT_BYTES) { "Файл истории слишком большой" }
            output.write(buffer, 0, count)
        }
        val source = String(output.toByteArray(), Charset.forName("UTF-8"))
        return decodeDocument(source)
    }

    private fun decodeDocument(source: String): List<HistoryEntry> {
        require(source.length <= MAX_IMPORT_BYTES) { "Файл истории слишком большой" }
        val root = JSONObject(source)
        require(root.optInt("schemaVersion") == 1) { "Неподдерживаемая версия файла истории" }
        val rows = root.optJSONArray("entries") ?: error("В файле нет массива entries")
        return decodeEntries(rows)
    }

    fun merge(existing: List<HistoryEntry>, imported: List<HistoryEntry>): List<HistoryEntry> {
        val unique = LinkedHashMap<String, HistoryEntry>()
        (imported + existing).forEach { entry -> unique[entry.id] = entry }
        return unique.values
            .sortedWith(compareByDescending<HistoryEntry> { it.pinned }.thenByDescending { it.timestamp })
            .take(MAX_ENTRIES)
    }

    private fun encode(entries: List<HistoryEntry>): String {
        val rows = JSONArray()
        entries.take(MAX_ENTRIES).forEach { entry ->
            rows.put(JSONObject().apply {
                put("id", entry.id)
                put("expression", entry.expression)
                put("result", entry.result)
                put("timestamp", entry.timestamp)
                put("pinned", entry.pinned)
                put("archived", entry.archived)
            })
        }
        return JSONObject().put("schemaVersion", 1).put("entries", rows).toString()
    }

    private fun decodeEntries(rows: JSONArray): List<HistoryEntry> {
        val result = ArrayList<HistoryEntry>()
        val seenIds = HashSet<String>()
        for (i in 0 until minOf(rows.length(), MAX_ENTRIES)) {
            val row = rows.optJSONObject(i) ?: continue
            val id = row.optString("id", "")
            val expression = row.optString("expression", "")
            val value = row.optString("result", "")
            val timestamp = row.optLong("timestamp", 0L)
            if (id.isBlank() || id.length > 80 || !seenIds.add(id)) continue
            if (expression.isBlank() || expression.length > MAX_EXPRESSION_LENGTH) continue
            if (value.length > MAX_RESULT_LENGTH || timestamp <= 0L) continue
            result.add(
                HistoryEntry(
                    id = id,
                    expression = expression,
                    result = value,
                    timestamp = timestamp,
                    pinned = row.optBoolean("pinned", false),
                    archived = row.optBoolean("archived", false)
                )
            )
        }
        return result
    }
}
