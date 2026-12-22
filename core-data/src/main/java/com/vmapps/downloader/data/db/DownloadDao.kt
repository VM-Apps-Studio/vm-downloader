package com.vmapps.downloader.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE state IN ('QUEUED', 'RESOLVING', 'DOWNLOADING')")
    suspend fun getActiveDownloads(): List<DownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadEntity)

    @Query("UPDATE downloads SET state = :state, blockReason = :blockReason, speedBytesPerSec = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateState(id: String, state: String, blockReason: String, updatedAt: Long)

    @Query("UPDATE downloads SET downloadedBytes = :downloaded, totalBytes = :total, speedBytesPerSec = :speed, state = :state, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateProgress(id: String, downloaded: Long, total: Long, speed: Long, state: String, updatedAt: Long)

    @Query("UPDATE downloads SET url = :newUrl, state = :state, errorHint = NULL, updatedAt = :updatedAt WHERE id = :id")
    suspend fun replaceUrl(id: String, newUrl: String, state: String, updatedAt: Long)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)
}
