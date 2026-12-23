package com.vmapps.downloader.data.model

import java.net.URI
import java.util.Locale

object SmartLinkDetector {

    private val videoHosts = setOf(
        "youtube.com", "www.youtube.com", "youtu.be", "m.youtube.com", "music.youtube.com",
        "instagram.com", "www.instagram.com",
        "facebook.com", "www.facebook.com", "m.facebook.com", "web.facebook.com", "fb.watch",
        "x.com", "twitter.com", "mobile.twitter.com",
        "tiktok.com", "www.tiktok.com", "vm.tiktok.com", "vt.tiktok.com",
        "reddit.com", "www.reddit.com", "old.reddit.com", "v.redd.it",
        "vimeo.com", "www.vimeo.com",
        "twitch.tv", "clips.twitch.tv",
        "streamable.com", "tumblr.com", "linkedin.com", "rumble.com",
        "bilibili.com", "b23.tv",
        "jiosaavn.com", "saavn.com", "soundcloud.com", "on.soundcloud.com",
        "bandcamp.com", "audiomack.com",
        "snapchat.com", "story.snapchat.com",
        "pinterest.com", "pin.it", "bsky.app",
        "vk.com", "vk.ru", "vkvideo.ru", "flickr.com"
    )

    private val musicHosts = setOf(
        "music.youtube.com", "jiosaavn.com", "saavn.com",
        "soundcloud.com", "on.soundcloud.com", "bandcamp.com", "audiomack.com"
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
        val uri = runCatching { URI(trimmed) }.getOrNull()
        val host = uri?.host?.lowercase(Locale.ROOT).orEmpty()
        val path = uri?.path?.lowercase(Locale.ROOT).orEmpty()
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

    fun isYouTube(url: String): Boolean {
        val host = runCatching { URI(url.trim()).host?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        return host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")
    }

    fun isYouTubePlaylist(url: String): Boolean {
        if (!isYouTube(url)) return false
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        val path = uri.path.orEmpty().lowercase(Locale.ROOT)
        val query = uri.rawQuery.orEmpty()
        val listId = query.split('&')
            .firstOrNull { it.startsWith("list=", ignoreCase = true) }
            ?.substringAfter('=')
            .orEmpty()
        return path.contains("/playlist") || (listId.isNotBlank() && !listId.startsWith("RD"))
    }

    fun isInstagram(url: String): Boolean {
        val host = runCatching { URI(url.trim()).host?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        return host == "instagram.com" || host.endsWith(".instagram.com")
    }

    fun isPinterest(url: String): Boolean {
        val host = runCatching { URI(url.trim()).host?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        return host == "pin.it" || host == "pinterest.com" || host.endsWith(".pinterest.com")
    }

    fun isMusicSite(url: String): Boolean {
        val host = runCatching { URI(url.trim()).host?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        return musicHosts.any { host == it || host.endsWith(".$it") }
    }

    fun siteLabel(url: String): String {
        val host = runCatching { URI(url.trim()).host?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        return when {
            isYouTube(url) -> "YouTube"
            isInstagram(url) -> "Instagram"
            host.contains("facebook") || host == "fb.watch" -> "Facebook"
            host == "x.com" || host.contains("twitter") -> "X / Twitter"
            host.contains("tiktok") -> "TikTok"
            host.contains("reddit") || host == "v.redd.it" -> "Reddit"
            host.contains("jiosaavn") || host.contains("saavn") -> "JioSaavn"
            host.contains("soundcloud") -> "SoundCloud"
            isPinterest(url) -> "Pinterest"
            else -> host.removePrefix("www.")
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
