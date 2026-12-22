package com.vmapps.downloader.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class UpdateCheckResult(
    val isUpdateAvailable: Boolean,
    val latestVersion: String,
    val currentVersion: String,
    val apkDownloadUrl: String? = null,
    val releaseNotes: String = ""
)

/**
 * Checks GitHub Releases for newer VM Downloader APKs.
 * Prefers arm64-v8a APK first, falling back to universal APK.
 */
object AppUpdater {
    private const val RELEASES_URL =
        "https://api.github.com/repos/VM-Apps-Studio/vm-downloader/releases/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun checkLatest(currentVersion: String): Result<UpdateCheckResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(RELEASES_URL)
                    .header("Accept", "application/vnd.github+json")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("Update server returned HTTP ${resp.code}")
                    }
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val tag = json.optString("tag_name", "").trimStart('v', 'V')
                    val notes = json.optString("body", "")
                    val assets = json.optJSONArray("assets")

                    var arm64Url: String? = null
                    var universalUrl: String? = null

                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.getJSONObject(i)
                            val name = asset.optString("name").lowercase()
                            val url = asset.optString("browser_download_url")
                            if (name.endsWith(".apk")) {
                                if ("arm64-v8a" in name) arm64Url = url
                                else if ("universal" in name || universalUrl == null) universalUrl = url
                            }
                        }
                    }

                    UpdateCheckResult(
                        isUpdateAvailable = isNewerVersion(tag, currentVersion),
                        latestVersion = tag.ifBlank { currentVersion },
                        currentVersion = currentVersion,
                        apkDownloadUrl = arm64Url ?: universalUrl,
                        releaseNotes = notes
                    )
                }
            }
        }

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val lParts = latest.split(".").mapNotNull { it.toIntOrNull() }
        val cParts = current.split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(lParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val l = lParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }
}
