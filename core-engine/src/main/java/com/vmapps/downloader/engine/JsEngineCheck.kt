package com.vmapps.downloader.engine

import android.content.Context
import java.io.File

object JsEngineCheck {
    private const val LIB_NAME = "libqjs.so"
    private const val PROBE_TIMEOUT_MS = 3000L
    private val FIRST_WITH_JS_RUNTIMES = listOf(2025, 11, 12)
    private val VERSION_REGEX = Regex("(?m)^QuickJS(?:-ng)?\\s+version\\s+\\S+")

    @Volatile
    private var cachedWorks: Boolean? = null

    fun quickJsFile(context: Context): File? = runCatching {
        val dir = context.applicationInfo.nativeLibraryDir ?: return null
        File(dir, LIB_NAME).takeIf { it.isFile && it.canExecute() }
    }.getOrNull()

    fun isWorking(context: Context): Boolean {
        cachedWorks?.let { return it }
        synchronized(this) {
            cachedWorks?.let { return it }
            val f = quickJsFile(context)
            val ok = f != null && runProbe(f)
            cachedWorks = ok
            return ok
        }
    }

    fun knowsJsRuntimesOption(ytDlpVersion: String?): Boolean {
        val parts = ytDlpVersion?.trim()?.split('.') ?: return false
        if (parts.size < 3) return false
        val nums = parts.take(3).map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: return false }
        for (i in 0 until 3) {
            if (nums[i] != FIRST_WITH_JS_RUNTIMES[i]) return nums[i] > FIRST_WITH_JS_RUNTIMES[i]
        }
        return true
    }

    fun isUsed(context: Context, ytDlpVersion: String?): Boolean =
        knowsJsRuntimesOption(ytDlpVersion) && isWorking(context)

    private fun runProbe(file: File): Boolean = runCatching {
        val p = ProcessBuilder(file.absolutePath, "--help").redirectErrorStream(true).start()
        p.outputStream.close()
        val sb = StringBuilder()
        val reader = Thread {
            runCatching {
                p.inputStream.bufferedReader().use { r ->
                    val buf = CharArray(1024)
                    while (true) {
                        val n = r.read(buf)
                        if (n < 0) break
                        synchronized(sb) { if (sb.length < 4096) sb.append(buf, 0, minOf(n, 4096 - sb.length)) }
                    }
                }
            }
        }
        reader.isDaemon = true
        reader.start()
        reader.join(PROBE_TIMEOUT_MS)
        if (reader.isAlive) {
            p.destroy()
            false
        } else {
            VERSION_REGEX.containsMatchIn(synchronized(sb) { sb.toString() })
        }
    }.getOrDefault(false)

    fun statusLine(context: Context, ytDlpVersion: String? = null): String {
        val state = when {
            quickJsFile(context) == null -> "QuickJS: missing"
            isWorking(context) -> "QuickJS: ready"
            else -> "QuickJS: blocked"
        }
        val opt = if (ytDlpVersion != null && !knowsJsRuntimesOption(ytDlpVersion)) " (yt-dlp update needed)" else ""
        return state + opt
    }
}
