package com.vmapps.downloader.engine

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

object DirectMediaStreamFetcher {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun isEligible(option: MediaFormatOption): Boolean {
        val url = option.directUrl ?: return false
        val proto = option.protocol?.lowercase().orEmpty()
        if (option.requiresMergeOrTranscode) return false
        if (!url.startsWith("https://", ignoreCase = true) && !url.startsWith("http://", ignoreCase = true)) return false
        if (proto.contains("m3u8") || proto.contains("dash") || proto.contains("rtmp")) return false
        if (url.contains(".m3u8", ignoreCase = true) || url.contains(".mpd", ignoreCase = true)) return false
        return true
    }

    fun download(
        url: String,
        targetFile: File,
        headers: Map<String, String>,
        cookies: String?,
        onProgress: (percent: Int, etaSec: Long, line: String) -> Unit
    ): Result<File> = runCatching {
        targetFile.parentFile?.mkdirs()
        val partFile = File(targetFile.parentFile, "${targetFile.name}.part")
        if (partFile.exists()) partFile.delete()

        val reqBuilder = Request.Builder().url(url)
        var hasUserAgent = false
        for ((k, v) in headers) {
            if (k.isBlank() || v.isBlank()) continue
            if (k.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
            runCatching { reqBuilder.header(k, v) }
        }
        if (!hasUserAgent) {
            reqBuilder.header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            )
        }
        if (!cookies.isNullOrBlank() && headers.keys.none { it.equals("Cookie", ignoreCase = true) }) {
            reqBuilder.header("Cookie", cookies)
        }

        client.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP Error ${response.code}: ${response.message}")
            }
            val body = response.body ?: throw IOException("Empty response body")
            val total = body.contentLength().coerceAtLeast(0L)
            var downloaded = 0L
            val startedAt = System.currentTimeMillis()
            var lastEmit = 0L

            body.byteStream().use { input ->
                partFile.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 250L) {
                            lastEmit = now
                            val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 99) else 0
                            val elapsedSec = ((now - startedAt) / 1000.0).coerceAtLeast(0.5)
                            val bps = downloaded / elapsedSec
                            val eta = if (total > downloaded && bps > 0.0) ((total - downloaded) / bps).toLong() else 0L
                            onProgress(pct, eta, "Direct stream ${pct}%")
                        }
                    }
                }
            }
        }

        if (targetFile.exists()) targetFile.delete()
        if (!partFile.renameTo(targetFile)) {
            partFile.copyTo(targetFile, overwrite = true)
            partFile.delete()
        }
        onProgress(100, 0L, "Saved ${targetFile.name}")
        targetFile
    }
}
