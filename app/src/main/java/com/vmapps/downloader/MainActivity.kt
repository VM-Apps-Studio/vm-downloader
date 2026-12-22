package com.vmapps.downloader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vmapps.downloader.ui.MainViewModel
import com.vmapps.downloader.ui.screens.BrowserScreen
import com.vmapps.downloader.ui.screens.DiscoverScreen
import com.vmapps.downloader.ui.screens.DownloadsScreen
import com.vmapps.downloader.ui.screens.SettingsScreen
import com.vmapps.downloader.ui.theme.VmDownloaderTheme
import com.vmapps.downloader.update.AppUpdateChecker

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        // Automatically resume cached APK install after returning from Install Unknown Apps settings
        AppUpdateChecker.resumePendingInstallIfReady(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by viewModel.settings.collectAsState()
            val transfers by viewModel.transfers.collectAsState()
            val stats by viewModel.stats.collectAsState()
            val updateStatus by viewModel.updateStatus.collectAsState()
            val ytDlpStatus by viewModel.ytDlpStatus.collectAsState()
            val availableUpdate by viewModel.availableUpdate.collectAsState()
            val isDownloadingUpdate by viewModel.isDownloadingUpdate.collectAsState()
            val updateProgress by viewModel.updateProgress.collectAsState()
            val selectedFilter by viewModel.selectedFilter.collectAsState()
            val inputError by viewModel.inputError.collectAsState()
            val isAnalyzing by viewModel.isAnalyzing.collectAsState()
            val mediaProbe by viewModel.mediaProbe.collectAsState()
            val directFileProbe by viewModel.directFileProbe.collectAsState()
            var tab by rememberSaveable { mutableIntStateOf(0) }

            VmDownloaderTheme(darkTheme = settings.darkTheme) {
                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = tab == 0,
                                onClick = { tab = 0 },
                                icon = { Icon(Icons.Default.Download, contentDescription = null) },
                                label = { Text(stringResource(R.string.tab_downloads)) }
                            )
                            NavigationBarItem(
                                selected = tab == 1,
                                onClick = { tab = 1 },
                                icon = { Icon(Icons.Default.Search, contentDescription = null) },
                                label = { Text(stringResource(R.string.tab_discover)) }
                            )
                            NavigationBarItem(
                                selected = tab == 2,
                                onClick = { tab = 2 },
                                icon = { Icon(Icons.Default.Public, contentDescription = null) },
                                label = { Text(stringResource(R.string.tab_browser)) }
                            )
                            NavigationBarItem(
                                selected = tab == 3,
                                onClick = { tab = 3 },
                                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                label = { Text(stringResource(R.string.tab_settings)) }
                            )
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.padding(padding)) {
                        when (tab) {
                            0 -> DownloadsScreen(
                                transfers = transfers,
                                selectedFilter = selectedFilter,
                                inputError = inputError,
                                isAnalyzing = isAnalyzing,
                                mediaProbe = mediaProbe,
                                directFileProbe = directFileProbe,
                                onSelectFilter = viewModel::selectFilter,
                                onAnalyzeLink = viewModel::analyzeOrAddLink,
                                onPickMediaFormat = viewModel::startMediaFormatDownload,
                                onDismissMediaProbe = viewModel::dismissMediaProbe,
                                onConfirmDirectFile = { probe -> viewModel.startDirectDownload(probe.url, probe.fileName) },
                                onDismissDirectProbe = viewModel::dismissDirectFileProbe,
                                onOpenFile = viewModel::openDownloadedFile,
                                onPause = viewModel::pause,
                                onResume = viewModel::resume,
                                onRemove = viewModel::remove
                            )
                            1 -> DiscoverScreen(
                                onQueueLink = { url ->
                                    viewModel.analyzeOrAddLink(url)
                                    tab = 0
                                }
                            )
                            2 -> BrowserScreen(
                                adBlockEnabled = settings.browserAdBlock,
                                privateMode = settings.browserPrivateMode,
                                onSaveFoundUrl = { url ->
                                    viewModel.analyzeOrAddLink(url)
                                    tab = 0
                                }
                            )
                            else -> SettingsScreen(
                                settings = settings,
                                stats = stats,
                                updateStatus = updateStatus,
                                ytDlpStatus = ytDlpStatus,
                                onWifiOnly = viewModel::setWifiOnly,
                                onChargingOnly = viewModel::setChargingOnly,
                                onBootResume = viewModel::setBootResume,
                                onSortByType = viewModel::setSortByType,
                                onBoostMode = viewModel::setBoostMode,
                                onBrowserAdBlock = viewModel::setBrowserAdBlock,
                                onBrowserPrivate = viewModel::setBrowserPrivate,
                                onDarkTheme = viewModel::setDarkTheme,
                                onExportBackup = viewModel::exportBackup,
                                onCheckUpdates = { viewModel.checkForUpdates(silent = false) },
                                onUpdateVideoEngine = viewModel::updateVideoEngine
                            )
                        }
                    }

                    val pendingUpdate = availableUpdate
                    if (pendingUpdate != null) {
                        AlertDialog(
                            onDismissRequest = { viewModel.dismissUpdateDialog() },
                            title = {
                                Text(text = stringResource(R.string.update_dialog_title))
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "v${pendingUpdate.versionName}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = pendingUpdate.userNotes,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (isDownloadingUpdate) {
                                        LinearProgressIndicator(
                                            progress = { updateProgress / 100f },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            text = "$updateProgress%",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = { viewModel.startUpdateDownloadAndInstall() },
                                    enabled = !isDownloadingUpdate
                                ) {
                                    Text(stringResource(R.string.update_dialog_confirm))
                                }
                            },
                            dismissButton = {
                                if (!isDownloadingUpdate) {
                                    TextButton(onClick = { viewModel.dismissUpdateDialog() }) {
                                        Text(stringResource(R.string.update_dialog_later))
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
