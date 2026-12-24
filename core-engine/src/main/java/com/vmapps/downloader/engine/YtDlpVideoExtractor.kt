package com.vmapps.downloader.engine

import android.content.Context
import android.media.MediaScannerConnection
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Environment
import com.vmapps.downloader.data.model.DownloadType
import com.vmapps.downloader.data.model.SmartLinkDetector
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDL.UpdateChannel
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class PlaylistEntry(
    val id: String,
    val title: String,
    val url: String,
    val durationSec: Long = 0L
)

data class PlaylistProbeResult(
    val playlistUrl: String,
    val title: String,
    val uploader: String,
    val entries: List<PlaylistEntry>
)

object YtDlpRuntime {
    @Volatile
    private var initialized = false

    @Volatile
    private var updatedThisSession = false

    private val updateMutex = Mutex()

    fun ensureInitialized(context: Context): Result<Unit> {
        if (initialized) return Result.success(Unit)
        return synchronized(this) {
            if (initialized) return@synchronized Result.success(Unit)
            runCatching {
                val appCtx = context.applicationContext
                YoutubeDL.getInstance().init(appCtx)
                runCatching { FFmpeg.getInstance().init(appCtx) }
                runCatching { VmTlsPluginInstaller.ensurePluginDir(appCtx) }
                initialized = true
            }
        }
    }

    suspend fun updateEngine(context: Context, force: Boolean = false): Result<String> = withContext(Dispatchers.IO) {
        ensureInitialized(context).getOrElse { return@withContext Result.failure(it) }
        updateMutex.withLock {
            val currentVer = installedVersion(context)
            val isStale = !JsEngineCheck.knowsJsRuntimesOption(currentVer)
            if (updatedThisSession && !force && !isStale) {
                return@withLock Result.success("yt-dlp ready ($currentVer)")
            }
            runCatching {
                val status = YoutubeDL.getInstance().updateYoutubeDL(context.applicationContext, UpdateChannel.STABLE)
                updatedThisSession = true
                val version = installedVersion(context)
                when (status) {
                    YoutubeDL.UpdateStatus.DONE -> "Updated yt-dlp to $version"
                    YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "yt-dlp up to date ($version)"
                    else -> "yt-dlp status: $status ($version)"
                }
            }
        }
    }

    fun installedVersion(context: Context): String =
        runCatching { YoutubeDL.getInstance().version(context.applicationContext) }.getOrNull() ?: "unknown"
}

class YtDlpVideoExtractor(private val context: Context? = null) : VideoExtractorBridge {

    override suspend fun fetchFormats(pageUrl: String): Result<List<MediaFormatOption>> =
        probeMedia(pageUrl).map { it.formats }

    suspend fun probeMedia(pageUrl: String): Result<MediaProbeResult> =
        withContext(Dispatchers.IO) {
            val ctx = context ?: return@withContext Result.failure(
                IllegalStateException("App context is unavailable")
            )
            if (isOffline(ctx)) {
                return@withContext Result.failure(
                    IllegalStateException("No internet connection. Please check your network and try again.")
                )
            }
            YtDlpRuntime.ensureInitialized(ctx).getOrElse { err ->
                return@withContext Result.failure(
                    IllegalStateException("Video engine failed to start: ${err.javaClass.simpleName}: ${err.message}")
                )
            }

            // Guarantee fresh yt-dlp if the bundled version is older than 2025.11.12
            val initialVer = YtDlpRuntime.installedVersion(ctx)
            if (!JsEngineCheck.knowsJsRuntimesOption(initialVer)) {
                YtDlpRuntime.updateEngine(ctx, force = false)
            }

            val cleanUrl = pageUrl.trim()
            val ytVer = YtDlpRuntime.installedVersion(ctx)
            val jsEngineUsed = JsEngineCheck.isUsed(ctx, ytVer)
            val pluginDir = VmTlsPluginInstaller.ensurePluginDir(ctx)

            runCatching {
                val request = YoutubeDLRequest(cleanUrl).apply {
                    addOption("--dump-single-json")
                    addOption("--no-playlist")
                    addOption("--socket-timeout", 20)
                    addOption("--no-warnings")
                    pluginDir?.let { addOption("--plugin-dirs", it.absolutePath) }
                    if (SmartLinkDetector.isInstagram(cleanUrl) || SmartLinkDetector.isPinterest(cleanUrl)) {
                        addOption("--ignore-no-formats-error")
                    }
                    if (jsEngineUsed && SmartLinkDetector.isYouTube(cleanUrl)) {
                        addOption("--extractor-args", "youtube:player_client=default,-tv_samsung")
                    }
                }

                val response = YoutubeDL.getInstance().execute(request)
                val out = response.out?.trim().orEmpty()
                val jsonLine = out.lineSequence().lastOrNull { it.trimStart().startsWith("{") }
                    ?: error(friendlyError(response.err.orEmpty(), cleanUrl, jsEngineUsed, ytVer))

                val root = JSONObject(jsonLine)
                val title = root.optString("title", "").ifBlank { "media_${System.currentTimeMillis()}" }
                val uploader = root.optString("uploader", root.optString("channel", ""))
                val duration = root.optLong("duration", 0L).coerceAtLeast(0L)
                val pageCookies = root.optString("cookies", "").takeIf { it.isNotBlank() }
                val formats = parseFormatsFromJson(root.optJSONArray("formats"), pageCookies, duration)

                MediaProbeResult(
                    url = cleanUrl,
                    title = title,
                    uploader = uploader,
                    durationSec = duration,
                    isVideoSite = true,
                    formats = formats
                )
            }.recoverCatching { err ->
                throw IllegalStateException(friendlyError(err.message.orEmpty(), cleanUrl, jsEngineUsed, ytVer))
            }
        }


