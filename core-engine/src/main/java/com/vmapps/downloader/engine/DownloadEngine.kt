package com.vmapps.downloader.engine

import com.vmapps.downloader.data.model.SpaceCheckResult
import com.vmapps.downloader.data.model.TransferItem
import kotlinx.coroutines.flow.Flow

/**
 * Clean engine boundary for VM Downloader.
 * Phase 1 uses HttpDownloadEngine (Kotlin + OkHttp).
 * Phase 3 can plug in a Rust Core (librqbit, adblock-rust, mp3lame-sys) without changing any UI screen.
 */
interface DownloadEngine {
    fun observeTransfers(): Flow<List<TransferItem>>
    suspend fun enqueue(url: String, customFileName: String? = null): TransferItem
    suspend fun pause(id: String)
    suspend fun resume(id: String)
    suspend fun pauseAll(userInitiated: Boolean = true)
    suspend fun resumeAll()
    suspend fun replaceExpiredLink(id: String, newUrl: String)
    suspend fun remove(id: String, deleteFile: Boolean = false)
    fun checkStorageSpace(requiredBytes: Long): SpaceCheckResult
}
