package com.vmapps.downloader.engine

import android.content.Context
import android.os.Environment
import com.vmapps.downloader.data.db.DownloadDao
import com.vmapps.downloader.data.db.DownloadEntity
import com.vmapps.downloader.data.model.DownloadState
import com.vmapps.downloader.data.model.DownloadType
import com.vmapps.downloader.data.model.TransferItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class NativeTorrentManager(
    private val context: Context,
    private val dao: DownloadDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeHandles = ConcurrentHashMap<String, Long>()
    private val pollJobs = ConcurrentHashMap<String, Job>()
    private val pausedIds = ConcurrentHashMap.newKeySet<String>()

    private fun torrentOutputDir(): File {
        val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val dir = File(publicDownloads, "VMDownloader/Torrents").apply { mkdirs() }
        return if (dir.exists() && dir.canWrite()) {
            dir
        } else {
            File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir, "VMDownloader/Torrents").apply { mkdirs() }
        }
    }

    suspend fun enqueueTorrentFile(transferId: String, localTorrentPath: String, displayName: String): Result<String> = withContext(Dispatchers.IO) {
        pausedIds.remove(transferId)
        val outDir = torrentOutputDir()
        val cleanName = displayName.removeSuffix(".torrent").removeSuffix(".TORRENT").ifBlank { "torrent-download" }
        val baseItem = TransferItem(
            id = transferId,
            url = localTorrentPath,
            fileName = cleanName,
            savePath = outDir.absolutePath,
            type = DownloadType.TORRENT_MAGNET,
            state = DownloadState.QUEUED,
            errorHint = "Loading .torrent metadata..."
        )
        dao.upsert(DownloadEntity.fromDomain(baseItem))

        val res = RustCoreBridge.startTorrent(localTorrentPath, outDir.absolutePath)
        if (!res.ok) {
            dao.upsert(
                DownloadEntity.fromDomain(
                    baseItem.copy(
                        state = DownloadState.ERROR,
                        errorHint = res.error.ifBlank { "Could not start .torrent file" },
                        updatedAt = System.currentTimeMillis()
                    )
                )
            )
            return@withContext Result.failure(IllegalStateException(res.error.ifBlank { "Could not start .torrent file" }))
        }

        val resolvedName = res.name.ifBlank { cleanName }
        activeHandles[transferId] = res.id
        dao.upsert(
            DownloadEntity.fromDomain(
                baseItem.copy(
                    fileName = resolvedName,
                    state = DownloadState.DOWNLOADING,
                    errorHint = "Connecting to BitTorrent peers...",
                    updatedAt = System.currentTimeMillis()
                )
            )
        )
        startPolling(transferId, res.id, localTorrentPath, resolvedName, outDir.absolutePath)
        Result.success(resolvedName)
    }

    suspend fun enqueueMagnet(transferId: String, magnetUrl: String): Result<String> = withContext(Dispatchers.IO) {
        pausedIds.remove(transferId)
        val outDir = torrentOutputDir()
        val displayName = RustCoreBridge.parseMagnetDisplayName(magnetUrl)
        val baseItem = TransferItem(
            id = transferId,
            url = magnetUrl,
            fileName = displayName,
            savePath = outDir.absolutePath,
            type = DownloadType.TORRENT_MAGNET,
            state = DownloadState.QUEUED,
            errorHint = "Connecting to BitTorrent peers..."
        )
        dao.upsert(DownloadEntity.fromDomain(baseItem))

        val res = RustCoreBridge.startTorrent(magnetUrl, outDir.absolutePath)
        if (!res.ok) {
            dao.upsert(
                DownloadEntity.fromDomain(
                    baseItem.copy(
                        state = DownloadState.ERROR,
                        errorHint = res.error.ifBlank { "Could not start torrent" },
                        updatedAt = System.currentTimeMillis()
                    )
                )
            )
            return@withContext Result.failure(IllegalStateException(res.error.ifBlank { "Could not start torrent" }))
        }

        val resolvedName = res.name.ifBlank { displayName }
        activeHandles[transferId] = res.id
        dao.upsert(
            DownloadEntity.fromDomain(
                baseItem.copy(
                    fileName = resolvedName,
                    state = DownloadState.DOWNLOADING,
                    errorHint = "Fetching metadata from DHT/peers...",
                    updatedAt = System.currentTimeMillis()
                )
            )
        )
        startPolling(transferId, res.id, magnetUrl, resolvedName, outDir.absolutePath)
        Result.success(resolvedName)
    }

    private fun startPolling(transferId: String, handleId: Long, magnetUrl: String, initialName: String, outDir: String) {
        pollJobs[transferId]?.cancel()
        pollJobs[transferId] = scope.launch {
            while (isActive) {
                delay(1000L)
                val snap = RustCoreBridge.getTorrentStatus(handleId) ?: continue
                if (!snap.found) break

                // Prevent stale poll snapshots from overwriting an instant Pause tap
                val isLocallyPaused = pausedIds.contains(transferId)
                val state = when {
                    snap.state == "FINISHED" -> DownloadState.FINISHED
                    isLocallyPaused || snap.state == "PAUSED" -> DownloadState.PAUSED
                    snap.state == "ERROR" -> DownloadState.ERROR
                    else -> DownloadState.DOWNLOADING
                }
                val speed = if (state == DownloadState.PAUSED) 0L else snap.speedBps
                val hint = when {
                    snap.error.isNotBlank() -> snap.error
                    state == DownloadState.FINISHED -> "Completed (seeding stopped)"
                    state == DownloadState.PAUSED -> "Paused"
                    snap.state == "INITIALIZING" -> "Finding peers..."
                    state == DownloadState.DOWNLOADING -> "Peers: ${snap.peers}"
                    else -> null
                }
                val name = snap.name.ifBlank { initialName }
                dao.upsert(
                    DownloadEntity.fromDomain(
                        TransferItem(
                            id = transferId,
                            url = magnetUrl,
                            fileName = name,
                            savePath = outDir,
                            type = DownloadType.TORRENT_MAGNET,
                            state = state,
                            downloadedBytes = snap.progressBytes,
                            totalBytes = snap.totalBytes,
                            speedBytesPerSec = speed,
                            errorHint = hint,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                )
                if (state == DownloadState.FINISHED) {
                    // Automatically stop seeding once download reaches 100%
                    runCatching { RustCoreBridge.pauseTorrent(handleId) }
                    pausedIds.remove(transferId)
                    break
                }
                if (state == DownloadState.ERROR) {
                    pausedIds.remove(transferId)
                    break
                }
            }
        }
    }

    fun isManaged(transferId: String): Boolean = activeHandles.containsKey(transferId)

    suspend fun pause(transferId: String) = withContext(Dispatchers.IO) {
        pausedIds.add(transferId)
        val now = System.currentTimeMillis()
        // Immediately reflect PAUSED in Room DB so the UI button responds instantly
        dao.getById(transferId)?.let { entity ->
            dao.upsert(
                entity.copy(
                    state = DownloadState.PAUSED.name,
                    speedBytesPerSec = 0L,
                    errorHint = "Paused",
                    updatedAt = now
                )
            )
        }
        val hid = activeHandles[transferId]
        if (hid != null) {
            RustCoreBridge.pauseTorrent(hid)
        }
    }

    suspend fun resume(transferId: String, magnetUrl: String) = withContext(Dispatchers.IO) {
        pausedIds.remove(transferId)
        val now = System.currentTimeMillis()
        // Immediately reflect DOWNLOADING in Room DB
        val existing = dao.getById(transferId)
        if (existing != null) {
            dao.upsert(
                existing.copy(
                    state = DownloadState.DOWNLOADING.name,
                    errorHint = "Resuming...",
                    updatedAt = now
                )
            )
        }
        val hid = activeHandles[transferId]
        if (hid != null) {
            val ok = RustCoreBridge.resumeTorrent(hid)
            if (!ok) {
                enqueueMagnet(transferId, magnetUrl)
            } else if (pollJobs[transferId]?.isActive != true) {
                val outDir = existing?.savePath?.ifBlank { torrentOutputDir().absolutePath } ?: torrentOutputDir().absolutePath
                val name = existing?.fileName ?: RustCoreBridge.parseMagnetDisplayName(magnetUrl)
                startPolling(transferId, hid, magnetUrl, name, outDir)
            }
        } else {
            enqueueMagnet(transferId, magnetUrl)
        }
    }

    suspend fun remove(transferId: String, deleteFiles: Boolean = false) = withContext(Dispatchers.IO) {
        pausedIds.remove(transferId)
        pollJobs.remove(transferId)?.cancel()
        val hid = activeHandles.remove(transferId)
        if (hid != null) {
            RustCoreBridge.removeTorrent(hid, deleteFiles)
        }
    }
}
