package com.vmapps.downloader.ui

import android.app.Application
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vmapps.downloader.BuildConfig
import com.vmapps.downloader.VmDownloaderApp
import com.vmapps.downloader.data.backup.BackupRestoreManager
import com.vmapps.downloader.data.db.DownloadEntity
import com.vmapps.downloader.data.model.DownloadState
import com.vmapps.downloader.data.model.DownloadType
import com.vmapps.downloader.data.model.SmartLinkDetector
import com.vmapps.downloader.data.model.TransferFilter
import com.vmapps.downloader.data.model.TransferItem
import com.vmapps.downloader.data.prefs.AppSettings
import com.vmapps.downloader.data.stats.DownloadStats
import com.vmapps.downloader.data.stats.DownloadStatsCalculator
import com.vmapps.downloader.engine.DirectFileProbe
import com.vmapps.downloader.engine.HttpLinkProber
import com.vmapps.downloader.engine.MediaFormatOption
import com.vmapps.downloader.engine.MediaProbeResult
import com.vmapps.downloader.engine.JsEngineCheck
import com.vmapps.downloader.engine.NativeTorrentManager
import com.vmapps.downloader.engine.PlaylistEntry
import com.vmapps.downloader.engine.PlaylistProbeResult
import com.vmapps.downloader.engine.YtDlpRuntime
import com.vmapps.downloader.engine.YtDlpVideoExtractor
import com.vmapps.downloader.service.DownloadForegroundService
import com.vmapps.downloader.update.AppUpdateChecker
import com.vmapps.downloader.update.AppUpdateInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap
import java.io.File
import java.util.UUID

enum class DownloadSortOrder {
    NEWEST,
    ACTIVE_FIRST,
    LARGEST_FIRST,
    NAME_ASC,
    TYPE
}

enum class BatchQualityPreset(val label: String, val extension: String, val isAudioOnly: Boolean, val formatSelector: String, val audioFormat: String?) {
    V2160("4K MP4", "mp4", false, "bestvideo[height<=2160][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=2160]+bestaudio/best[height<=2160]/best", null),
    V1440("2K MP4", "mp4", false, "bestvideo[height<=1440][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=1440]+bestaudio/best[height<=1440]/best", null),
    V1080("1080p MP4", "mp4", false, "bestvideo[height<=1080][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=1080]+bestaudio/best[height<=1080]/best", null),
    V720("720p MP4", "mp4", false, "bestvideo[height<=720][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=720]+bestaudio/best[height<=720]/best", null),
    V480("480p MP4", "mp4", false, "bestvideo[height<=480][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=480]+bestaudio/best[height<=480]/best", null),
    V360("360p MP4", "mp4", false, "bestvideo[height<=360][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=360]+bestaudio/best[height<=360]/best", null),
    VBEST("Best MP4", "mp4", false, "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best", null),
    M4A("M4A", "m4a", true, "bestaudio/best", "m4a"),
    MP3("MP3", "mp3", true, "bestaudio/best", "mp3"),
    OPUS("Opus", "opus", true, "bestaudio/best", "opus")
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VmDownloaderApp
    private val engine = app.downloadEngine
    private val dao = app.database.downloadDao()
    private val prefs = app.settingsRepository
    private val ytDlpExtractor = YtDlpVideoExtractor(app)
    private val torrentManager = NativeTorrentManager(app, dao)

    private val _selectedFilter = MutableStateFlow(TransferFilter.ALL)
    val selectedFilter: StateFlow<TransferFilter> = _selectedFilter

    private val _sortOrder = MutableStateFlow(DownloadSortOrder.NEWEST)
    val sortOrder: StateFlow<DownloadSortOrder> = _sortOrder

    private val _inputError = MutableStateFlow<String?>(null)
    val inputError: StateFlow<String?> = _inputError

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing

    private data class QueuedMediaSpec(
        val id: String,
        val pageUrl: String,
        val title: String,
        val safeName: String,
        val option: MediaFormatOption,
        val mediaType: DownloadType,
        val totalEstimate: Long
    )

    private val maxConcurrentMediaDownloads = 2
    private val mediaDownloadSemaphore = Semaphore(permits = maxConcurrentMediaDownloads)
    private val cancelledMediaIds = ConcurrentHashMap.newKeySet<String>()
    private val mediaSpecs = ConcurrentHashMap<String, QueuedMediaSpec>()

