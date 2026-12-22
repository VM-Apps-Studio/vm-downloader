package com.vmapps.downloader.data.model

enum class DownloadType {
    FILE,
    VIDEO,
    AUDIO,
    IMAGE,
    CLOUD_LINK,
    TORRENT_MAGNET
}

enum class DownloadState {
    QUEUED,
    RESOLVING,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    FINISHED,
    NEEDS_LINK,
    ERROR
}

enum class BlockReason {
    NONE,
    WIFI_ONLY,
    CHARGING_ONLY,
    OFFLINE,
    STORAGE_FULL,
    USER_PAUSED
}

enum class SpaceCheckResult {
    FITS,
    TIGHT,
    DOESNT_FIT
}

enum class TransferFilter {
    ALL,
    ACTIVE,
    PAUSED,
    FINISHED,
    ERRORS
}

data class TransferItem(
    val id: String,
    val url: String,
    val fileName: String,
    val savePath: String,
    val type: DownloadType,
    val state: DownloadState,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val blockReason: BlockReason = BlockReason.NONE,
    val errorHint: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}
