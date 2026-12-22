package com.vmapps.downloader.engine

import android.content.Context
import android.os.Environment
import com.vmapps.downloader.data.db.AppDatabase
import com.vmapps.downloader.data.db.DownloadEntity
import com.vmapps.downloader.data.model.BlockReason
import com.vmapps.downloader.data.model.DownloadState
import com.vmapps.downloader.data.model.DownloadType
import com.vmapps.downloader.data.model.SmartLinkDetector
import com.vmapps.downloader.data.model.SpaceCheckResult
import com.vmapps.downloader.data.model.TransferItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class HttpDownloadEngine(
    private val context: Context,
    private val database: AppDatabase = AppDatabase.getInstance(context)
) : DownloadEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dao = database.downloadDao()
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val downloadDir: File
        get() {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                "VMDownloader"
            )
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

    override fun observeTransfers(): Flow<List<TransferItem>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun enqueue(url: String, customFileName: String?): TransferItem {
        val cleanUrl = url.trim()
        val type = SmartLinkDetector.detect(cleanUrl)
        val fileName = customFileName?.takeIf { it.isNotBlank() }
            ?: SmartLinkDetector.suggestFileName(cleanUrl, type)
        val id = UUID.randomUUID().toString()
        val targetFile = File(downloadDir, fileName)

        val item = TransferItem(
            id = id,
            url = cleanUrl,
            fileName = fileName,
            savePath = targetFile.absolutePath,
            type = type,
            state = DownloadState.QUEUED
        )
        dao.upsert(DownloadEntity.fromDomain(item))

        if (type == DownloadType.TORRENT_MAGNET) {
            dao.updateState(
                id = id,
                state = DownloadState.PAUSED.name,
                blockReason = BlockReason.NONE.name,
                updatedAt = System.currentTimeMillis()
            )
            return item.copy(state = DownloadState.PAUSED)
        }

        startJob(item)
        return item
    }

    override suspend fun pause(id: String) {
        activeJobs.remove(id)?.cancel()
        dao.updateState(
            id = id,
            state = DownloadState.PAUSED.name,
            blockReason = BlockReason.USER_PAUSED.name,
            updatedAt = System.currentTimeMillis()
        )
    }

    override suspend fun resume(id: String) {
        val entity = dao.getById(id) ?: return
        val item = entity.toDomain().copy(
            state = DownloadState.QUEUED,
            blockReason = BlockReason.NONE,
            errorHint = null
        )
        dao.upsert(DownloadEntity.fromDomain(item))
        startJob(item)
    }

    override suspend fun pauseAll(userInitiated: Boolean) {
        val reason = if (userInitiated) BlockReason.USER_PAUSED else BlockReason.NONE
        val ids = activeJobs.keys.toList()
        ids.forEach { id ->
            activeJobs.remove(id)?.cancel()
            dao.updateState(id, DownloadState.PAUSED.name, reason.name, System.currentTimeMillis())
        }
    }

    override suspend fun resumeAll() {
        val all = dao.getActiveDownloads()
        all.forEach { entity ->
            if (!activeJobs.containsKey(entity.id)) {
                startJob(entity.toDomain())
            }
        }
    }

    override suspend fun replaceExpiredLink(id: String, newUrl: String) {
        dao.replaceUrl(id, newUrl.trim(), DownloadState.QUEUED.name, System.currentTimeMillis())
        resume(id)
    }

    override suspend fun remove(id: String, deleteFile: Boolean) {
        activeJobs.remove(id)?.cancel()
        if (deleteFile) {
            dao.getById(id)?.savePath?.let { path ->
                runCatching {
                    File(path).delete()
                    File("$path.part").delete()
                    File("$path.vmdl.json").delete()
                }
            }
        }
        dao.deleteById(id)
    }

    override fun checkStorageSpace(requiredBytes: Long): SpaceCheckResult =
        StorageAdmission.evaluate(downloadDir, requiredBytes)

    private fun startJob(item: TransferItem) {
        if (activeJobs.containsKey(item.id)) return
        val job = scope.launch {
            runTransfer(item)
        }
        activeJobs[item.id] = job
        job.invokeOnCompletion { activeJobs.remove(item.id) }
    }

    private suspend fun runTransfer(item: TransferItem) {
        val target = File(item.savePath)
        val partFile = File("${item.savePath}.part")
        val existingBytes = if (partFile.exists()) partFile.length() else 0L

        try {
            dao.updateProgress(
                id = item.id,
                downloaded = existingBytes,
                total = item.totalBytes,
                speed = 0L,
                state = DownloadState.DOWNLOADING.name,
                updatedAt = System.currentTimeMillis()
            )

            val requestBuilder = Request.Builder().url(item.url)
            if (existingBytes > 0L) {
                requestBuilder.header("Range", "bytes=$existingBytes-")
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                when (response.code) {
                    401, 403, 410 -> {
                        dao.upsert(
                            DownloadEntity.fromDomain(
                                item.copy(
                                    state = DownloadState.NEEDS_LINK,
                                    errorHint = "Link expired — paste a fresh link to continue",
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                        )
                        return
                    }
                    !in 200..299 -> {
                        dao.upsert(
                            DownloadEntity.fromDomain(
                                item.copy(
                                    state = DownloadState.ERROR,
                                    errorHint = "Server refused the request (${response.code})",
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                        )
                        return
                    }
                }

                val body = response.body ?: error("Empty response body")
                val isPartial = response.code == 206 && existingBytes > 0L
                val totalBytes = if (isPartial) {
                    existingBytes + body.contentLength().coerceAtLeast(0L)
                } else {
                    body.contentLength().takeIf { it > 0L } ?: -1L
                }

                RandomAccessFile(partFile, "rw").use { raf ->
                    var downloaded = if (isPartial) existingBytes else 0L
                    raf.seek(downloaded)
                    val buffer = ByteArray(16 * 1024)
                    val stream = body.byteStream()
                    var lastEmit = System.currentTimeMillis()
                    var bytesSinceEmit = 0L

                    while (true) {
                        val read = stream.read(buffer)
                        if (read == -1) break
                        raf.write(buffer, 0, read)
                        downloaded += read
                        bytesSinceEmit += read

                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 700L) {
                            val elapsedSec = ((now - lastEmit).coerceAtLeast(1L)) / 1000.0
                            val speed = (bytesSinceEmit / elapsedSec).toLong()
                            dao.updateProgress(
                                id = item.id,
                                downloaded = downloaded,
                                total = totalBytes,
                                speed = speed,
                                state = DownloadState.DOWNLOADING.name,
                                updatedAt = now
                            )
                            lastEmit = now
                            bytesSinceEmit = 0L
                        }
                    }

                    if (partFile.exists()) {
                        partFile.renameTo(target)
                    }

                    dao.upsert(
                        DownloadEntity.fromDomain(
                            item.copy(
                                state = DownloadState.FINISHED,
                                downloadedBytes = downloaded,
                                totalBytes = if (totalBytes > 0L) totalBytes else downloaded,
                                speedBytesPerSec = 0L,
                                blockReason = BlockReason.NONE,
                                errorHint = null,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    )
                }
            }
        } catch (_: CancellationException) {
            // Pause/remove already updated state.
        } catch (e: Exception) {
            dao.upsert(
                DownloadEntity.fromDomain(
                    item.copy(
                        state = DownloadState.ERROR,
                        speedBytesPerSec = 0L,
                        errorHint = e.localizedMessage ?: "Download interrupted — tap to retry",
                        updatedAt = System.currentTimeMillis()
                    )
                )
            )
        }
    }
}
