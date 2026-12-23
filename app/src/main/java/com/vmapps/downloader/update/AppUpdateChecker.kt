package com.vmapps.downloader.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import com.vmapps.downloader.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val userNotes: String
)

object AppUpdateChecker {

    const val APP_KEY = "vm-downloader"
    const val MANIFEST_URL =
        "https://raw.githubusercontent.com/VM-Apps-Studio/vm-app-releases/main/versions.json"

    private val KNOWN_KEYS = listOf(
        "vm-downloader",
        "vm_downloader",
        "vmdownloader",
        "VM Downloader",
        "VM-Downloader",
        "VmDownloader"
    )

    private const val PREFS_NAME = "vm_update_prefs"
    private const val KEY_PENDING_APK_PATH = "pending_apk_path"
    private const val KEY_PENDING_VERSION_CODE = "pending_version_code"

    private val RAW_FILE_REGEX = Regex(
        """\b[\w\-/]+\.(kt|kts|java|gradle|js|ts|tsx|xml|json|yml|yaml|py|sh|rs|toml|md)\b""",
        RegexOption.IGNORE_CASE
    )
    private val RAW_COMMIT_REGEX = Regex(
        """^(feat|fix|chore|refactor|docs|style|test|perf|ci|build)(\([^)]*\))?:\s*""",
        RegexOption.IGNORE_CASE
    )