    private val _mediaProbe = MutableStateFlow<MediaProbeResult?>(null)
    val mediaProbe: StateFlow<MediaProbeResult?> = _mediaProbe

    private val _playlistProbe = MutableStateFlow<PlaylistProbeResult?>(null)
    val playlistProbe: StateFlow<PlaylistProbeResult?> = _playlistProbe

    private val _isProbingPlaylist = MutableStateFlow(false)
    val isProbingPlaylist: StateFlow<Boolean> = _isProbingPlaylist

    private val _directFileProbe = MutableStateFlow<DirectFileProbe?>(null)
    val directFileProbe: StateFlow<DirectFileProbe?> = _directFileProbe

    private val _copiedLink = MutableStateFlow<String?>(null)
    val copiedLink: StateFlow<String?> = _copiedLink
    private var dismissedClipboardUrl: String? = null

    private val _quickSheetUrl = MutableStateFlow<String?>(null)
    val quickSheetUrl: StateFlow<String?> = _quickSheetUrl

    private val _isMobileData = MutableStateFlow(false)
    val isMobileData: StateFlow<Boolean> = _isMobileData


    private val _updateStatus = MutableStateFlow("v${BuildConfig.VERSION_NAME} (installed)")
    private val _ytDlpStatus = MutableStateFlow("yt-dlp: ready (tap to update)")
    val ytDlpStatus: StateFlow<String> = _ytDlpStatus
    val updateStatus: StateFlow<String> = _updateStatus

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate

    private val _isDownloadingUpdate = MutableStateFlow(false)
    val isDownloadingUpdate: StateFlow<Boolean> = _isDownloadingUpdate

    private val _updateProgress = MutableStateFlow(0)
    val updateProgress: StateFlow<Int> = _updateProgress

