package com.meta.calculator

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class UpdateInfo(val versionName: String, val versionCode: Int, val apkUrl: String, val sha256: String)

object UpdateManager {
    private const val OWNER = "Andarer"
    private const val REPO = "meta-calculator"
    private const val API = "https://api.github.com/repos/$OWNER/$REPO"
    private const val MAX_APK_SIZE = 100L * 1024L * 1024L
    private val main = Handler(Looper.getMainLooper())

    fun check(context: Context, callback: (Result<UpdateInfo?>) -> Unit) {
        val app = context.applicationContext
        Thread {
            val result = runCatching {
                val pkg = app.packageName
                val debug = pkg.endsWith(".debug")
                val current = app.packageManager.getPackageInfo(pkg, 0).versionCode
                val release = if (debug) latestDebugRelease() else getJson("$API/releases/latest")
                val assets = release.optJSONArray("assets") ?: error("В релизе нет файлов")
                var manifestUrl: String? = null
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name") == "update.json") manifestUrl = a.getString("browser_download_url")
                }
                val manifest = getJson(manifestUrl ?: error("В релизе отсутствует update.json"))
                require(manifest.optString("channel") == if (debug) "debug" else "release") { "Неверный канал обновления" }
                require(manifest.optString("packageName") == pkg) { "Обновление предназначено для другого пакета" }
                val code = manifest.getInt("versionCode")
                if (code <= current) return@runCatching null
                val apk = manifest.getString("apkUrl")
                require(apk.startsWith("https://github.com/$OWNER/$REPO/releases/download/")) { "Недопустимый адрес APK" }
                val hash = manifest.getString("sha256").lowercase()
                require(hash.matches(Regex("[a-f0-9]{64}"))) { "Некорректная SHA-256" }
                UpdateInfo(manifest.getString("versionName"), code, apk, hash)
            }
            main.post { callback(result) }
        }.start()
    }

    fun install(context: Context, update: UpdateInfo, callback: (String) -> Unit) {
        val app = context.applicationContext
        if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")))
            callback("Разреши установку из этого источника в настройках и повтори действие.")
            return
        }
        Thread {
            val message = runCatching {
                val dir = File(app.cacheDir, "updates").apply { mkdirs() }
                val apk = File(dir, "update.apk")
                download(update.apkUrl, apk)
                require(hash(apk) == update.sha256) { "SHA-256 не совпала. Установка отменена." }
                val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", apk)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                app.startActivity(intent)
                "APK проверен. Передан системному установщику Android."
            }.getOrElse { "Ошибка обновления: ${it.message ?: "неизвестная ошибка"}" }
            main.post { callback(message) }
        }.start()
    }

    private fun latestDebugRelease(): JSONObject {
        val releases = JSONArray(read("$API/releases?per_page=30"))
        for (i in 0 until releases.length()) {
            val item = releases.getJSONObject(i)
            if (item.optBoolean("prerelease") && item.optString("tag_name").startsWith("debug-build-")) return item
        }
        error("Нет Debug-релиза с постоянной подписью")
    }

    private fun getJson(url: String) = JSONObject(read(url))

    private fun read(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 12000
            c.readTimeout = 20000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "MetaCalculator-Android")
            require(c.responseCode in 200..299) { "GitHub HTTP ${c.responseCode}" }
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun download(url: String, file: File) {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15000
            c.readTimeout = 30000
            c.setRequestProperty("User-Agent", "MetaCalculator-Android")
            require(c.responseCode in 200..299) { "APK HTTP ${c.responseCode}" }
            require(c.contentLength < 0 || c.contentLength.toLong() <= MAX_APK_SIZE) { "APK слишком большой" }
            c.inputStream.use { input ->
                file.outputStream().buffered().use { output ->
                    val b = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val n = input.read(b)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_APK_SIZE) { "APK превышает лимит размера" }
                        output.write(b, 0, n)
                    }
                }
            }
            require(file.length() > 0) { "Пустой APK" }
        } finally { c.disconnect() }
    }

    private fun hash(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val b = ByteArray(8192)
            while (true) {
                val n = input.read(b)
                if (n < 0) break
                md.update(b, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
