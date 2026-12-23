package com.vmapps.downloader.engine

import org.json.JSONObject

data class TorrentStartResult(
    val ok: Boolean,
    val id: Long,
    val name: String,
    val error: String
)

data class TorrentStatusSnapshot(
    val found: Boolean,
    val state: String,
    val name: String,
    val progressBytes: Long,
    val totalBytes: Long,
    val speedBps: Long,
    val peers: Long,
    val error: String
)

object RustCoreBridge {

    val isNativeLoaded: Boolean = runCatching {
        System.loadLibrary("vm_core")
        true
    }.getOrDefault(false)

    private external fun nativeEngineVersion(): String
    private external fun nativeParseMagnetName(magnet: String): String
    private external fun nativeIsAdBlocked(url: String): Boolean
    private external fun nativeStartTorrent(magnet: String, outputDir: String): String
    private external fun nativeTorrentStatus(id: Long): String
    private external fun nativePauseTorrent(id: Long): Boolean
    private external fun nativeResumeTorrent(id: Long): Boolean
    private external fun nativeRemoveTorrent(id: Long, deleteFiles: Boolean): Boolean

    fun engineStatus(): String = if (isNativeLoaded) {
        runCatching { nativeEngineVersion() }.getOrDefault("VM Rust Core active (arm64-v8a)")
    } else {
        "Kotlin Engine active (Rust torrent engine not bundled)"
    }

    fun parseMagnetDisplayName(magnetUrl: String): String {
        val raw = if (isNativeLoaded) {
            runCatching { nativeParseMagnetName(magnetUrl) }.getOrDefault("")
        } else {
            ""
        }.ifBlank {
            magnetUrl
                .substringAfter("dn=", "torrent-download")
                .substringBefore('&')
        }
        val decoded = runCatching { java.net.URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw.replace('+', ' '))
        return decoded.trim().ifBlank { "torrent-download" }
    }

    fun isAdBlocked(url: String): Boolean {
        if (isNativeLoaded) {
            runCatching { return nativeIsAdBlocked(url) }
        }
        return SimpleAdBlocker.isBlocked(url)
    }

    fun startTorrent(magnet: String, outputDir: String): TorrentStartResult {
        if (!isNativeLoaded) {
            return TorrentStartResult(false, -1L, parseMagnetDisplayName(magnet), "Native Rust torrent engine is not loaded.")
        }
        return runCatching {
            val raw = nativeStartTorrent(magnet, outputDir)
            val o = JSONObject(raw)
            TorrentStartResult(
                ok = o.optBoolean("ok", false),
                id = o.optLong("id", -1L),
                name = o.optString("name", parseMagnetDisplayName(magnet)),
                error = o.optString("error", "")
            )
        }.getOrElse { err ->
            TorrentStartResult(false, -1L, parseMagnetDisplayName(magnet), err.localizedMessage ?: "Torrent start error")
        }
    }

    fun getTorrentStatus(id: Long): TorrentStatusSnapshot? {
        if (!isNativeLoaded || id < 0L) return null
        return runCatching {
            val o = JSONObject(nativeTorrentStatus(id))
            TorrentStatusSnapshot(
                found = o.optBoolean("found", false),
                state = o.optString("state", "MISSING"),
                name = o.optString("name", ""),
                progressBytes = o.optLong("progressBytes", 0L),
                totalBytes = o.optLong("totalBytes", 0L),
                speedBps = o.optLong("speedBps", 0L),
                peers = o.optLong("peers", 0L),
                error = o.optString("error", "")
            )
        }.getOrNull()
    }

    fun pauseTorrent(id: Long): Boolean = isNativeLoaded && runCatching { nativePauseTorrent(id) }.getOrDefault(false)
    fun resumeTorrent(id: Long): Boolean = isNativeLoaded && runCatching { nativeResumeTorrent(id) }.getOrDefault(false)
    fun removeTorrent(id: Long, deleteFiles: Boolean = false): Boolean =
        isNativeLoaded && runCatching { nativeRemoveTorrent(id, deleteFiles) }.getOrDefault(false)
}
