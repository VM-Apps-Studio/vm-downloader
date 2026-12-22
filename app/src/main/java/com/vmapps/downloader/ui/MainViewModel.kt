package com.vmapps.downloader.ui

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vmapps.downloader.BuildConfig
import com.vmapps.downloader.VmDownloaderApp
import com.vmapps.downloader.data.backup.BackupRestoreManager
import com.vmapps.downloader.data.model.DownloadState
import com.vmapps.downloader.data.model.SmartLinkDetector
import com.vmapps.downloader.data.model.TransferFilter
import com.vmapps.downloader.data.model.TransferItem
import com.vmapps.downloader.data.prefs.AppSettings
import com.vmapps.downloader.data.stats.DownloadStats
import com.vmapps.downloader.data.stats.DownloadStatsCalculator
import com.vmapps.downloader.engine.AppUpdater
import com.vmapps.downloader.service.DownloadForegroundService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VmDownloaderApp
    private val engine = app.downloadEngine
    private val prefs = app.settingsRepository

    private val _selectedFilter = MutableStateFlow(TransferFilter.ALL)
    val selectedFilter: StateFlow<TransferFilter> = _selectedFilter

    private val _inputError = MutableStateFlow<String?>(null)
    val inputError: StateFlow<String?> = _inputError

    private val _updateStatus = MutableStateFlow("v${BuildConfig.VERSION_NAME} (installed)")
    val updateStatus: StateFlow<String> = _updateStatus

    val settings: StateFlow<AppSettings> = prefs.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppSettings()
    )

    private val allTransfers = engine.observeTransfers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stats: StateFlow<DownloadStats> = allTransfers
        .map { DownloadStatsCalculator.compute(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DownloadStats())

    val transfers: StateFlow<List<TransferItem>> = combine(
        allTransfers,
        _selectedFilter
    ) { items, filter ->
        when (filter) {
            TransferFilter.ALL -> items
            TransferFilter.ACTIVE -> items.filter {
                it.state in setOf(DownloadState.QUEUED, DownloadState.RESOLVING, DownloadState.DOWNLOADING, DownloadState.VERIFYING)
            }
            TransferFilter.PAUSED -> items.filter { it.state == DownloadState.PAUSED }
            TransferFilter.FINISHED -> items.filter { it.state == DownloadState.FINISHED }
            TransferFilter.ERRORS -> items.filter { it.state == DownloadState.ERROR || it.state == DownloadState.NEEDS_LINK }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectFilter(filter: TransferFilter) { _selectedFilter.value = filter }

    fun addLink(rawUrl: String) {
        if (!SmartLinkDetector.isValidLink(rawUrl)) {
            _inputError.value = "Please enter a valid http, https, or magnet link"
            return
        }
        _inputError.value = null
        viewModelScope.launch {
            prefs.setUserShutdown(false)
            DownloadForegroundService.start(app)
            engine.enqueue(rawUrl)
        }
    }

    fun pause(id: String) = viewModelScope.launch { engine.pause(id) }
    fun resume(id: String) = viewModelScope.launch {
        prefs.setUserShutdown(false)
        DownloadForegroundService.start(app)
        engine.resume(id)
    }
    fun remove(id: String) = viewModelScope.launch { engine.remove(id, deleteFile = false) }

    fun setWifiOnly(enabled: Boolean) = viewModelScope.launch { prefs.setWifiOnly(enabled) }
    fun setChargingOnly(enabled: Boolean) = viewModelScope.launch { prefs.setChargingOnly(enabled) }
    fun setBootResume(enabled: Boolean) = viewModelScope.launch { prefs.setAutoResumeOnBoot(enabled) }
    fun setSortByType(enabled: Boolean) = viewModelScope.launch { prefs.setSortByType(enabled) }
    fun setBoostMode(enabled: Boolean) = viewModelScope.launch { prefs.setBoostMode(enabled) }
    fun setBrowserAdBlock(enabled: Boolean) = viewModelScope.launch { prefs.setBrowserAdBlock(enabled) }
    fun setBrowserPrivate(enabled: Boolean) = viewModelScope.launch { prefs.setBrowserPrivateMode(enabled) }
    fun setDarkTheme(enabled: Boolean) = viewModelScope.launch { prefs.setDarkTheme(enabled) }

    fun exportBackup() = viewModelScope.launch {
        val json = BackupRestoreManager.exportToJson(settings.value, allTransfers.value)
        val outFile = File(app.filesDir, "vm-downloader-backup.json")
        outFile.writeText(json, Charsets.UTF_8)
        Toast.makeText(app, "Backup saved: ${outFile.name}", Toast.LENGTH_SHORT).show()
    }

    fun checkForUpdates() = viewModelScope.launch {
        _updateStatus.value = "Checking..."
        val res = AppUpdater.checkLatest(BuildConfig.VERSION_NAME)
        _updateStatus.value = res.fold(
            onSuccess = {
                if (it.isUpdateAvailable) {
                    "New version v${it.latestVersion} available!"
                } else {
                    "Up to date (v${it.currentVersion})"
                }
            },
            onFailure = { err -> err.localizedMessage ?: "Could not check updates" }
        )
    }
}
