package com.vmapps.downloader.data.stats

import com.vmapps.downloader.data.model.DownloadState
import com.vmapps.downloader.data.model.TransferItem

data class DownloadStats(
    val totalItems: Int = 0,
    val finishedCount: Int = 0,
    val activeCount: Int = 0,
    val errorCount: Int = 0,
    val totalDownloadedBytes: Long = 0L
)

object DownloadStatsCalculator {
    fun compute(items: List<TransferItem>): DownloadStats {
        var finished = 0
        var active = 0
        var errors = 0
        var bytes = 0L

        for (item in items) {
            bytes += item.downloadedBytes.coerceAtLeast(0L)
            when (item.state) {
                DownloadState.FINISHED -> finished++
                DownloadState.QUEUED,
                DownloadState.RESOLVING,
                DownloadState.DOWNLOADING,
                DownloadState.VERIFYING -> active++
                DownloadState.ERROR,
                DownloadState.NEEDS_LINK -> errors++
                DownloadState.PAUSED -> Unit
            }
        }

        return DownloadStats(
            totalItems = items.size,
            finishedCount = finished,
            activeCount = active,
            errorCount = errors,
            totalDownloadedBytes = bytes
        )
    }
}
