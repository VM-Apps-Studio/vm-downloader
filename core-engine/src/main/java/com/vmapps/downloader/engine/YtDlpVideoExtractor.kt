package com.vmapps.downloader.engine

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import com.vmapps.downloader.data.model.DownloadType
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.mapper.VideoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

object YtDlpRuntime {
    @Volatile
    private var initialized = false

    fun ensureInitialized(context: Context): Result<Unit> {
        if (initialized) return Result.success(Unit)
        return synchronized(this) {
            if (initialized) return@synchronized Result.success(Unit)
            runCatching {
                YoutubeDL.getInstance().init(context.applicationContext)
                runCatching { FFmpeg.getInstance().init(context.applicationContext) }
                initialized = true
            }
        }
    }
}

class YtDlpVideoExtractor(private val context: Context? = null) : VideoExtractorBridge {

    override suspend fun fetchFormats(pageUrl: String): Result<List<MediaFormatOption>> =
        probeMedia(pageUrl).map { it.formats }

    suspend fun probeMedia(pageUrl: String): Result<MediaProbeResult> =
        withContext(Dispatchers.IO) {
            val ctx = context ?: return@withContext Result.failure(
                IllegalStateException("Context required to extract video formats")
            )
            YtDlpRuntime.ensureInitialized(ctx).getOrElse { err ->
                return@withContext Result.failure(
                    IllegalStateException("Video engine failed to initialize: ${err.javaClass.simpleName}: ${err.message}")
                )
            }

            runCatching {
                val request = YoutubeDLRequest(pageUrl.trim()).apply {
                    addOption("--no-playlist")
                }
                val info: VideoInfo = YoutubeDL.getInstance().getInfo(request)
                val options = buildFormatOptions(info)

                MediaProbeResult(
                    url = pageUrl.trim(),
                    title = info.title?.takeIf { it.isNotBlank() } ?: "video_${System.currentTimeMillis()}",
                    uploader = info.uploader.orEmpty(),
                    durationSec = info.duration.toLong().coerceAtLeast(0L),
                    isVideoSite = true,
                    formats = options
                )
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
            IllegalStateException("Context required to download video")
        )
        YtDlpRuntime.ensureInitialized(ctx).getOrElse { return@withContext Result.failure(it) }

        runCatching {
            val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val baseDir = File(publicDownloads, "VMDownloader").apply {
                if (!exists() && !mkdirs()) {
                    // Fallback to app external dir if public dir cannot be created
                }
            }
            val safeBase = if (baseDir.exists() && baseDir.canWrite()) {
                baseDir
            } else {
                File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ctx.filesDir, "VMDownloader").apply { mkdirs() }
            }

            val mediaType = if (option.isAudioOnly) DownloadType.AUDIO else DownloadType.VIDEO
            val targetDir = SortByTypeManager.resolveTargetDirectory(safeBase, "x.${option.extension}", mediaType, sortByType)
            val safeTitle = title.replace(Regex("[\\/:*?\"<>|]"), "_").take(80).ifBlank { "vm_media_${System.currentTimeMillis()}" }

            val request = YoutubeDLRequest(pageUrl.trim()).apply {
                addOption("--no-playlist")
                addOption("--no-mtime")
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
    }

    fun cancel(processId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
    }

    private fun buildFormatOptions(info: VideoInfo): List<MediaFormatOption> {
        val rawFormats = info.formats.orEmpty()
        val videoHeights = rawFormats
            .filter { (it.vcodec != null && it.vcodec != "none") && it.height > 0 }
            .groupBy { it.height }
            .toSortedMap(compareByDescending { it })

        val result = mutableListOf<MediaFormatOption>()

        for ((height, list) in videoHeights) {
            if (height !in setOf(2160, 1440, 1080, 720, 480, 360, 240, 144)) continue
            val bestVideo = list.maxByOrNull { (it.fileSize.takeIf { s -> s > 0 } ?: it.fileSizeApproximate) }
            val size = bestVideo?.let { it.fileSize.takeIf { s -> s > 0L } ?: it.fileSizeApproximate.takeIf { s -> s > 0L } }
            val selector = "bestvideo[height<=$height][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=$height]+bestaudio/best[height<=$height]/best"
            result.add(
                MediaFormatOption(
                    formatId = "video_${height}p",
                    label = "Video · ${height}p (MP4)",
                    extension = "mp4",
                    isAudioOnly = false,
                    approximateSizeBytes = size,
                    height = height,
                    ytdlpFormatSelector = selector
                )
            )
        }

        if (result.isEmpty()) {
            result.add(
                MediaFormatOption(
                    formatId = "video_best",
                    label = "Video · Best Quality (MP4)",
                    extension = "mp4",
                    isAudioOnly = false,
                    ytdlpFormatSelector = "bestvideo+bestaudio/best"
                )
            )
        }

        val bestAudio = rawFormats
            .filter { (it.acodec != null && it.acodec != "none") && (it.vcodec == null || it.vcodec == "none") }
            .maxByOrNull { it.abr }
        val audioSize = bestAudio?.let { it.fileSize.takeIf { s -> s > 0L } ?: it.fileSizeApproximate.takeIf { s -> s > 0L } }
        val abrLabel = bestAudio?.abr?.takeIf { it > 0 }?.let { " · ${it.toInt()} kbps" }.orEmpty()

        result.add(
            MediaFormatOption(
                formatId = "audio_mp3",
                label = "Audio · MP3$abrLabel",
                extension = "mp3",
                isAudioOnly = true,
                approximateSizeBytes = audioSize,
                audioExtractFormat = "mp3"
            )
        )
        result.add(
            MediaFormatOption(
                formatId = "audio_m4a",
                label = "Audio · M4A$abrLabel",
                extension = "m4a",
                isAudioOnly = true,
                approximateSizeBytes = audioSize,
                audioExtractFormat = "m4a"
            )
        )
        result.add(
            MediaFormatOption(
                formatId = "audio_opus",
                label = "Audio · Opus$abrLabel",
                extension = "opus",
                isAudioOnly = true,
                approximateSizeBytes = audioSize,
                audioExtractFormat = "opus"
            )
        )

        return result.sortedWith(compareBy<MediaFormatOption> { it.isAudioOnly }.thenByDescending { it.height ?: 0 })
    }
}
