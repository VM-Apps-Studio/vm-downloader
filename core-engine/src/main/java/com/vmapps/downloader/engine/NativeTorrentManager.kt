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

    private fun torrentOutputDir(): File {
        val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val dir = File(publicDownloads, "VMDownloader/Torrents").apply { mkdirs() }
        return if (dir.exists() && dir.canWrite()) {
            dir
        } else {
            File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir, "VMDownloader/Torrents").apply { mkdirs() }
        }
    }

    suspend fun enqueueMagnet(transferId: String, magnetUrl: String): Result<String> = withContext(Dispatchers.IO) {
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

                val state = when (snap.state) {
                    "FINISHED" -> DownloadState.FINISHED
                    "PAUSED" -> DownloadState.PAUSED
                    "ERROR" -> DownloadState.ERROR
                    else -> DownloadState.DOWNLOADING
                }
                val hint = when {
                    snap.error.isNotBlank() -> snap.error
                    state == DownloadState.FINISHED -> "Saved in VMDownloader/Torrents"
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
                            speedBytesPerSec = snap.speedBps,
                            errorHint = hint,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                )
                if (state == DownloadState.FINISHED || state == DownloadState.ERROR) {
                    break
                }
            }
        }
    }

    fun isManaged(transferId: String): Boolean = activeHandles.containsKey(transferId)

    fun pause(transferId: String) {
        val hid = activeHandles[transferId] ?: return
        RustCoreBridge.pauseTorrent(hid)
    }

    fun resume(transferId: String, magnetUrl: String) {
        val hid = activeHandles[transferId]
        if (hid != null) {
            RustCoreBridge.resumeTorrent(hid)
        } else {
            scope.launch { enqueueMagnet(transferId, magnetUrl) }
        }
    }

    fun remove(transferId: String, deleteFiles: Boolean = false) {
        pollJobs.remove(transferId)?.cancel()
        val hid = activeHandles.remove(transferId) ?: return
        RustCoreBridge.removeTorrent(hid, deleteFiles)
    }
}
