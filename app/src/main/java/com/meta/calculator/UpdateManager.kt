package com.meta.calculator

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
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
    private const val MAX_JSON_SIZE = 2L * 1024L * 1024L
    private val main = Handler(Looper.getMainLooper())

    fun check(context: Context, callback: (Result<UpdateInfo?>) -> Unit) {
        val app = context.applicationContext
        Thread {
            val result = runCatching {
                val packageName = app.packageName
                val debug = packageName.endsWith(".debug")
                val packageInfo = app.packageManager.getPackageInfo(packageName, 0)
                val currentVersion = PackageInfoCompat.getLongVersionCode(packageInfo)
                    .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                val release = if (debug) latestUsableDebugRelease() else getJson("$API/releases/latest")
                val manifestUrl = findAssetUrl(release, "update.json")
                    ?: error("В релизе отсутствует update.json")
                require(isReleaseAssetUrl(manifestUrl)) { "Недопустимый адрес манифеста" }
                val manifest = getJson(manifestUrl)
                require(manifest.optInt("schemaVersion") == 1) { "Неподдерживаемая версия манифеста" }
                require(manifest.optString("channel") == if (debug) "debug" else "release") { "Неверный канал" }
                require(manifest.optString("packageName") == packageName) { "Обновление предназначено для другого пакета" }
                val code = manifest.getInt("versionCode")
                if (code <= currentVersion) return@runCatching null
                val apkUrl = manifest.getString("apkUrl")
                val expectedTag = release.optString("tag_name")
                val expectedPrefix = "https://github.com/$OWNER/$REPO/releases/download/$expectedTag/"
                require(apkUrl.startsWith(expectedPrefix) && isReleaseAssetUrl(apkUrl)) {
                    "APK не соответствует выбранному релизу"
                }
                val hash = manifest.getString("sha256").lowercase()
                require(hash.matches(Regex("[a-f0-9]{64}"))) { "Некорректная SHA-256" }
                UpdateInfo(manifest.getString("versionName"), code, apkUrl, hash)
            }
            main.post { callback(result) }
        }.start()
    }

    fun install(context: Context, update: UpdateInfo, callback: (String) -> Unit) {
        val app = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !app.packageManager.canRequestPackageInstalls()) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${app.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            callback("Разреши установку из этого источника в настройках, затем повтори установку.")
            return
        }
        Thread {
            val message = runCatching {
                val dir = File(app.cacheDir, "updates").apply { mkdirs() }
                val part = File(dir, "update.apk.part")
                val apk = File(dir, "update.apk")
                part.delete()
                try {
                    download(update.apkUrl, part)
                    require(sha256(part).equals(update.sha256, true)) { "SHA-256 не совпала. Установка отменена." }
                    if (apk.exists()) require(apk.delete()) { "Не удалось заменить старый APK" }
                    require(part.renameTo(apk)) { "Не удалось сохранить APK" }
                    val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", apk)
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    app.startActivity(intent)
                    "APK проверен. Передан системному установщику Android."
                } catch (e: Exception) {
                    part.delete()
                    throw e
                }
            }.getOrElse { error -> "Ошибка обновления: " + (error.message ?: "неизвестная ошибка") }
            main.post { callback(message) }
        }.start()
    }

    private fun latestUsableDebugRelease(): JSONObject {
        val releases = JSONArray(read("$API/releases?per_page=30", setOf("api.github.com")))
        for (i in 0 until releases.length()) {
            val release = releases.getJSONObject(i)
            if (!release.optBoolean("prerelease")) continue
            if (!release.optString("tag_name").startsWith("debug-build-")) continue
            val manifestUrl = findAssetUrl(release, "update.json")
            if (manifestUrl != null && isReleaseAssetUrl(manifestUrl)) return release
        }
        error("Нет Debug-релиза с update.json. Проверь постоянный Debug keystore.")
    }

    private fun findAssetUrl(release: JSONObject, name: String): String? {
        val assets = release.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            if (asset.optString("name") == name) return asset.optString("browser_download_url")
        }
        return null
    }

    private fun isReleaseAssetUrl(value: String): Boolean {
        val uri = Uri.parse(value)
        return uri.scheme == "https" && uri.host == "github.com" &&
            uri.userInfo == null && uri.port == -1 &&
            uri.path?.startsWith("/$OWNER/$REPO/releases/download/") == true
    }

    private fun getJson(url: String) = JSONObject(read(url, setOf("api.github.com", "github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com")))

    /**
     * Follows redirects manually and validates every hop before connecting.
     * HttpURLConnection's automatic redirect handling is deliberately disabled
     * so a trusted GitHub URL cannot silently redirect to an arbitrary host.
     */
    private fun openFollowingRedirects(
        initialUrl: String,
        allowedHosts: Set<String>,
        connectTimeout: Int,
        readTimeout: Int
    ): HttpURLConnection {
        var current = URL(initialUrl)
        repeat(6) {
            require(
                current.protocol == "https" &&
                    current.host in allowedHosts &&
                    current.userInfo == null &&
                    (current.port == -1 || current.port == 443)
            ) { "Недоверенный адрес или redirect GitHub" }

            val connection = current.openConnection() as HttpURLConnection
            connection.connectTimeout = connectTimeout
            connection.readTimeout = readTimeout
            connection.instanceFollowRedirects = false
            connection.requestMethod = "GET"
            val status = connection.responseCode
            if (status in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                require(!location.isNullOrBlank()) { "Redirect без заголовка Location" }
                current = URL(current, location)
            } else {
                return connection
            }
        }
        error("Слишком много перенаправлений GitHub")
    }

    private fun read(url: String, hosts: Set<String>): String {
        val c = openFollowingRedirects(url, hosts, 12000, 20000)
        try {
            require(c.responseCode in 200..299) { "GitHub HTTP ${c.responseCode}" }
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "MetaCalculator-Android")
            require(c.contentLength < 0 || c.contentLength.toLong() <= MAX_JSON_SIZE) { "Ответ GitHub слишком большой" }
            val out = StringBuilder()
            c.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(8192)
                var total = 0L
                while (true) {
                    val n = reader.read(buffer)
                    if (n < 0) break
                    total += n
                    require(total <= MAX_JSON_SIZE) { "Ответ GitHub слишком большой" }
                    out.append(buffer, 0, n)
                }
            }
            return out.toString()
        } finally { c.disconnect() }
    }

    private fun download(url: String, file: File) {
        require(isReleaseAssetUrl(url)) { "Недопустимый URL APK" }
        val c = openFollowingRedirects(
            url,
            setOf("github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com"),
            15000,
            30000
        )
        try {
            require(c.responseCode in 200..299) { "Загрузка APK: HTTP ${c.responseCode}" }
            c.setRequestProperty("User-Agent", "MetaCalculator-Android")
            require(c.contentLength < 0 || c.contentLength.toLong() <= MAX_APK_SIZE) { "APK слишком большой" }
            c.inputStream.use { input ->
                file.outputStream().buffered().use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_APK_SIZE) { "APK слишком большой" }
                        output.write(buffer, 0, n)
                    }
                }
            }
            require(file.length() > 0L) { "Скачанный APK пуст" }
        } finally { c.disconnect() }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                md.update(buffer, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
