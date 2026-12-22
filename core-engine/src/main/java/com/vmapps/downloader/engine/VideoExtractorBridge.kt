package com.vmapps.downloader.engine

/**
 * Contract for yt-dlp + QuickJS video/audio extraction (YouTube, Instagram, X, etc.).
 * Hooked cleanly so youtubedl-android 0.18.1 can be attached without changing UI or DB layers.
 */
data class MediaFormatOption(
    val formatId: String,
    val label: String,
    val extension: String,
    val isAudioOnly: Boolean,
    val approximateSizeBytes: Long? = null
)

interface VideoExtractorBridge {
    suspend fun fetchFormats(pageUrl: String): Result<List<MediaFormatOption>>
}
