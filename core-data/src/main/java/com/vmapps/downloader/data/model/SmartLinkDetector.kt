package com.vmapps.downloader.data.model

import java.net.URI
import java.util.Locale

object SmartLinkDetector {

    private val videoHosts = setOf(
        "youtube.com", "www.youtube.com", "youtu.be", "m.youtube.com",
        "instagram.com", "www.instagram.com",
        "x.com", "twitter.com", "mobile.twitter.com",
        "tiktok.com", "www.tiktok.com", "vm.tiktok.com",
        "facebook.com", "www.facebook.com", "fb.watch",
        "reddit.com", "www.reddit.com", "v.redd.it"
    )

    private val cloudHosts = setOf(
        "drive.google.com", "mediafire.com", "www.mediafire.com",
        "1drv.ms", "onedrive.live.com"
    )

    private val audioExtensions = setOf("mp3", "m4a", "opus", "ogg", "flac", "wav", "aac")
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
    private val videoExtensions = setOf("mp4", "mkv", "webm", "mov", "avi", "m3u8", "mpd")

    fun detect(rawInput: String): DownloadType {
        val trimmed = rawInput.trim()
        if (trimmed.startsWith("magnet:", ignoreCase = true)) {
            return DownloadType.TORRENT_MAGNET
        }

        val host = runCatching { URI(trimmed).host?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        val path = runCatching { URI(trimmed).path?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        val ext = path.substringAfterLast('.', "")

        return when {
            cloudHosts.any { host == it || host.endsWith(".$it") } -> DownloadType.CLOUD_LINK
            videoHosts.any { host == it || host.endsWith(".$it") } -> DownloadType.VIDEO
            ext in audioExtensions -> DownloadType.AUDIO
            ext in imageExtensions -> DownloadType.IMAGE
            ext in videoExtensions -> DownloadType.VIDEO
            else -> DownloadType.FILE
        }
    }

    fun isValidLink(rawInput: String): Boolean {
        val trimmed = rawInput.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("magnet:?", ignoreCase = true)
    }

    fun suggestFileName(url: String, type: DownloadType): String {
        if (type == DownloadType.TORRENT_MAGNET) return "magnet-transfer"
        val path = runCatching { URI(url).path }.getOrNull().orEmpty()
        val candidate = path.substringAfterLast('/').substringBefore('?').trim()
        if (candidate.isNotBlank() && candidate.contains('.')) {
            return candidate.replace(Regex("[\\/:*?\"<>|]"), "_")
        }
        val ts = System.currentTimeMillis()
        return when (type) {
            DownloadType.VIDEO -> "vm_video_$ts.mp4"
            DownloadType.AUDIO -> "vm_audio_$ts.m4a"
            DownloadType.IMAGE -> "vm_image_$ts.jpg"
            else -> "vm_file_$ts.bin"
        }
    }
}
