package com.vmapps.downloader.engine

data class MediaFormatOption(
    val formatId: String,
    val label: String,
    val extension: String,
    val isAudioOnly: Boolean,
    val approximateSizeBytes: Long? = null,
    val height: Int? = null,
    val ytdlpFormatSelector: String = formatId,
    val audioExtractFormat: String? = null
)

data class MediaProbeResult(
    val url: String,
    val title: String,
    val uploader: String = "",
    val durationSec: Long = 0L,
    val isVideoSite: Boolean = true,
    val formats: List<MediaFormatOption> = emptyList()
)

interface VideoExtractorBridge {
    suspend fun fetchFormats(pageUrl: String): Result<List<MediaFormatOption>>
}
