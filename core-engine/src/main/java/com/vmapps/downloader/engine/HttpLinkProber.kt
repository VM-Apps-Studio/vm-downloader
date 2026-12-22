package com.vmapps.downloader.engine

import com.vmapps.downloader.data.model.SmartLinkDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class DirectFileProbe(
    val url: String,
    val fileName: String,
    val contentLength: Long,
    val supportsResume: Boolean,
    val mimeType: String
)

object HttpLinkProber {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun probe(url: String): Result<DirectFileProbe> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url.trim()).head().build()
            client.newCall(req).execute().use { resp ->
                val cd = resp.header("Content-Disposition").orEmpty()
                val headerName = Regex("""filename\*?=(?:UTF-8'')?"?([^";]+)"?""", RegexOption.IGNORE_CASE)
                    .find(cd)?.groupValues?.getOrNull(1)?.trim()
                val type = SmartLinkDetector.detect(url)
                val fileName = headerName?.takeIf { it.isNotBlank() }
                    ?: SmartLinkDetector.suggestFileName(resp.request.url.toString(), type)
                val length = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                val acceptRanges = resp.header("Accept-Ranges").orEmpty()
                val mime = resp.header("Content-Type").orEmpty().substringBefore(';')

                DirectFileProbe(
                    url = url.trim(),
                    fileName = fileName,
                    contentLength = length,
                    supportsResume = acceptRanges.contains("bytes", ignoreCase = true),
                    mimeType = mime
                )
            }
        }
    }
}