    val settings: StateFlow<AppSettings> = prefs.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppSettings()
    )

    val allTransfers = engine.observeTransfers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stats: StateFlow<DownloadStats> = allTransfers
        .map { DownloadStatsCalculator.compute(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DownloadStats())

    val transfers: StateFlow<List<TransferItem>> = combine(
        allTransfers,
        _selectedFilter,
        _sortOrder
    ) { items, filter, sort ->
        val filtered = when (filter) {
            TransferFilter.ALL -> items
            TransferFilter.ACTIVE -> items.filter {
                it.state in setOf(DownloadState.QUEUED, DownloadState.RESOLVING, DownloadState.DOWNLOADING, DownloadState.VERIFYING)
            }
            TransferFilter.PAUSED -> items.filter { it.state == DownloadState.PAUSED }
            TransferFilter.FINISHED -> items.filter { it.state == DownloadState.FINISHED }
            TransferFilter.ERRORS -> items.filter { it.state == DownloadState.ERROR || it.state == DownloadState.NEEDS_LINK }
        }
        when (sort) {
            DownloadSortOrder.NEWEST -> filtered.sortedByDescending { it.updatedAt }
            DownloadSortOrder.ACTIVE_FIRST -> filtered.sortedWith(
                compareBy<TransferItem> {
                    when (it.state) {
                        DownloadState.DOWNLOADING -> 0
                        DownloadState.RESOLVING, DownloadState.VERIFYING -> 1
                        DownloadState.QUEUED -> 2
                        DownloadState.PAUSED -> 3
                        DownloadState.ERROR, DownloadState.NEEDS_LINK -> 4
                        DownloadState.FINISHED -> 5
                    }
                }.thenByDescending { it.updatedAt }
            )
            DownloadSortOrder.LARGEST_FIRST -> filtered.sortedByDescending { maxOf(it.totalBytes, it.downloadedBytes) }
            DownloadSortOrder.NAME_ASC -> filtered.sortedBy { it.fileName.lowercase() }
            DownloadSortOrder.TYPE -> filtered.sortedWith(
                compareBy<TransferItem> {
                    when (it.type) {
                        DownloadType.VIDEO -> 0
                        DownloadType.AUDIO -> 1
                        DownloadType.TORRENT_MAGNET -> 2
                        else -> 3
                    }
                }.thenByDescending { it.updatedAt }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        checkForUpdates(silent = true)
    }

    fun selectFilter(filter: TransferFilter) { _selectedFilter.value = filter }
    fun selectSortOrder(order: DownloadSortOrder) { _sortOrder.value = order }

    fun dismissMediaProbe() { _mediaProbe.value = null }
    fun dismissPlaylistProbe() {
        _playlistProbe.value = null
        _isProbingPlaylist.value = false
    }
    fun dismissDirectFileProbe() { _directFileProbe.value = null }

    fun refreshMobileDataState() {
        val cm = app.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val net = cm?.activeNetwork
        val caps = net?.let { cm.getNetworkCapabilities(it) }
        _isMobileData.value = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    fun onClipboardTextDetected(rawText: String?) {
        val extracted = extractFirstUrl(rawText.orEmpty()) ?: return
        if (extracted == dismissedClipboardUrl) return
        if (extracted == _quickSheetUrl.value) return
        if (!SmartLinkDetector.isValidLink(extracted)) return
        _copiedLink.value = extracted
    }

    fun dismissCopiedLink() {
        dismissedClipboardUrl = _copiedLink.value
        _copiedLink.value = null
    }

    fun acceptCopiedLink() {
        val url = _copiedLink.value ?: return
        dismissedClipboardUrl = url
        _copiedLink.value = null
        analyzeOrAddLink(url)
    }

    fun dismissQuickSheet() {
        _quickSheetUrl.value = null
        _mediaProbe.value = null
        _inputError.value = null
        _isAnalyzing.value = false
    }

    fun enqueueTorrentFile(localTorrentPath: String, displayName: String) {
        _inputError.value = null
        viewModelScope.launch {
            prefs.setUserShutdown(false)
            DownloadForegroundService.start(app)
            val id = UUID.randomUUID().toString()
            val res = torrentManager.enqueueTorrentFile(id, localTorrentPath, displayName)
            res.onFailure { err ->
                _inputError.value = err.localizedMessage ?: if (AppUpdateChecker.isHindi(app)) {
                    ".torrent फ़ाइल शुरू नहीं हो सकी"
                } else {
                    "Could not start .torrent file"
                }
            }
        }
    }

    fun handleIncomingSharedText(rawText: String?) {
        val url = extractFirstUrl(rawText.orEmpty()) ?: return
        if (SmartLinkDetector.isValidLink(url)) {
            analyzeOrAddLink(url)
        }
    }

    private fun extractFirstUrl(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("magnet:?", ignoreCase = true)) {
            return trimmed.substringBefore(' ').substringBefore('\n')
        }
        val match = Regex("https?://[^\\s]+", RegexOption.IGNORE_CASE).find(trimmed)
        return match?.value?.trimEnd('.', ',', ')', ']')
    }

    fun analyzeOrAddLink(rawUrl: String) {
        val cleanUrl = rawUrl.trim()
        if (!SmartLinkDetector.isValidLink(cleanUrl)) {
            _inputError.value = if (AppUpdateChecker.isHindi(app)) {
                "कृपया सही http, https या magnet लिंक डालें"
            } else {
                "Please enter a valid http, https, or magnet link"
            }
            return
        }
        _inputError.value = null

        val type = SmartLinkDetector.detect(cleanUrl)
        when (type) {
            DownloadType.TORRENT_MAGNET -> {
                viewModelScope.launch {
                    prefs.setUserShutdown(false)
                    DownloadForegroundService.start(app)
                    val id = UUID.randomUUID().toString()
                    val res = torrentManager.enqueueMagnet(id, cleanUrl)
                    res.onFailure { err ->
                        _inputError.value = err.localizedMessage ?: "Torrent engine could not start"
                    }
                }
            }

            DownloadType.VIDEO, DownloadType.CLOUD_LINK -> {
                if (SmartLinkDetector.isYouTubePlaylist(cleanUrl)) {
                    refreshMobileDataState()
                    _isProbingPlaylist.value = true
                    _playlistProbe.value = null
                    _inputError.value = null
                    viewModelScope.launch {
                        val res = ytDlpExtractor.probePlaylist(cleanUrl)
                        _isProbingPlaylist.value = false
                        res.fold(
                            onSuccess = { pl -> _playlistProbe.value = pl },
                            onFailure = { err ->
                                _inputError.value = err.localizedMessage ?: "Could not load playlist"
                                Toast.makeText(app, _inputError.value, Toast.LENGTH_LONG).show()
                            }
                        )
                    }
                    return
                }
                refreshMobileDataState()
                _quickSheetUrl.value = cleanUrl
                _mediaProbe.value = null
                _inputError.value = null
                // Immediately show Quick Sheet ("Reading the video...") while extracting formats
                viewModelScope.launch {
                    _isAnalyzing.value = true
                    val res = ytDlpExtractor.probeMedia(cleanUrl)
                    _isAnalyzing.value = false
                    res.fold(
                        onSuccess = { probe -> _mediaProbe.value = probe },
                        onFailure = { err ->
                            // If not a yt-dlp video page, try probing as a direct file link
                            if (type == DownloadType.CLOUD_LINK) {
                                probeDirectLink(cleanUrl)
                            } else {
                                _inputError.value = err.localizedMessage ?: "Could not fetch video formats"
                            }
                        }
                    )
                }
            }

            DownloadType.FILE, DownloadType.AUDIO, DownloadType.IMAGE -> {
                probeDirectLink(cleanUrl)
            }
        }
    }

    private fun probeDirectLink(url: String) {
        viewModelScope.launch {
            _isAnalyzing.value = true
            val res = HttpLinkProber.probe(url)
            _isAnalyzing.value = false
            res.fold(
                onSuccess = { probe -> _directFileProbe.value = probe },
                onFailure = {
                    // Fallback: queue directly if server blocked HEAD request
                    startDirectDownload(url, null)
                }
            )
        }
    }

    fun startDirectDownload(url: String, customFileName: String?) {
        _directFileProbe.value = null
        viewModelScope.launch {
            prefs.setUserShutdown(false)
            DownloadForegroundService.start(app)
            engine.enqueue(url, customFileName)
        }
    }

    fun startMediaFormatDownload(probe: MediaProbeResult, option: MediaFormatOption, customTitle: String? = null) {
        _mediaProbe.value = null
        _quickSheetUrl.value = null
        val effectiveTitle = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: probe.title
        val id = UUID.randomUUID().toString()
        val mediaType = if (option.isAudioOnly) DownloadType.AUDIO else DownloadType.VIDEO
        val safeName = "${effectiveTitle.replace(Regex("[\\/:*?\"<>|]"), "_").take(80)}.${option.extension}"
        val totalEstimate = option.approximateSizeBytes ?: -1L

        viewModelScope.launch {
            prefs.setUserShutdown(false)
            DownloadForegroundService.start(app)

            enqueueQueuedMediaTask(
                id = id,
                pageUrl = probe.url,
                title = effectiveTitle,
                safeName = safeName,
                option = option,
                mediaType = mediaType,
                totalEstimate = totalEstimate,
                showToastOnFinish = true
            )
        }
    }


    fun enqueuePlaylistBatch(entries: List<PlaylistEntry>, preset: BatchQualityPreset) {
        _playlistProbe.value = null
        if (entries.isEmpty()) return
        val mediaType = if (preset.isAudioOnly) DownloadType.AUDIO else DownloadType.VIDEO
        val option = MediaFormatOption(
            formatId = "batch_${preset.name.lowercase()}",
            label = preset.label,
            extension = preset.extension,
            isAudioOnly = preset.isAudioOnly,
            ytdlpFormatSelector = preset.formatSelector,
            audioExtractFormat = preset.audioFormat,
            requiresMergeOrTranscode = true
        )
        viewModelScope.launch {
            prefs.setUserShutdown(false)
            DownloadForegroundService.start(app)
            val tasks = entries.map { entry ->
                val id = UUID.randomUUID().toString()
                val safeName = "${entry.title.replace(Regex("[\\/:*?\"<>|]"), "_").take(80)}.${preset.extension}"
                val initial = TransferItem(
                    id = id,
                    url = entry.url,
                    fileName = safeName,
                    savePath = "",
                    type = mediaType,
                    state = DownloadState.QUEUED,
                    downloadedBytes = 0L,
                    totalBytes = -1L,
                    errorHint = if (AppUpdateChecker.isHindi(app)) "क्यू में प्रतीक्षा (अधिकतम 2 एक साथ)" else "Waiting in queue (max $maxConcurrentMediaDownloads active)"
                )
                dao.upsert(DownloadEntity.fromDomain(initial))
                Triple(id, entry, safeName)
            }
            val addedMsg = if (AppUpdateChecker.isHindi(app)) {
                "${tasks.size} आइटम क्यू में जोड़े गए (एक साथ अधिकतम 2 चलेंगे)"
            } else {
                "Queued ${tasks.size} items (max $maxConcurrentMediaDownloads at a time)"
            }
            Toast.makeText(app, addedMsg, Toast.LENGTH_SHORT).show()

            tasks.forEach { (id, entry, safeName) ->
                viewModelScope.launch {
                    enqueueQueuedMediaTask(
                        id = id,
                        pageUrl = entry.url,
                        title = entry.title,
                        safeName = safeName,
                        option = option,
                        mediaType = mediaType,
                        totalEstimate = -1L,
                        showToastOnFinish = false
                    )
                }
            }
        }
    }


    fun enqueuePlaylistMixedBatch(items: List<Pair<PlaylistEntry, BatchQualityPreset>>) {
        _playlistProbe.value = null
        if (items.isEmpty()) return
        viewModelScope.launch {
            prefs.setUserShutdown(false)
            DownloadForegroundService.start(app)
            val tasks = items.map { (entry, preset) ->
                val id = UUID.randomUUID().toString()
                val mediaType = if (preset.isAudioOnly) DownloadType.AUDIO else DownloadType.VIDEO
                val safeName = "${entry.title.replace(Regex("[\\/:*?\"<>|]"), "_").take(80)}.${preset.extension}"
                val option = MediaFormatOption(
                    formatId = "batch_${preset.name.lowercase()}",
                    label = preset.label,
                    extension = preset.extension,
                    isAudioOnly = preset.isAudioOnly,
                    ytdlpFormatSelector = preset.formatSelector,
                    audioExtractFormat = preset.audioFormat,
                    requiresMergeOrTranscode = true
                )
                val initial = TransferItem(
                    id = id,
                    url = entry.url,
                    fileName = safeName,
                    savePath = "",
                    type = mediaType,
                    state = DownloadState.QUEUED,
                    downloadedBytes = 0L,
                    totalBytes = -1L,
                    errorHint = if (AppUpdateChecker.isHindi(app)) "क्यू में प्रतीक्षा (अधिकतम 2 एक साथ)" else "Waiting in queue (max $maxConcurrentMediaDownloads active)"
                )
                dao.upsert(DownloadEntity.fromDomain(initial))
                listOf(id, entry, safeName, option, mediaType)
            }
            val addedMsg = if (AppUpdateChecker.isHindi(app)) {
                "${tasks.size} आइटम क्यू में जोड़े गए (एक साथ अधिकतम 2 चलेंगे)"
            } else {
                "Queued ${tasks.size} items (max $maxConcurrentMediaDownloads at a time)"
            }
            Toast.makeText(app, addedMsg, Toast.LENGTH_SHORT).show()

            tasks.forEach { tuple ->
                val id = tuple[0] as String
                val entry = tuple[1] as PlaylistEntry
                val safeName = tuple[2] as String
                val option = tuple[3] as MediaFormatOption
                val mediaType = tuple[4] as DownloadType
                viewModelScope.launch {
                    enqueueQueuedMediaTask(
                        id = id,
                        pageUrl = entry.url,
                        title = entry.title,
                        safeName = safeName,
                        option = option,
                        mediaType = mediaType,
                        totalEstimate = -1L,
                        showToastOnFinish = false
                    )
                }
            }
        }
    }

    fun probeSingleFromPlaylist(entry: PlaylistEntry) {
        refreshMobileDataState()
        _quickSheetUrl.value = entry.url
        _mediaProbe.value = null
        _inputError.value = null
        viewModelScope.launch {
            _isAnalyzing.value = true
            val res = ytDlpExtractor.probeMedia(entry.url)
            _isAnalyzing.value = false
            res.fold(
                onSuccess = { probe -> _mediaProbe.value = probe },
                onFailure = { err ->
                    _inputError.value = err.localizedMessage ?: "Could not fetch video formats"
                }
            )
        }
    }

    private suspend fun enqueueQueuedMediaTask(
        id: String,
        pageUrl: String,
        title: String,
        safeName: String,
        option: MediaFormatOption,
        mediaType: DownloadType,
        totalEstimate: Long,
        showToastOnFinish: Boolean
    ) {
        val initial = TransferItem(
            id = id,
            url = pageUrl,
            fileName = safeName,
            savePath = "",
            type = mediaType,
            state = DownloadState.QUEUED,
            downloadedBytes = 0L,
            totalBytes = totalEstimate,
            errorHint = if (AppUpdateChecker.isHindi(app)) "क्यू में प्रतीक्षा (अधिकतम 2 एक साथ)" else "Waiting in queue (max $maxConcurrentMediaDownloads active)"
        )
        mediaSpecs[id] = QueuedMediaSpec(
            id = id,
            pageUrl = pageUrl,
            title = title,
            safeName = safeName,
            option = option,
            mediaType = mediaType,
            totalEstimate = totalEstimate
        )
        cancelledMediaIds.remove(id)
        dao.upsert(DownloadEntity.fromDomain(initial))

        mediaDownloadSemaphore.withPermit {
            if (cancelledMediaIds.remove(id)) {
                return@withPermit
            }
            dao.upsert(
                DownloadEntity.fromDomain(
                    initial.copy(
                        state = DownloadState.DOWNLOADING,
                        errorHint = null,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            )
            val res = ytDlpExtractor.downloadWithFormat(
                pageUrl = pageUrl,
                title = title,
                option = option,
                sortByType = settings.value.sortByType,
                processId = id
            ) { percent, etaSec, _ ->
                if (cancelledMediaIds.contains(id)) return@downloadWithFormat
                val estDone = if (totalEstimate > 0L) (totalEstimate * percent) / 100L else percent.toLong()
                val estTotal = if (totalEstimate > 0L) totalEstimate else 100L
                viewModelScope.launch {
                    if (cancelledMediaIds.contains(id)) return@launch
                    dao.upsert(
                        DownloadEntity.fromDomain(
                            initial.copy(
                                state = DownloadState.DOWNLOADING,
                                downloadedBytes = estDone,
                                totalBytes = estTotal,
                                errorHint = if (etaSec > 0L) "ETA: ${etaSec}s" else null,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    )
                }
            }
            if (cancelledMediaIds.remove(id)) {
                return@withPermit
            }
            res.fold(
                onSuccess = { outFile ->
                    dao.upsert(
                        DownloadEntity.fromDomain(
                            initial.copy(
                                fileName = outFile.name,
                                savePath = outFile.absolutePath,
                                state = DownloadState.FINISHED,
                                downloadedBytes = outFile.length(),
                                totalBytes = outFile.length(),
                                errorHint = null,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    )
                    mediaSpecs.remove(id)
                    if (showToastOnFinish) {
                        val msg = if (AppUpdateChecker.isHindi(app)) "सेव हो गया: ${outFile.name}" else "Saved: ${outFile.name}"
                        Toast.makeText(app, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                onFailure = { err ->
                    dao.upsert(
                        DownloadEntity.fromDomain(
                            initial.copy(
                                state = DownloadState.ERROR,
                                errorHint = err.localizedMessage ?: "Download failed",
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    )
                }
            )
        }
    }

    fun openTorrentMagnet(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(intent)
        }.onFailure {
            Toast.makeText(app, "No torrent app installed to open this magnet link.", Toast.LENGTH_LONG).show()
        }
    }

    fun shareDownloadedFile(item: TransferItem) {
        FileActionsHelper.shareFile(app, item).onFailure { err ->
            Toast.makeText(app, err.localizedMessage ?: "Could not share file", Toast.LENGTH_SHORT).show()
        }
    }

    fun transferDownloadedFile(item: TransferItem, treeUri: android.net.Uri, move: Boolean) {
        viewModelScope.launch {
            val res = FileActionsHelper.transferToTreeUri(app, item, treeUri, move)
            res.fold(
                onSuccess = { fileName ->
                    if (move) {
                        dao.getById(item.id)?.let { entity ->
                            dao.upsert(
                                entity.copy(
                                    savePath = "",
                                    errorHint = if (AppUpdateChecker.isHindi(app)) "चुने गए फ़ोल्डर में मूव की गई" else "Moved to selected folder",
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                        }
                    }
                    val msg = if (AppUpdateChecker.isHindi(app)) {
                        if (move) "मूव हो गई: $fileName" else "कॉपी हो गई: $fileName"
                    } else {
                        if (move) "Moved: $fileName" else "Copied: $fileName"
                    }
                    Toast.makeText(app, msg, Toast.LENGTH_SHORT).show()
                },
                onFailure = { err ->
                    Toast.makeText(app, err.localizedMessage ?: "Transfer failed", Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    fun openDownloadedFile(item: TransferItem) {
        val path = item.savePath
        if (path.isBlank()) return
        val file = File(path)
        if (!file.exists()) {
            Toast.makeText(app, "File not found on device", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
            val ext = file.extension.lowercase()
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(intent)
        }.onFailure {
            Toast.makeText(app, "No app found to open this file", Toast.LENGTH_SHORT).show()
        }
    }

    fun pause(id: String) = viewModelScope.launch {
        val entity = dao.getById(id)
        if (entity?.state == DownloadState.FINISHED.name) return@launch
        if (torrentManager.isManaged(id) || entity?.type == DownloadType.TORRENT_MAGNET.name) {
            torrentManager.pause(id)
            return@launch
        }
        if (mediaSpecs.containsKey(id)) {
            cancelledMediaIds.add(id)
            ytDlpExtractor.cancel(id)
            entity?.let {
                dao.upsert(
                    it.copy(
                        state = DownloadState.PAUSED.name,
                        speedBytesPerSec = 0L,
                        errorHint = if (AppUpdateChecker.isHindi(app)) "रुका हुआ (.part सुरक्षित)" else "Paused (.part saved)",
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            return@launch
        }
        cancelledMediaIds.add(id)
        ytDlpExtractor.cancel(id)
        engine.pause(id)
    }

    fun resume(id: String) = viewModelScope.launch {
        val entity = dao.getById(id) ?: return@launch
        if (entity.state == DownloadState.FINISHED.name) return@launch
        prefs.setUserShutdown(false)
        DownloadForegroundService.start(app)
        if (torrentManager.isManaged(id) || entity.type == DownloadType.TORRENT_MAGNET.name) {
            torrentManager.resume(id, entity.url)
            return@launch
        }
        val spec = mediaSpecs[id]
        if (spec != null) {
            viewModelScope.launch {
                enqueueQueuedMediaTask(
                    id = spec.id,
                    pageUrl = spec.pageUrl,
                    title = spec.title,
                    safeName = spec.safeName,
                    option = spec.option,
                    mediaType = spec.mediaType,
                    totalEstimate = spec.totalEstimate,
                    showToastOnFinish = false
                )
            }
            return@launch
        }
        engine.resume(id)
    }

    fun pauseAllIncomplete() = viewModelScope.launch {
        val items = allTransfers.value.filter {
            it.state in setOf(DownloadState.DOWNLOADING, DownloadState.QUEUED, DownloadState.RESOLVING)
        }
        items.forEach { pause(it.id) }
    }

    fun resumeAllIncomplete() = viewModelScope.launch {
        val items = allTransfers.value.filter { it.state == DownloadState.PAUSED }
        if (items.isEmpty()) return@launch
        prefs.setUserShutdown(false)
        DownloadForegroundService.start(app)
        items.forEach { resume(it.id) }
    }

    fun retryAllFailed() = viewModelScope.launch {
        val items = allTransfers.value.filter { it.state == DownloadState.ERROR }
        if (items.isEmpty()) return@launch
        prefs.setUserShutdown(false)
        DownloadForegroundService.start(app)
        items.forEach { resume(it.id) }
    }

    fun remove(id: String) = viewModelScope.launch {
        val entity = dao.getById(id)
        if (torrentManager.isManaged(id) || entity?.type == DownloadType.TORRENT_MAGNET.name) {
            torrentManager.remove(id, deleteFiles = false)
        }
        mediaSpecs.remove(id)
        cancelledMediaIds.add(id)
        ytDlpExtractor.cancel(id)
        engine.remove(id, deleteFile = false)
    }

    fun setWifiOnly(enabled: Boolean) = viewModelScope.launch { prefs.setWifiOnly(enabled) }
    fun setChargingOnly(enabled: Boolean) = viewModelScope.launch { prefs.setChargingOnly(enabled) }
    fun setBootResume(enabled: Boolean) = viewModelScope.launch { prefs.setAutoResumeOnBoot(enabled) }
    fun setSortByType(enabled: Boolean) = viewModelScope.launch { prefs.setSortByType(enabled) }
    fun setBoostMode(enabled: Boolean) = viewModelScope.launch { prefs.setBoostMode(enabled) }
    fun setBrowserAdBlock(enabled: Boolean) = viewModelScope.launch { prefs.setBrowserAdBlock(enabled) }
    fun setBrowserPrivate(enabled: Boolean) = viewModelScope.launch { prefs.setBrowserPrivateMode(enabled) }
    fun setDarkTheme(enabled: Boolean) = viewModelScope.launch { prefs.setDarkTheme(enabled) }
    fun setThemeVariant(variant: String) = viewModelScope.launch { prefs.setThemeVariant(variant) }

    fun exportBackup() = viewModelScope.launch {
        val json = BackupRestoreManager.exportToJson(settings.value, allTransfers.value)
        val outFile = File(app.filesDir, "vm-downloader-backup.json")
        outFile.writeText(json, Charsets.UTF_8)
        Toast.makeText(app, "Backup saved: ${outFile.name}", Toast.LENGTH_SHORT).show()
    }

    fun dismissUpdateDialog() {
        if (!_isDownloadingUpdate.value) _availableUpdate.value = null
    }

    init {
        viewModelScope.launch {
            val res = YtDlpRuntime.updateEngine(app, force = false)
            _ytDlpStatus.value = res.fold(
                onSuccess = { msg -> "$msg · ${JsEngineCheck.statusLine(app, YtDlpRuntime.installedVersion(app))}" },
                onFailure = { err -> err.localizedMessage ?: "yt-dlp ready (tap to update)" }
            )
        }
    }

    fun updateVideoEngine() = viewModelScope.launch {
        _ytDlpStatus.value = "Updating yt-dlp..."
        val res = YtDlpRuntime.updateEngine(app, force = true)
        _ytDlpStatus.value = res.fold(
            onSuccess = { msg -> "$msg · ${JsEngineCheck.statusLine(app, YtDlpRuntime.installedVersion(app))}" },
            onFailure = { err -> err.localizedMessage ?: "yt-dlp update failed" }
        )
    }

    fun checkForUpdates(silent: Boolean = false) = viewModelScope.launch {
        if (!silent) _updateStatus.value = "Checking..."
        val result = AppUpdateChecker.checkForUpdate(app)
        result.fold(
            onSuccess = { info ->
                if (info != null) {
                    _availableUpdate.value = info
                    _updateStatus.value = "New version v${info.versionName} available!"
                } else {
                    _updateStatus.value = "Up to date (v${BuildConfig.VERSION_NAME})"
                }
            },
            onFailure = { err ->
                if (!silent) {
                    _updateStatus.value = err.localizedMessage ?: "Could not check updates"
                }
            }
        )
    }

    fun startUpdateDownloadAndInstall() {
        val info = _availableUpdate.value ?: return
        if (_isDownloadingUpdate.value) return
        viewModelScope.launch {
            _isDownloadingUpdate.value = true
            _updateProgress.value = 0
            val res = AppUpdateChecker.downloadAndPrepareApk(app, info) { progress ->
                _updateProgress.value = progress
            }
            _isDownloadingUpdate.value = false
            res.fold(
                onSuccess = { apkFile ->
                    // Dismiss our dialog cleanly before Android's system installer sheet opens
                    _availableUpdate.value = null
                    AppUpdateChecker.installOrRequestPermission(app, apkFile, info.versionCode)
                },
                onFailure = { err ->
                    val hindi = AppUpdateChecker.isHindi(app)
                    val msg = if (hindi) "अपडेट डाउनलोड नहीं हो सका" else "Could not download update"
                    Toast.makeText(app, err.localizedMessage ?: msg, Toast.LENGTH_LONG).show()
                }
            )
        }
    }
}
