package com.vmapps.downloader.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.vmapps.downloader.data.model.BlockReason
import com.vmapps.downloader.data.model.DownloadState
import com.vmapps.downloader.data.model.DownloadType
import com.vmapps.downloader.data.model.TransferItem

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val url: String,
    val fileName: String,
    val savePath: String,
    val type: String,
    val state: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val blockReason: String,
    val errorHint: String?,
    val createdAt: Long,
    val updatedAt: Long
) {
    fun toDomain(): TransferItem = TransferItem(
        id = id,
        url = url,
        fileName = fileName,
        savePath = savePath,
        type = runCatching { DownloadType.valueOf(type) }.getOrDefault(DownloadType.FILE),
        state = runCatching { DownloadState.valueOf(state) }.getOrDefault(DownloadState.PAUSED),
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes,
        speedBytesPerSec = speedBytesPerSec,
        blockReason = runCatching { BlockReason.valueOf(blockReason) }.getOrDefault(BlockReason.NONE),
        errorHint = errorHint,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    companion object {
        fun fromDomain(item: TransferItem): DownloadEntity = DownloadEntity(
            id = item.id,
            url = item.url,
            fileName = item.fileName,
            savePath = item.savePath,
            type = item.type.name,
            state = item.state.name,
            downloadedBytes = item.downloadedBytes,
            totalBytes = item.totalBytes,
            speedBytesPerSec = item.speedBytesPerSec,
            blockReason = item.blockReason.name,
            errorHint = item.errorHint,
            createdAt = item.createdAt,
            updatedAt = item.updatedAt
        )
    }
}