    suspend fun probePlaylist(pageUrl: String, maxItems: Int = 50): Result<PlaylistProbeResult> =
        withContext(Dispatchers.IO) {
            val ctx = context ?: return@withContext Result.failure(
                IllegalStateException("App context is unavailable")
            )
            if (isOffline(ctx)) {
                return@withContext Result.failure(
                    IllegalStateException("No internet connection. Please check your network and try again.")
                )
            }
            YtDlpRuntime.ensureInitialized(ctx).getOrElse { err ->
                return@withContext Result.failure(
                    IllegalStateException("Video engine failed to start: ${err.javaClass.simpleName}: ${err.message}")
                )
            }
            val initialVer = YtDlpRuntime.installedVersion(ctx)
            if (!JsEngineCheck.knowsJsRuntimesOption(initialVer)) {
                YtDlpRuntime.updateEngine(ctx, force = false)
            }

            val cleanUrl = pageUrl.trim()
            val ytVer = YtDlpRuntime.installedVersion(ctx)
            val jsEngineUsed = JsEngineCheck.isUsed(ctx, ytVer)
            val pluginDir = VmTlsPluginInstaller.ensurePluginDir(ctx)

            runCatching {
                val request = YoutubeDLRequest(cleanUrl).apply {
                    addOption("--dump-single-json")
                    addOption("--flat-playlist")
                    addOption("--yes-playlist")
                    addOption("--playlist-items", "1-$maxItems")
                    addOption("--socket-timeout", 20)
                    addOption("--no-warnings")
                    pluginDir?.let { addOption("--plugin-dirs", it.absolutePath) }
                    if (jsEngineUsed && SmartLinkDetector.isYouTube(cleanUrl)) {
                        addOption("--extractor-args", "youtube:player_client=default,-tv_samsung")
                    }
                }

                val response = YoutubeDL.getInstance().execute(request)
                val out = response.out?.trim().orEmpty()
                val jsonLine = out.lineSequence().lastOrNull { it.trimStart().startsWith("{") }
                    ?: error(friendlyError(response.err.orEmpty(), cleanUrl, jsEngineUsed, ytVer))

                val root = JSONObject(jsonLine)
                val playlistTitle = root.optString("title", "").ifBlank { "YouTube Playlist" }
                val uploader = root.optString("uploader", root.optString("channel", ""))
                val arr = root.optJSONArray("entries")
                val entries = mutableListOf<PlaylistEntry>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val vidId = item.optString("id", "").trim()
                        val rawUrl = item.optString("url", "").trim()
                        val resolvedUrl = when {
                            rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
                            vidId.isNotBlank() -> "https://www.youtube.com/watch?v=$vidId"
                            else -> continue
                        }
                        val title = item.optString("title", "").trim()
                            .ifBlank { "Video ${i + 1}" }
                        if (title.equals("[Private video]", ignoreCase = true) ||
                            title.equals("[Deleted video]", ignoreCase = true)
                        ) {
                            continue
                        }
                        val dur = item.optLong("duration", 0L).coerceAtLeast(0L)
                        entries.add(
                            PlaylistEntry(
                                id = vidId.ifBlank { "${i}_${resolvedUrl.hashCode()}" },
                                title = title,
                                url = resolvedUrl,
                                durationSec = dur
                            )
                        )
                    }
                }
                if (entries.isEmpty()) {
                    error("No downloadable videos found in this playlist.")
                }
                PlaylistProbeResult(
                    playlistUrl = cleanUrl,
                    title = playlistTitle,
                    uploader = uploader,
                    entries = entries
                )
            }.recoverCatching { err ->
                throw IllegalStateException(friendlyError(err.message.orEmpty(), cleanUrl, jsEngineUsed, ytVer))
            }
        }

    suspend fun downloadWithFormat(
        pageUrl: String,
        title: String,
        option: MediaFormatOption,
        sortByType: Boolean,
        processId: String,
        onProgress: (percent: Int, etaSec: Long, line: String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val ctx = context ?: return@withContext Result.failure(
            IllegalStateException("App context is unavailable")
        )
        YtDlpRuntime.ensureInitialized(ctx).getOrElse { return@withContext Result.failure(it) }

        val cleanUrl = pageUrl.trim()
        val isYt = SmartLinkDetector.isYouTube(cleanUrl)
        val ytVer = YtDlpRuntime.installedVersion(ctx)
        val jsEngineUsed = JsEngineCheck.isUsed(ctx, ytVer)
        val pluginDir = VmTlsPluginInstaller.ensurePluginDir(ctx)

        val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val baseDir = File(publicDownloads, "VMDownloader").apply { mkdirs() }
        val safeBase = if (baseDir.exists() && baseDir.canWrite()) {
            baseDir
        } else {
            File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ctx.filesDir, "VMDownloader").apply { mkdirs() }
        }

        val mediaType = if (option.isAudioOnly) DownloadType.AUDIO else DownloadType.VIDEO
        val targetDir = SortByTypeManager.resolveTargetDirectory(safeBase, "x.${option.extension}", mediaType, sortByType)
        val safeTitle = title
            .replace(Regex("[\\/:*?\"<>|]"), "_")
            .trim()
            .take(80)
            .ifBlank { "vm_media_${System.currentTimeMillis()}" }

        // Phase 1: Fast direct OkHttp fetch using exact yt-dlp headers & cookies (when eligible)
        val directUrl = option.directUrl
        if (DirectMediaStreamFetcher.isEligible(option) && !directUrl.isNullOrBlank()) {
            val directTarget = File(targetDir, "$safeTitle.${option.extension}")
            val directRes = DirectMediaStreamFetcher.download(
                url = directUrl,
                targetFile = directTarget,
                headers = option.httpHeaders,
                cookies = option.cookies,
                onProgress = onProgress
            )
            if (directRes.isSuccess) {
                val saved = directRes.getOrThrow()
                MediaScannerConnection.scanFile(ctx, arrayOf(saved.absolutePath), null, null)
                return@withContext directRes
            }
        }

        // Phase 2: yt-dlp engine download (supports split HD video+audio merge & audio conversion)
        // with automatic update + --rm-cache-dir + YouTube fallback player_client ladder on HTTP 403
        val clientAttempts: List<String?> = if (isYt) {
            listOf(
                if (jsEngineUsed) "youtube:player_client=default,-tv_samsung" else null,
                "youtube:player_client=web_safari",
                "youtube:player_client=default,-web_embedded,-android_sdkless"
            )
        } else {
            listOf(null)
        }

        var lastError: Throwable? = null
        var didAutoUpdate = false

        for ((index, clientArg) in clientAttempts.withIndex()) {
            val useRmCache = index > 0
            val attemptResult = runCatching {
                val request = buildDownloadRequest(cleanUrl, targetDir, safeTitle, option, clientArg, useRmCache, pluginDir)
                val beforeFiles = targetDir.listFiles()?.map { it.absolutePath }?.toSet().orEmpty()
                YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                    onProgress(progress.toInt().coerceIn(0, 100), etaInSeconds, line)
                }
                val created = targetDir.listFiles()
                    ?.filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
                    ?.sortedByDescending { it.lastModified() }
                    ?.firstOrNull { it.absolutePath !in beforeFiles || it.name.startsWith(safeTitle) }
                    ?: File(targetDir, "$safeTitle.${option.extension}")
                MediaScannerConnection.scanFile(ctx, arrayOf(created.absolutePath), null, null)
                created
            }

            if (attemptResult.isSuccess) return@withContext attemptResult

            val err = attemptResult.exceptionOrNull()
            lastError = err
            val msg = err?.message.orEmpty()
            val is403 = msg.contains("403", ignoreCase = true) || msg.contains("Forbidden", ignoreCase = true)
            val isTransient = msg.contains("timed out", ignoreCase = true) ||
                msg.contains("reset by peer", ignoreCase = true) ||
                msg.contains("unable to resolve", ignoreCase = true) ||
                msg.contains("http error 5", ignoreCase = true) ||
                msg.contains("connection aborted", ignoreCase = true)
            if (!is403 && !isTransient) break

            if (is403 && !didAutoUpdate) {
                didAutoUpdate = true
                onProgress(0, 0L, "Updating video engine (yt-dlp) to fix 403...")
                YtDlpRuntime.updateEngine(ctx, force = true)
            } else {
                onProgress(0, 0L, "Retrying from saved part...")
                delay(2000L * (index + 1))
            }
        }

        val finalVer = YtDlpRuntime.installedVersion(ctx)
        val finalErr = friendlyError(lastError?.message.orEmpty(), cleanUrl, JsEngineCheck.isUsed(ctx, finalVer), finalVer)
        Result.failure(IllegalStateException(finalErr))
    }

    private fun buildDownloadRequest(
        url: String,
        targetDir: File,
        safeTitle: String,
        option: MediaFormatOption,
        playerClientArg: String?,
        rmCacheDir: Boolean,
        pluginDir: File?
    ): YoutubeDLRequest = YoutubeDLRequest(url).apply {
        addOption("--no-playlist")
        addOption("--no-mtime")
        addOption("--continue")
        addOption("--part")
        addOption("--socket-timeout", 25)
        addOption("--retries", 5)
        addOption("--fragment-retries", 5)
        addOption("--retry-sleep", 3)
        pluginDir?.let { addOption("--plugin-dirs", it.absolutePath) }
        if (rmCacheDir) addOption("--rm-cache-dir")
        if (playerClientArg != null) addOption("--extractor-args", playerClientArg)
        addOption("-o", File(targetDir, "$safeTitle.%(ext)s").absolutePath)

        if (option.isAudioOnly) {
            addOption("-f", "bestaudio/best")
            addOption("-x")
            addOption("--audio-format", option.audioExtractFormat ?: option.extension)
            addOption("--audio-quality", "0")
        } else {
            addOption("-f", option.ytdlpFormatSelector)
            addOption("--merge-output-format", "mp4")
        }
    }

    fun cancel(processId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
    }

    private fun parseFormatsFromJson(arr: JSONArray?, pageCookies: String?, durationSec: Long): List<MediaFormatOption> {
        data class DirectCandidate(
            val url: String,
            val ext: String,
            val size: Long,
            val abr: Double,
            val headers: Map<String, String>,
            val protocol: String
        )

        data class VideoBucket(
            val resolutionP: Int,
            val maxHeightRaw: Int,
            val fps: Int,
            val sizeBytes: Long,
            val ext: String,
            val note: String,
            val progressive: DirectCandidate?
        )

        val videoBuckets = mutableMapOf<Int, VideoBucket>()
        var bestAudio: DirectCandidate? = null
        var bestAudioSize: Long? = null
        var bestAudioAbr = 0.0

        fun estimateBytes(obj: JSONObject): Long {
            val fs = obj.optLong("filesize", -1L).takeIf { it > 0L }
                ?: obj.optLong("filesize_approx", -1L).takeIf { it > 0L }
            if (fs != null) return fs
            val tbr = obj.optDouble("tbr", 0.0)
            if (tbr > 0.0 && durationSec > 0L) {
                return ((tbr * 1000.0 / 8.0) * durationSec).toLong()
            }
            return 0L
        }

        if (arr != null) {
            for (i in 0 until arr.length()) {
                val f = arr.optJSONObject(i) ?: continue
                val vcodec = f.optString("vcodec", "").lowercase()
                val acodec = f.optString("acodec", "").lowercase()
                val ext = f.optString("ext", "").lowercase()
                val directUrl = f.optString("url", "")
                val protocol = f.optString("protocol", "")
                val note = f.optString("format_note", "").trim()
                val fps = f.optDouble("fps", 0.0).toInt()
                val headers = parseHeaders(f.optJSONObject("http_headers"))
                val size = estimateBytes(f)

                var w = f.optInt("width", 0)
                var h = f.optInt("height", 0)
                if (w <= 0 || h <= 0) {
                    val resStr = f.optString("resolution", "")
                    if (resStr.contains("x")) {
                        val parts = resStr.split("x")
                        w = parts.getOrNull(0)?.toIntOrNull() ?: w
                        h = parts.getOrNull(1)?.toIntOrNull() ?: h
                    }
                }

                // Detect video format reliably across YouTube, Shorts, Reels, Facebook, Instagram, X, TikTok
                val isStoryboard = ext == "mhtml" || note.contains("storyboard", ignoreCase = true)
                val looksVideo = !isStoryboard && vcodec != "none" && (h > 0 || ext in setOf("mp4", "webm", "mkv", "mov"))

                if (looksVideo && h > 0) {
                    // Use shorter dimension for portrait videos (e.g. 720x1280 -> 720p)
                    val resP = if (w > 0) minOf(w, h) else h
                    val hasAudio = acodec.isNotBlank() && acodec != "none"
                    val isDirect = hasAudio && directUrl.startsWith("http") &&
                        !protocol.lowercase().contains("m3u8") &&
                        !protocol.lowercase().contains("dash")
                    val candidate = if (isDirect) {
                        DirectCandidate(directUrl, ext.ifBlank { "mp4" }, size, 0.0, headers, protocol)
                    } else null

                    val existing = videoBuckets[resP]
                    if (existing == null) {
                        videoBuckets[resP] = VideoBucket(resP, maxOf(h, resP), fps, size, ext.ifBlank { "mp4" }, note, candidate)
                    } else {
                        val bestSize = maxOf(existing.sizeBytes, size)
                        val bestFps = maxOf(existing.fps, fps)
                        val bestProg = when {
                            candidate != null && existing.progressive == null -> candidate
                            candidate != null && existing.progressive != null && candidate.ext == "mp4" -> candidate
                            else -> existing.progressive
                        }
                        videoBuckets[resP] = existing.copy(
                            maxHeightRaw = maxOf(existing.maxHeightRaw, h),
                            fps = bestFps,
                            sizeBytes = bestSize,
                            progressive = bestProg
                        )
                    }
                }

                // Audio-only stream detection
                val isAudioOnlyStream = acodec.isNotBlank() && acodec != "none" && (vcodec.isBlank() || vcodec == "none")
                if (isAudioOnlyStream) {
                    val abr = f.optDouble("abr", f.optDouble("tbr", 0.0))
                    if (abr >= bestAudioAbr) {
                        bestAudioAbr = abr
                        if (size > 0L) bestAudioSize = size
                        if (directUrl.startsWith("http")) {
                            bestAudio = DirectCandidate(directUrl, ext.ifBlank { "m4a" }, size, abr, headers, protocol)
                        }
                    }
                }
            }
        }

        val options = mutableListOf<MediaFormatOption>()

        // Sort ALL discovered video resolutions from highest to lowest
        for (bucket in videoBuckets.values.sortedByDescending { it.resolutionP }) {
            val resP = bucket.resolutionP
            val prog = bucket.progressive
            val totalEst = (bucket.sizeBytes + (if (prog == null) (bestAudioSize ?: 0L) else 0L)).takeIf { it > 0L }
                ?: prog?.size?.takeIf { it > 0L }
            val fpsTag = if (bucket.fps >= 50) "${bucket.fps}" else ""
            val selector = "bestvideo[height<=${bucket.maxHeightRaw}][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=${bucket.maxHeightRaw}]+bestaudio/best[height<=${bucket.maxHeightRaw}]/best"
            options.add(
                MediaFormatOption(
                    formatId = "video_${resP}p",
                    label = if (prog != null) "${resP}p${fpsTag} · MP4" else "${resP}p${fpsTag} · HD MP4",
                    extension = "mp4",
                    isAudioOnly = false,
                    approximateSizeBytes = totalEst,
                    height = resP,
                    ytdlpFormatSelector = selector,
                    directUrl = prog?.url,
                    httpHeaders = prog?.headers.orEmpty(),
                    cookies = pageCookies,
                    protocol = prog?.protocol,
                    requiresMergeOrTranscode = (prog == null)
                )
            )
        }

        if (options.isEmpty()) {
            options.add(
                MediaFormatOption(
                    formatId = "video_best",
                    label = "Best Quality · MP4",
                    extension = "mp4",
                    isAudioOnly = false,
                    ytdlpFormatSelector = "bestvideo+bestaudio/best",
                    requiresMergeOrTranscode = true
                )
            )
        }

        val abrSuffix = if (bestAudioAbr > 0.0) " · ${bestAudioAbr.toInt()} kbps" else ""
        val audioM4aDirect = bestAudio?.takeIf { it.ext == "m4a" || it.ext == "mp4" }
        options.add(
            MediaFormatOption(
                formatId = "audio_m4a",
                label = "M4A Audio$abrSuffix",
                extension = "m4a",
                isAudioOnly = true,
                approximateSizeBytes = bestAudioSize,
                audioExtractFormat = "m4a",
                directUrl = audioM4aDirect?.url,
                httpHeaders = audioM4aDirect?.headers.orEmpty(),
                cookies = pageCookies,
                protocol = audioM4aDirect?.protocol,
                requiresMergeOrTranscode = (audioM4aDirect == null)
            )
        )
        options.add(
            MediaFormatOption(
                formatId = "audio_mp3",
                label = "MP3 Audio$abrSuffix",
                extension = "mp3",
                isAudioOnly = true,
                approximateSizeBytes = bestAudioSize,
                audioExtractFormat = "mp3",
                requiresMergeOrTranscode = true
            )
        )
        val audioOpusDirect = bestAudio?.takeIf { it.ext == "opus" || it.ext == "webm" }
        options.add(
            MediaFormatOption(
                formatId = "audio_opus",
                label = "Opus Audio$abrSuffix",
                extension = "opus",
                isAudioOnly = true,
                approximateSizeBytes = bestAudioSize,
                audioExtractFormat = "opus",
                directUrl = audioOpusDirect?.url,
                httpHeaders = audioOpusDirect?.headers.orEmpty(),
                cookies = pageCookies,
                protocol = audioOpusDirect?.protocol,
                requiresMergeOrTranscode = (audioOpusDirect == null)
            )
        )

        return options
    }

    private fun parseHeaders(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val map = linkedMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optString(k, "")
            if (k.isNotBlank() && v.isNotBlank()) map[k] = v
        }
        return map
    }

    private fun friendlyError(raw: String, url: String, jsEngineUsed: Boolean, ytVer: String): String {
        val lower = raw.lowercase()
        val site = SmartLinkDetector.siteLabel(url)
        return when {
            lower.contains("403") || lower.contains("forbidden") ->
                "$site refused download (403) after auto-retry (yt-dlp $ytVer). Try updating yt-dlp in Settings."
            lower.contains("sign in to confirm") || lower.contains("login required") || lower.contains("cookies") ->
                "$site requires sign-in for this link. Try a public link."
            lower.contains("private") || lower.contains("members-only") ->
                "This $site video is private or restricted."
            lower.contains("age") && lower.contains("confirm") ->
                "This $site video is age-restricted."
            lower.contains("video unavailable") || lower.contains("not available") ->
                "This $site video is unavailable or deleted."
            lower.contains("unsupported url") ->
                "This link is not supported directly. Try opening it in the Browser tab."
            lower.contains("no video formats") ->
                "No downloadable video format was found on this $site post."
            SmartLinkDetector.isYouTube(url) && !jsEngineUsed ->
                "YouTube JS engine or yt-dlp ($ytVer) needs an update in Settings."
            raw.isBlank() ->
                "Could not read this $site link. Try updating yt-dlp in Settings."
            else -> raw.lineSequence().lastOrNull { it.isNotBlank() }?.take(180)
                ?: "Could not read this link. Try updating yt-dlp in Settings."
        }
    }

    private fun isOffline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return true
        val caps = cm.getNetworkCapabilities(net) ?: return true
        return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
