package com.vmapps.downloader

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import java.io.File
import android.provider.OpenableColumns
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.vmapps.downloader.data.model.TransferItem
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.vmapps.downloader.ui.MainViewModel
import com.vmapps.downloader.ui.components.VmFloatingBottomBar
import com.vmapps.downloader.ui.components.VmUpdateDialog
import com.vmapps.downloader.ui.screens.DownloadsScreen
import com.vmapps.downloader.ui.screens.SettingsScreen
import com.vmapps.downloader.ui.theme.VmDownloaderTheme
import com.vmapps.downloader.update.AppUpdateChecker

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_SHARED_LINK = "com.vmapps.downloader.ACTION_SHARED_LINK"
        const val EXTRA_SHARED_URL = "extra_shared_url"
    }

    private val viewModel: MainViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        AppUpdateChecker.resumePendingInstallIfReady(this)
        viewModel.refreshMobileDataState()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            inspectClipboard()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_VIEW) {
            val uri = intent.data
            if (uri != null && (uri.scheme == "content" || uri.scheme == "file")) {
                if (handleIncomingTorrentUri(uri, intent.type)) return
            }
        }
        if (intent.action == Intent.ACTION_SEND) {
            @Suppress("DEPRECATION")
            val streamUri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            if (streamUri != null && (streamUri.scheme == "content" || streamUri.scheme == "file")) {
                if (handleIncomingTorrentUri(streamUri, intent.type)) return
            }
        }
        val shared = when (intent.action) {
            ACTION_SHARED_LINK -> intent.getStringExtra(EXTRA_SHARED_URL)
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.data?.toString()
            else -> null
        }
        if (!shared.isNullOrBlank()) {
            viewModel.handleIncomingSharedText(shared)
        }
    }

    private fun handleIncomingTorrentUri(uri: Uri, mimeType: String?): Boolean {
        val displayName = resolveDisplayName(uri)
        val looksLikeTorrent = mimeType.equals("application/x-bittorrent", ignoreCase = true) ||
            displayName.endsWith(".torrent", ignoreCase = true) ||
            uri.toString().contains(".torrent", ignoreCase = true)

        return runCatching {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return false
            if (bytes.isEmpty()) return false
            // A real .torrent file is a bencoded dictionary starting with 'd'
            val isBencodedDict = bytes[0] == 'd'.code.toByte()
            if (!looksLikeTorrent && !isBencodedDict) return false

            val dir = File(filesDir, "incoming_torrents").apply { mkdirs() }
            val safeName = displayName
                .ifBlank { "torrent_${System.currentTimeMillis()}.torrent" }
                .replace(Regex("[\\/:*?\"<>|]"), "_")
                .let { if (it.endsWith(".torrent", ignoreCase = true)) it else "$it.torrent" }
            val dest = File(dir, safeName)
            dest.writeBytes(bytes)
            viewModel.enqueueTorrentFile(dest.absolutePath, safeName)
            true
        }.getOrDefault(false)
    }

    private fun resolveDisplayName(uri: Uri): String {
        if (uri.scheme == "content") {
            runCatching {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = c.getString(idx)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/').orEmpty()
    }

    private fun inspectClipboard() {
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            val clip = cm.primaryClip ?: return
            if (clip.itemCount <= 0) return
            val text = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
            viewModel.onClipboardTextDetected(text)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        setContent {
            val settings by viewModel.settings.collectAsState()
            val transfers by viewModel.transfers.collectAsState()
            val allTransfers by viewModel.allTransfers.collectAsState()
            val stats by viewModel.stats.collectAsState()
            val updateStatus by viewModel.updateStatus.collectAsState()
            val ytDlpStatus by viewModel.ytDlpStatus.collectAsState()
            val availableUpdate by viewModel.availableUpdate.collectAsState()
            val isDownloadingUpdate by viewModel.isDownloadingUpdate.collectAsState()
            val updateProgress by viewModel.updateProgress.collectAsState()
            val selectedFilter by viewModel.selectedFilter.collectAsState()
            val sortOrder by viewModel.sortOrder.collectAsState()
            val inputError by viewModel.inputError.collectAsState()
            val isAnalyzing by viewModel.isAnalyzing.collectAsState()
            val mediaProbe by viewModel.mediaProbe.collectAsState()
            val playlistProbe by viewModel.playlistProbe.collectAsState()
            val isProbingPlaylist by viewModel.isProbingPlaylist.collectAsState()
            val directFileProbe by viewModel.directFileProbe.collectAsState()
            val copiedLink by viewModel.copiedLink.collectAsState()
            val quickSheetUrl by viewModel.quickSheetUrl.collectAsState()
            val isMobileData by viewModel.isMobileData.collectAsState()
            var tab by rememberSaveable { mutableIntStateOf(0) }
            var pendingTransferItem by remember { mutableStateOf<TransferItem?>(null) }
            var pendingTransferIsMove by remember { mutableStateOf(false) }
            val folderPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree()
            ) { treeUri ->
                val target = pendingTransferItem
                val move = pendingTransferIsMove
                pendingTransferItem = null
                if (treeUri != null && target != null) {
                    viewModel.transferDownloadedFile(target, treeUri, move)
                }
            }

            VmDownloaderTheme(darkTheme = settings.darkTheme, themeVariantKey = settings.themeVariant) {
                Scaffold(
                    bottomBar = {
                        VmFloatingBottomBar(
                            selectedTab = tab,
                            onSelectTab = { tab = it }
                        )
                    }
                ) { padding ->
                    Box(modifier = Modifier.padding(padding)) {
                        when (tab) {
                            0 -> DownloadsScreen(
                                transfers = transfers,
                                allTransfers = allTransfers,
                                selectedFilter = selectedFilter,
                                sortOrder = sortOrder,
                                inputError = inputError,
                                isAnalyzing = isAnalyzing,
                                copiedLink = copiedLink,
                                quickSheetUrl = quickSheetUrl,
                                mediaProbe = mediaProbe,
                                playlistProbe = playlistProbe,
                                isProbingPlaylist = isProbingPlaylist,
                                directFileProbe = directFileProbe,
                                sortByType = settings.sortByType,
                                isMobileData = isMobileData,
                                onSelectFilter = viewModel::selectFilter,
                                onSelectSortOrder = viewModel::selectSortOrder,
                                onAcceptCopiedLink = viewModel::acceptCopiedLink,
                                onDismissCopiedLink = viewModel::dismissCopiedLink,
                                onAnalyzeLink = viewModel::analyzeOrAddLink,
                                onDismissQuickSheet = viewModel::dismissQuickSheet,
                                onPickMediaFormat = { probe, opt, customName ->
                                    viewModel.startMediaFormatDownload(probe, opt, customName)
                                },
                                onDismissPlaylist = viewModel::dismissPlaylistProbe,
                                onConfirmPlaylist = viewModel::enqueuePlaylistMixedBatch,
                                onInspectPlaylistItem = viewModel::probeSingleFromPlaylist,
                                onConfirmDirectFile = { probe -> viewModel.startDirectDownload(probe.url, probe.fileName) },
                                onDismissDirectProbe = viewModel::dismissDirectFileProbe,
                                onOpenFile = viewModel::openDownloadedFile,
                                onMoveFile = { item ->
                                    pendingTransferItem = item
                                    pendingTransferIsMove = true
                                    folderPickerLauncher.launch(null)
                                },
                                onCopyFile = { item ->
                                    pendingTransferItem = item
                                    pendingTransferIsMove = false
                                    folderPickerLauncher.launch(null)
                                },
                                onShareFile = viewModel::shareDownloadedFile,
                                onPause = viewModel::pause,
                                onResume = viewModel::resume,
                                onRemove = viewModel::remove,
                                onPauseAll = viewModel::pauseAllIncomplete,
                                onResumeAll = viewModel::resumeAllIncomplete,
                                onRetryFailed = viewModel::retryAllFailed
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
                                onDarkTheme = viewModel::setDarkTheme,
                                onThemeVariant = viewModel::setThemeVariant,
                                onExportBackup = viewModel::exportBackup,
                                onCheckUpdates = { viewModel.checkForUpdates(silent = false) },
                                onUpdateVideoEngine = viewModel::updateVideoEngine
                            )
                        }
                    }

                    val pendingUpdate = availableUpdate
                    if (pendingUpdate != null) {
                        VmUpdateDialog(
                            update = pendingUpdate,
                            isDownloading = isDownloadingUpdate,
                            progressPercent = updateProgress,
                            onConfirm = { viewModel.startUpdateDownloadAndInstall() },
                            onDismiss = { viewModel.dismissUpdateDialog() }
                        )
                    }
                }
            }
        }
    }
}