    fun isHindi(context: Context): Boolean {
        val locale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.resources.configuration.locales[0]
        } else {
            @Suppress("DEPRECATION")
            context.resources.configuration.locale
        }
        return locale?.language?.startsWith("hi", ignoreCase = true) == true
    }

    fun formatUserFacingNotes(rawNotes: String?, hindi: Boolean): String {
        val fallback = if (hindi) {
            "प्रदर्शन सुधार और स्थिरता अपडेट शामिल हैं।"
        } else {
            "Performance improvements and stability updates included."
        }
        if (rawNotes.isNullOrBlank()) return fallback

        val cleanedLines = rawNotes
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .filterNot { RAW_FILE_REGEX.containsMatchIn(it) }
            .filterNot { it.startsWith("Merge ", ignoreCase = true) }
            .filterNot { it.startsWith("Signed-off-by:", ignoreCase = true) }
            .filterNot { RAW_COMMIT_REGEX.containsMatchIn(it) }
            .map { line -> line.replace(Regex("""^[\-*•]+\s*"""), "• ") }
            .toList()

        return if (cleanedLines.isEmpty()) fallback else cleanedLines.take(5).joinToString("\n")
    }

    suspend fun checkForUpdate(context: Context): Result<AppUpdateInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(MANIFEST_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache")
                }
                val body = conn.useBodyText()
                val root = JSONObject(body)
                val hindi = isHindi(context)

                val best = selectHighestCandidate(root, hindi) ?: return@runCatching null
                val currentCode = BuildConfig.VERSION_CODE.toLong()
                if (best.versionCode > currentCode && best.apkUrl.isNotBlank()) best else null
            }
        }

    private fun selectHighestCandidate(root: JSONObject, hindi: Boolean): AppUpdateInfo? {
        val candidates = mutableListOf<AppUpdateInfo>()

        // 1. Check top-level KNOWN_KEYS map entries
        for (key in KNOWN_KEYS) {
            val obj = root.optJSONObject(key) ?: continue
            parseEntry(obj, hindi)?.let(candidates::add)
        }

        // 2. Also support "apps" wrapper object/array if present in versions.json
        root.optJSONObject("apps")?.let { appsObj ->
            for (key in KNOWN_KEYS) {
                val obj = appsObj.optJSONObject(key) ?: continue
                parseEntry(obj, hindi)?.let(candidates::add)
            }
        }
        root.optJSONArray("apps")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("appKey", obj.optString("key", obj.optString("name", "")))
                if (KNOWN_KEYS.any { it.equals(id, ignoreCase = true) }) {
                    parseEntry(obj, hindi)?.let(candidates::add)
                }
            }
        }

        return candidates.maxByOrNull { it.versionCode }
    }

    private fun parseEntry(obj: JSONObject, hindi: Boolean): AppUpdateInfo? {
        val versionCode = obj.optLong("versionCode", obj.optLong("code", -1L))
        if (versionCode <= 0L) return null
        val versionName = obj.optString("versionName", obj.optString("version", versionCode.toString()))
        val apkUrl = obj.optString("apkUrl", "").ifBlank { obj.optString("downloadUrl", "") }
        if (apkUrl.isBlank()) return null
        val rawNotes = obj.optString("releaseNotes", obj.optString("notes", ""))
        return AppUpdateInfo(
            versionCode = versionCode,
            versionName = versionName,
            apkUrl = apkUrl,
            userNotes = formatUserFacingNotes(rawNotes, hindi)
        )
    }

    suspend fun downloadAndPrepareApk(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (Int) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val finalFile = File(updatesDir, "${APP_KEY}-v${info.versionName}.apk")
            val partFile = File(updatesDir, "${APP_KEY}-v${info.versionName}.apk.part")

            // Reuse already downloaded & validated cached APK if present
            if (finalFile.exists() && isValidApk(context, finalFile, info.versionCode)) {
                onProgress(100)
                return@runCatching finalFile
            }

            if (partFile.exists()) partFile.delete()

            val conn = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 20_000
                readTimeout = 60_000
            }

            conn.inputStream.use { input ->
                val total = conn.contentLengthLong.coerceAtLeast(-1L)
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                partFile.outputStream().use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            onProgress(((downloaded * 100L) / total).toInt().coerceIn(0, 100))
                        }
                    }
                    output.flush()
                }
            }
            conn.disconnect()

            if (!isValidApk(context, partFile, info.versionCode)) {
                partFile.delete()
                error("Downloaded update package is invalid or incomplete")
            }

            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            onProgress(100)
            finalFile
        }
    }

    @Suppress("DEPRECATION")
    fun isValidApk(context: Context, apkFile: File, expectedVersionCode: Long): Boolean {
        if (!apkFile.exists() || apkFile.length() < 10_000L) return false
        val pm = context.packageManager
        val info: PackageInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(0))
        } else {
            pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
        }
        info ?: return false

        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
        return archiveVersionCode >= expectedVersionCode
    }

    fun installOrRequestPermission(context: Context, apkFile: File, versionCode: Long) {
        val hindi = isHindi(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            savePendingApk(context, apkFile, versionCode)
            val msg = if (hindi) {
                "कृपया 'अज्ञात ऐप्स इंस्टॉल करने' की अनुमति चालू करें — वापस आने पर अपडेट अपने-आप शुरू होगा।"
            } else {
                "Please allow 'Install unknown apps' — installation will resume automatically when you return."
            }
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        }

        clearPendingApk(context)
        launchInstaller(context, apkFile)
    }

    fun resumePendingInstallIfReady(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val path = prefs.getString(KEY_PENDING_APK_PATH, null) ?: return
        val expectedCode = prefs.getLong(KEY_PENDING_VERSION_CODE, -1L)
        val apkFile = File(path)

        if (expectedCode <= BuildConfig.VERSION_CODE.toLong()) {
            clearPendingApk(context)
            runCatching { apkFile.delete() }
            return
        }

        if (!apkFile.exists() || !isValidApk(context, apkFile, expectedCode)) {
            clearPendingApk(context)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            return
        }

        clearPendingApk(context)
        launchInstaller(context, apkFile)
    }

    private fun launchInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    private fun savePendingApk(context: Context, apkFile: File, versionCode: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_APK_PATH, apkFile.absolutePath)
            .putLong(KEY_PENDING_VERSION_CODE, versionCode)
            .apply()
    }

    private fun clearPendingApk(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PENDING_APK_PATH)
            .remove(KEY_PENDING_VERSION_CODE)
            .apply()
    }

    private fun HttpURLConnection.useBodyText(): String {
        return try {
            val code = responseCode
            if (code !in 200..299) error("Manifest HTTP error: $code")
            inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            disconnect()
        }
    }
}
