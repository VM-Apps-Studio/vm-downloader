package com.vmapps.downloader.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vmapps.downloader.R
import com.vmapps.downloader.data.model.DownloadState
import com.vmapps.downloader.data.model.DownloadType
import com.vmapps.downloader.data.model.SmartLinkDetector
import com.vmapps.downloader.data.model.TransferFilter
import com.vmapps.downloader.data.model.TransferItem
import com.vmapps.downloader.engine.DirectFileProbe
import com.vmapps.downloader.engine.DirectMediaStreamFetcher
import com.vmapps.downloader.engine.MediaFormatOption
import com.vmapps.downloader.engine.MediaProbeResult
import com.vmapps.downloader.engine.PlaylistEntry
import com.vmapps.downloader.engine.PlaylistProbeResult
import com.vmapps.downloader.ui.BatchQualityPreset
import com.vmapps.downloader.ui.DownloadSortOrder
import com.vmapps.downloader.ui.FileActionsHelper
import com.vmapps.downloader.ui.components.MediaPlayerDialog
import com.vmapps.downloader.ui.components.isPlayableMedia
import com.vmapps.downloader.ui.formatBytes
import java.net.URI

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    transfers: List<TransferItem>,
    allTransfers: List<TransferItem>,
    selectedFilter: TransferFilter,
    sortOrder: DownloadSortOrder,
    inputError: String?,
    isAnalyzing: Boolean,
    copiedLink: String?,
    quickSheetUrl: String?,
    mediaProbe: MediaProbeResult?,
    playlistProbe: PlaylistProbeResult?,
    isProbingPlaylist: Boolean,
    directFileProbe: DirectFileProbe?,
    sortByType: Boolean,
    isMobileData: Boolean,
    onSelectFilter: (TransferFilter) -> Unit,
    onSelectSortOrder: (DownloadSortOrder) -> Unit,
    onAcceptCopiedLink: () -> Unit,
    onDismissCopiedLink: () -> Unit,
    onAnalyzeLink: (String) -> Unit,
    onDismissQuickSheet: () -> Unit,
    onPickMediaFormat: (MediaProbeResult, MediaFormatOption, String?) -> Unit,
    onDismissPlaylist: () -> Unit,
    onConfirmPlaylist: (List<Pair<PlaylistEntry, BatchQualityPreset>>) -> Unit,
    onInspectPlaylistItem: (PlaylistEntry) -> Unit,
    onConfirmDirectFile: (DirectFileProbe) -> Unit,
    onDismissDirectProbe: () -> Unit,
    onOpenFile: (TransferItem) -> Unit,
    onMoveFile: (TransferItem) -> Unit,
    onCopyFile: (TransferItem) -> Unit,
    onShareFile: (TransferItem) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRemove: (String) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onRetryFailed: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showStatusMenu by remember { mutableStateOf(false) }
    var showFullOptions by remember(quickSheetUrl) { mutableStateOf(false) }
    var quickModeAudio by remember(quickSheetUrl) { mutableStateOf(false) }
    var categoryTab by remember { mutableIntStateOf(0) } // 0=All, 1=Video, 2=Audio, 3=Torrent
    var playingItem by remember { mutableStateOf<TransferItem?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<TransferItem?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var rangeAnchorId by remember { mutableStateOf<String?>(null) }
    var showMultiDeleteConfirm by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    val countAll = allTransfers.size
    val countActive = allTransfers.count { it.state == DownloadState.QUEUED || it.state == DownloadState.RESOLVING || it.state == DownloadState.DOWNLOADING }
    val countPaused = allTransfers.count { it.state == DownloadState.PAUSED }
    val countDone = allTransfers.count { it.state == DownloadState.FINISHED }
    val countError = allTransfers.count { it.state == DownloadState.ERROR || it.state == DownloadState.NEEDS_LINK }
    val countVideo = allTransfers.count { it.type == DownloadType.VIDEO }
    val countAudio = allTransfers.count { it.type == DownloadType.AUDIO }
    val countTorrent = allTransfers.count { it.type == DownloadType.TORRENT_MAGNET }
    val totalSpeed = allTransfers.sumOf { it.speedBytesPerSec }
    val categoryPool = remember(allTransfers, categoryTab) {
        when (categoryTab) {
            1 -> allTransfers.filter { it.type == DownloadType.VIDEO }
            2 -> allTransfers.filter { it.type == DownloadType.AUDIO }
            3 -> allTransfers.filter { it.type == DownloadType.TORRENT_MAGNET }
            else -> allTransfers
        }
    }
    val scopedAll = categoryPool.size
    val scopedActive = categoryPool.count { it.state == DownloadState.QUEUED || it.state == DownloadState.RESOLVING || it.state == DownloadState.DOWNLOADING }
    val scopedPaused = categoryPool.count { it.state == DownloadState.PAUSED }
    val scopedDone = categoryPool.count { it.state == DownloadState.FINISHED }
    val scopedError = categoryPool.count { it.state == DownloadState.ERROR || it.state == DownloadState.NEEDS_LINK }
    val hasOngoingOrAttention = countActive > 0 || countPaused > 0 || countError > 0

    val visibleTransfers = remember(transfers, categoryTab) {
        when (categoryTab) {
            1 -> transfers.filter { it.type == DownloadType.VIDEO }
            2 -> transfers.filter { it.type == DownloadType.AUDIO }
            3 -> transfers.filter { it.type == DownloadType.TORRENT_MAGNET }
            else -> transfers
        }
    }
    val visibleIdSet = remember(visibleTransfers) { visibleTransfers.map { it.id }.toSet() }
    val activeSelectedIds = remember(selectedIds, visibleIdSet) { selectedIds.intersect(visibleIdSet) }
    val isSelectionMode = activeSelectedIds.isNotEmpty()
    val allVisibleSelected = visibleTransfers.isNotEmpty() && activeSelectedIds.size == visibleTransfers.size
    val selectedItemsList = remember(visibleTransfers, activeSelectedIds) {
        visibleTransfers.filter { it.id in activeSelectedIds }
    }
    val selectedActiveItems = remember(selectedItemsList) {
        selectedItemsList.filter { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.QUEUED || it.state == DownloadState.RESOLVING }
    }
    val selectedResumableItems = remember(selectedItemsList) {
        selectedItemsList.filter { it.state == DownloadState.PAUSED || it.state == DownloadState.ERROR || it.state == DownloadState.NEEDS_LINK }
    }
    val selectedShareableItems = remember(selectedItemsList) {
        selectedItemsList.filter { it.state == DownloadState.FINISHED && FileActionsHelper.isSingleExistingFile(it) }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(52.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_add_link))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Top Header or Contextual Multi-Select Bar
            if (isSelectionMode) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                selectedIds = emptySet()
                                rangeAnchorId = null
                            }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.selection_clear))
                            }
                            Text(
                                text = stringResource(R.string.selection_count, activeSelectedIds.size),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selectedActiveItems.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedActiveItems.forEach { onPause(it.id) }
                                        selectedIds = emptySet()
                                        rangeAnchorId = null
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PauseCircle,
                                        contentDescription = "Pause selected",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            if (selectedResumableItems.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedResumableItems.forEach { onResume(it.id) }
                                        selectedIds = emptySet()
                                        rangeAnchorId = null
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayCircle,
                                        contentDescription = "Resume selected",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            if (selectedShareableItems.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        FileActionsHelper.shareMultipleFiles(context, selectedShareableItems)
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = stringResource(R.string.action_share),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedIds = if (allVisibleSelected) {
                                    emptySet()
                                } else {
                                    visibleIdSet
                                }
                                rangeAnchorId = null
                            }) {
                                Icon(
                                    imageVector = Icons.Default.SelectAll,
                                    contentDescription = stringResource(R.string.selection_select_all),
                                    tint = if (allVisibleSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            IconButton(onClick = { showMultiDeleteConfirm = true }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            } else Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (allTransfers.isNotEmpty()) {
                        Box {
                            IconButton(onClick = { showStatusMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.FilterList,
                                    contentDescription = "Filter status",
                                    tint = if (selectedFilter != TransferFilter.ALL) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showStatusMenu,
                                onDismissRequest = { showStatusMenu = false }
                            ) {
                                val statusItems = listOf(
                                    Triple(TransferFilter.ALL, R.string.filter_all, scopedAll),
                                    Triple(TransferFilter.ACTIVE, R.string.filter_active, scopedActive),
                                    Triple(TransferFilter.PAUSED, R.string.filter_paused, scopedPaused),
                                    Triple(TransferFilter.FINISHED, R.string.filter_done, scopedDone),
                                    Triple(TransferFilter.ERRORS, R.string.filter_errors, scopedError)
                                )
                                statusItems.forEach { (filter, labelRes, cnt) ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${stringResource(labelRes)} ($cnt)",
                                                fontWeight = if (selectedFilter == filter) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selectedFilter == filter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            showStatusMenu = false
                                            onSelectFilter(filter)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.SwapVert,
                            contentDescription = stringResource(R.string.action_sort),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        val options = listOf(
                            DownloadSortOrder.NEWEST to R.string.sort_newest,
                            DownloadSortOrder.ACTIVE_FIRST to R.string.sort_active_first,
                            DownloadSortOrder.LARGEST_FIRST to R.string.sort_largest,
                            DownloadSortOrder.NAME_ASC to R.string.sort_name,
                            DownloadSortOrder.TYPE to R.string.sort_type
                        )
                        options.forEach { (order, labelRes) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(labelRes),
                                        fontWeight = if (order == sortOrder) FontWeight.Bold else FontWeight.Normal,
                                        color = if (order == sortOrder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    showSortMenu = false
                                    onSelectSortOrder(order)
                                }
                            )
                        }
                    }
                    }
                }
            }

            // Auto Clipboard Detection Banner
            if (!copiedLink.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                val shortHost = remember(copiedLink) {
                    if (copiedLink.startsWith("magnet:", ignoreCase = true)) {
                        "Magnet / Torrent"
                    } else {
                        runCatching { URI(copiedLink).host?.removePrefix("www.") }.getOrNull().orEmpty().ifBlank { copiedLink.take(40) }
                    }
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = stringResource(R.string.banner_copied_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = shortHost,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onAcceptCopiedLink,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.btn_download))
                            }
                            OutlinedButton(
                                onClick = onDismissCopiedLink,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.btn_not_now))
                            }
                        }
                    }
                }
            }

            // Compact Live Summary Strip (shown only when downloads are active, paused, or failed)
            if (hasOngoingOrAttention) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Active: $countActive · Done: $countDone",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (totalSpeed > 0L) "${formatBytes(totalSpeed)}/s" else "${allTransfers.size} items",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (countError > 0) {
                                IconButton(onClick = onRetryFailed) {
                                    Icon(
                                        imageVector = Icons.Default.Replay,
                                        contentDescription = stringResource(R.string.action_retry_failed),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            if (countPaused > 0) {
                                IconButton(onClick = onResumeAll) {
                                    Icon(
                                        imageVector = Icons.Default.PlayCircle,
                                        contentDescription = stringResource(R.string.action_resume_all),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (countActive > 0) {
                                IconButton(onClick = onPauseAll) {
                                    Icon(
                                        imageVector = Icons.Default.PauseCircle,
                                        contentDescription = stringResource(R.string.action_pause_all),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Category Tabs: All / Video / Audio / Torrent
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val cats = listOf(
                    Triple(0, R.string.cat_all, countAll),
                    Triple(1, R.string.cat_video, countVideo),
                    Triple(2, R.string.cat_audio, countAudio),
                    Triple(3, R.string.cat_torrent, countTorrent)
                )
                items(cats) { (idx, labelRes, count) ->
                    FilterChip(
                        selected = categoryTab == idx,
                        onClick = { categoryTab = idx },
                        label = {
                            Text(
                                text = "${stringResource(labelRes)}  $count",
                                fontWeight = if (categoryTab == idx) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Smart Scoped Status Pills (shown ONLY when active, paused, or failed items need attention)
            if (hasOngoingOrAttention || selectedFilter != TransferFilter.ALL) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = listOf(
                        Triple(TransferFilter.ALL, R.string.filter_all, scopedAll),
                        Triple(TransferFilter.ACTIVE, R.string.filter_active, scopedActive),
                        Triple(TransferFilter.PAUSED, R.string.filter_paused, scopedPaused),
                        Triple(TransferFilter.FINISHED, R.string.filter_done, scopedDone),
                        Triple(TransferFilter.ERRORS, R.string.filter_errors, scopedError)
                    ).filter { (filter, _, cnt) -> filter == TransferFilter.ALL || cnt > 0 || filter == selectedFilter }
                    items(chips) { (filter, labelRes, count) ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text("${stringResource(labelRes)}  $count") }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (visibleTransfers.isEmpty()) {
                EmptyDownloaderGuide(
                    onAddTap = { showAddDialog = true },
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visibleTransfers, key = { it.id }) { item ->
                        val isSelected = item.id in activeSelectedIds
                        TransferCard(
                            item = item,
                            isSelected = isSelected,
                            inSelectionMode = isSelectionMode,
                            onOpen = {
                                if (isSelectionMode) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                    rangeAnchorId = item.id
                                } else {
                                    if (isPlayableMedia(item)) playingItem = item else onOpenFile(item)
                                }
                            },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val anchorId = rangeAnchorId
                                if (isSelectionMode && anchorId != null && anchorId != item.id) {
                                    val startIdx = visibleTransfers.indexOfFirst { it.id == anchorId }
                                    val endIdx = visibleTransfers.indexOfFirst { it.id == item.id }
                                    if (startIdx >= 0 && endIdx >= 0) {
                                        val range = if (startIdx <= endIdx) startIdx..endIdx else endIdx..startIdx
                                        selectedIds = selectedIds + visibleTransfers.slice(range).map { it.id }
                                    } else {
                                        selectedIds = selectedIds + item.id
                                    }
                                    rangeAnchorId = item.id
                                } else {
                                    selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                    rangeAnchorId = item.id
                                }
                            },
                            onMove = { onMoveFile(item) },
                            onCopy = { onCopyFile(item) },
                            onShare = { onShareFile(item) },
                            onPause = { onPause(item.id) },
                            onResume = { onResume(item.id) },
                            onRemove = { pendingDeleteItem = item },
                            modifier = Modifier.animateItem()
                        )
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }
        }
    }

    // Manual Add Link Dialog (triggered by '+' FAB)
    if (showAddDialog) {
        AddLinkDialog(
            inputError = inputError,
            onDismiss = { showAddDialog = false },
            onSubmit = { url ->
                showAddDialog = false
                onAnalyzeLink(url)
            }
        )
    }

    // Step 2: Instant Quick Sheet ("Reading the video..." -> Video/Audio toggle -> More options | Download)
    if (quickSheetUrl != null && !showFullOptions) {
        val site = SmartLinkDetector.siteLabel(quickSheetUrl).ifBlank { "Video" }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissQuickSheet,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = site,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = onDismissQuickSheet) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                if (isAnalyzing) {
                    Text(
                        text = stringResource(R.string.status_reading_video),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else if (inputError != null) {
                    Text(
                        text = inputError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else if (mediaProbe != null) {
                    Text(
                        text = mediaProbe.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        if (mediaProbe.uploader.isNotBlank()) append(mediaProbe.uploader)
                        if (mediaProbe.durationSec > 0L) {
                            if (isNotEmpty()) append(" · ")
                            append(formatDuration(mediaProbe.durationSec))
                        }
                    }
                    if (meta.isNotBlank()) {
                        Text(text = meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Quick Video / Audio toggle
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !quickModeAudio,
                        onClick = { quickModeAudio = false },
                        leadingIcon = { Icon(Icons.Default.VideoFile, null, modifier = Modifier.size(16.dp)) },
                        label = { Text(stringResource(R.string.picker_video_section)) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = quickModeAudio,
                        onClick = { quickModeAudio = true },
                        leadingIcon = { Icon(Icons.Default.AudioFile, null, modifier = Modifier.size(16.dp)) },
                        label = { Text(stringResource(R.string.picker_audio_section)) },
                        modifier = Modifier.weight(1f)
                    )
                }

                val bestFormat = mediaProbe?.formats?.firstOrNull { it.isAudioOnly == quickModeAudio }
                val saveFolder = if (sortByType) {
                    if (quickModeAudio) "Download/VMDownloader/Audio" else "Download/VMDownloader/Videos"
                } else "Download/VMDownloader"

                if (bestFormat != null) {
                    val sz = bestFormat.approximateSizeBytes?.takeIf { it > 0L }?.let { " · ${formatBytes(it)}" }.orEmpty()
                    Text(
                        text = "${bestFormat.label}$sz",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "${stringResource(R.string.label_saves_to)} $saveFolder",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showFullOptions = true },
                        enabled = mediaProbe != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.btn_more_options))
                    }
                    Button(
                        onClick = {
                            if (mediaProbe != null && bestFormat != null) {
                                onPickMediaFormat(mediaProbe, bestFormat, null)
                            }
                        },
                        enabled = mediaProbe != null && bestFormat != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.btn_download))
                    }
                }
            }
        }
    }

    // Step 3: Full Download Options Screen (Quality Cards, Rename, Save Path, Mobile Data Warning)
    if (showFullOptions && mediaProbe != null) {
        FullDownloadOptionsDialog(
            probe = mediaProbe,
            sortByType = sortByType,
            isMobileData = isMobileData,
            initialAudio = quickModeAudio,
            onBack = { showFullOptions = false },
            onDismiss = {
                showFullOptions = false
                onDismissQuickSheet()
            },
            onDownload = { opt, customName ->
                showFullOptions = false
                onPickMediaFormat(mediaProbe, opt, customName)
            }
        )
    }

    // Playlist Loading Dialog
    if (isProbingPlaylist) {
        AlertDialog(
            onDismissRequest = onDismissPlaylist,
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.playlist_loading_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.playlist_loading_sub),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismissPlaylist) {
                    Text(stringResource(R.string.btn_not_now))
                }
            }
        )
    }

    // Playlist Selection & Batch Quality Dialog (bounded queue: max 2 concurrent)
    if (playlistProbe != null) {
        PlaylistSelectionDialog(
            playlist = playlistProbe,
            onDismiss = onDismissPlaylist,
            onDownload = onConfirmPlaylist,
            onInspectItem = onInspectPlaylistItem
        )
    }

    // Built-in Lightweight Media3 Audio / Video Player
    if (showMultiDeleteConfirm && activeSelectedIds.isNotEmpty()) {
        val count = activeSelectedIds.size
        AlertDialog(
            onDismissRequest = { showMultiDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.selection_delete_title, count), fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = stringResource(R.string.selection_delete_msg, count),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = {
                TextButton(onClick = { showMultiDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val toDelete = activeSelectedIds.toList()
                    showMultiDeleteConfirm = false
                    selectedIds = emptySet()
                    rangeAnchorId = null
                    toDelete.forEach { id -> onRemove(id) }
                }) {
                    Text(
                        stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }

    pendingDeleteItem?.let { itemToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.delete_confirm_title), fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = stringResource(R.string.delete_confirm_msg, itemToDelete.fileName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = itemToDelete.id
                    pendingDeleteItem = null
                    onRemove(id)
                }) {
                    Text(
                        stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }

    val currentPlaying = playingItem
    if (currentPlaying != null) {
        MediaPlayerDialog(
            item = currentPlaying,
            onOpenExternal = { onOpenFile(currentPlaying) },
            onDismiss = { playingItem = null }
        )
    }

    // Direct File Probe Dialog
    if (directFileProbe != null) {
        AlertDialog(
            onDismissRequest = onDismissDirectProbe,
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(text = directFileProbe.fileName, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (directFileProbe.contentLength > 0L) "Size: ${formatBytes(directFileProbe.contentLength)}" else "Size: Unknown",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = if (directFileProbe.supportsResume) "Resume supported" else "Standard download",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = { onConfirmDirectFile(directFileProbe) }) {
                    Text(stringResource(R.string.btn_download))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDirectProbe) {
                    Text(stringResource(R.string.btn_not_now))
                }
            }
        )
    }
}

@Composable
private fun FullDownloadOptionsDialog(
    probe: MediaProbeResult,
    sortByType: Boolean,
    isMobileData: Boolean,
    initialAudio: Boolean,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onDownload: (MediaFormatOption, String?) -> Unit
) {
    val videoFormats = probe.formats.filter { !it.isAudioOnly }
    val audioFormats = probe.formats.filter { it.isAudioOnly }
    var tab by remember { mutableIntStateOf(if (initialAudio && audioFormats.isNotEmpty()) 1 else 0) }
    val list = if (tab == 0) videoFormats else audioFormats
    var selectedId by remember(tab) { mutableStateOf(list.firstOrNull()?.formatId.orEmpty()) }
    val selectedOption = list.firstOrNull { it.formatId == selectedId } ?: list.firstOrNull()
    var editableName by remember(probe.url) { mutableStateOf(probe.title.replace(Regex("[\\/:*?\"<>|]"), "_").take(80)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = stringResource(R.string.title_download_options),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = probe.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = buildString {
                                append(SmartLinkDetector.siteLabel(probe.url).ifBlank { "Media" })
                                if (probe.durationSec > 0L) append(" · ${formatDuration(probe.durationSec)}")
                            }
                            Text(text = meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    // Video / Audio Segmented Chips
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            FilterChip(
                                selected = tab == 0,
                                onClick = { tab = 0 },
                                leadingIcon = { Icon(Icons.Default.VideoFile, null, modifier = Modifier.size(16.dp)) },
                                label = { Text("${stringResource(R.string.picker_video_section)} (${videoFormats.size})") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = tab == 1,
                                onClick = { tab = 1 },
                                leadingIcon = { Icon(Icons.Default.AudioFile, null, modifier = Modifier.size(16.dp)) },
                                label = { Text("${stringResource(R.string.picker_audio_section)} (${audioFormats.size})") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Quality Cards
                    items(list, key = { it.formatId }) { opt ->
                        val isSelected = selectedOption?.formatId == opt.formatId
                        val isFast = DirectMediaStreamFetcher.isEligible(opt)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedId = opt.formatId },
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = if (opt.isAudioOnly) Icons.Default.AudioFile else Icons.Default.VideoFile,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        val sizeText = opt.approximateSizeBytes?.takeIf { it > 0L }?.let { " · ${formatBytes(it)}" }.orEmpty()
                                        Text(
                                            text = "${opt.label}$sizeText",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = if (isFast) stringResource(R.string.badge_fast_direct) else stringResource(R.string.badge_hd_merge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isFast) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Editable File Name
                    item {
                        Text(
                            text = stringResource(R.string.label_file_name),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = editableName,
                            onValueChange = { editableName = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = false,
                            maxLines = 3,
                            suffix = { Text(".${selectedOption?.extension ?: "mp4"}") }
                        )
                    }

                    // Save to Path Card
                    item {
                        val saveFolder = if (sortByType) {
                            if (tab == 1) "Download/VMDownloader/Audio" else "Download/VMDownloader/Videos"
                        } else "Download/VMDownloader"
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = stringResource(R.string.label_save_to),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = saveFolder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                if (sortByType) {
                                    Text(
                                        text = stringResource(R.string.label_sorted_by_type),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Mobile Data Notice
                    if (isMobileData) {
                        item {
                            val est = selectedOption?.approximateSizeBytes?.takeIf { it > 0L }?.let { formatBytes(it) } ?: ""
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (est.isNotBlank()) "You're on mobile data. This is $est." else "You're on mobile data.",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }

                // Sticky Bottom Summary + Download CTA
                HorizontalDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedOption != null) {
                        val sz = selectedOption.approximateSizeBytes?.takeIf { it > 0L }?.let { " · ${formatBytes(it)}" }.orEmpty()
                        Text(
                            text = "${selectedOption.label}$sz",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { if (selectedOption != null) onDownload(selectedOption, editableName) },
                        enabled = selectedOption != null,
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.btn_download), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddLinkDialog(
    inputError: String?,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(stringResource(R.string.action_add_link), fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text(stringResource(R.string.hint_paste_link_short), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = {
                        IconButton(onClick = {
                            val clip = clipboard.getText()?.text?.trim().orEmpty()
                            if (clip.isNotBlank()) text = clip
                        }) {
                            Icon(Icons.Default.ContentPaste, contentDescription = stringResource(R.string.action_paste), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                )
                if (inputError != null) {
                    Text(text = inputError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(text) },
                enabled = text.isNotBlank(),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.height(40.dp)
            ) {
                Text(stringResource(R.string.btn_download), fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_not_now), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun EmptyDownloaderGuide(onAddTap: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.empty_downloads),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        GuideRow(Icons.Default.VideoFile, stringResource(R.string.guide_video_title), stringResource(R.string.guide_video_sub), onAddTap)
        GuideRow(Icons.Default.AudioFile, stringResource(R.string.guide_audio_title), stringResource(R.string.guide_audio_sub), onAddTap)
        GuideRow(Icons.Default.Link, stringResource(R.string.guide_torrent_title), stringResource(R.string.guide_torrent_sub), onAddTap)
    }
}

@Composable
private fun GuideRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TransferCard(
    item: TransferItem,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val isSingleFile = remember(item.savePath, item.state) {
        item.state == DownloadState.FINISHED && FileActionsHelper.isSingleExistingFile(item)
    }
    val typeIcon = when (item.type) {
        DownloadType.VIDEO -> Icons.Default.VideoFile
        DownloadType.AUDIO -> Icons.Default.AudioFile
        DownloadType.TORRENT_MAGNET -> Icons.Default.Link
        else -> Icons.Default.InsertDriveFile
    }
    val extBadge = remember(item.fileName, item.savePath, item.type) {
        val ext = java.io.File(item.savePath.ifBlank { item.fileName }).extension.uppercase()
        ext.takeIf { it.length in 2..5 } ?: when (item.type) {
            DownloadType.TORRENT_MAGNET -> "TORRENT"
            else -> item.type.name
        }
    }
    val metaLine = remember(item.state, item.downloadedBytes, item.totalBytes, item.speedBytesPerSec, extBadge) {
        when (item.state) {
            DownloadState.FINISHED -> "$extBadge · ${formatBytes(maxOf(item.totalBytes, item.downloadedBytes))}"
            DownloadState.DOWNLOADING -> buildString {
                append(formatBytes(item.downloadedBytes))
                if (item.totalBytes > 0L) append(" / ${formatBytes(item.totalBytes)}")
                if (item.speedBytesPerSec > 0L) append(" · ${formatBytes(item.speedBytesPerSec)}/s")
            }
            else -> buildString {
                append("$extBadge · ${item.state.name}")
                if (item.downloadedBytes > 0L) append(" · ${formatBytes(item.downloadedBytes)}")
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = {
                    if (inSelectionMode || (item.state == DownloadState.FINISHED && item.savePath.isNotBlank())) {
                        onOpen()
                    }
                },
                onLongClick = onLongPress
            ),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f) else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            // Row 1: Full-width title row (nearly 2x more characters visible!)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (item.state == DownloadState.ERROR) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = typeIcon,
                        contentDescription = null,
                        tint = if (item.state == DownloadState.ERROR) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = item.fileName,
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            // Progress bar only when downloading/incomplete
            if (item.totalBytes > 0L && item.state != DownloadState.FINISHED) {
                Spacer(modifier = Modifier.height(7.dp))
                LinearProgressIndicator(
                    progress = { item.progress },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp))
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Row 2: Concise metadata on left + compact 32dp symbolic buttons on right
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = metaLine,
                    fontSize = 11.5.sp,
                    color = if (item.state == DownloadState.DOWNLOADING) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!inSelectionMode) Row(verticalAlignment = Alignment.CenterVertically) {
                    when {
                        item.state == DownloadState.FINISHED && item.savePath.isNotBlank() -> {
                            val playable = isPlayableMedia(item)
                            IconButton(onClick = onOpen, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    imageVector = if (playable) Icons.Default.PlayArrow else Icons.Default.OpenInNew,
                                    contentDescription = if (playable) "Play" else "Open",
                                    tint = if (playable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        item.state == DownloadState.DOWNLOADING || item.state == DownloadState.QUEUED -> {
                            IconButton(onClick = onPause, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Pause, contentDescription = "Pause", modifier = Modifier.size(19.dp))
                            }
                        }
                        item.state == DownloadState.ERROR -> {
                            IconButton(onClick = onResume, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Refresh, contentDescription = "Retry", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                            }
                        }
                        item.state != DownloadState.FINISHED -> {
                            IconButton(onClick = onResume, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Resume", modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                    if (isSingleFile) {
                        Box {
                            IconButton(onClick = { showMenu = true }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.action_more), modifier = Modifier.size(18.dp))
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Default.DriveFileMove, contentDescription = null) },
                                    text = { Text(stringResource(R.string.action_move_to_folder)) },
                                    onClick = {
                                        showMenu = false
                                        onMove()
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Default.FileCopy, contentDescription = null) },
                                    text = { Text(stringResource(R.string.action_copy_to_folder)) },
                                    onClick = {
                                        showMenu = false
                                        onCopy()
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                    text = { Text(stringResource(R.string.action_share)) },
                                    onClick = {
                                        showMenu = false
                                        onShare()
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            val hint = item.errorHint
            if (!hint.isNullOrBlank()) {
                Text(
                    text = hint,
                    fontSize = 11.sp,
                    color = if (item.state == DownloadState.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun formatDuration(totalSec: Long): String {
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
private fun PlaylistSelectionDialog(
    playlist: PlaylistProbeResult,
    onDismiss: () -> Unit,
    onDownload: (List<Pair<PlaylistEntry, BatchQualityPreset>>) -> Unit,
    onInspectItem: (PlaylistEntry) -> Unit
) {
    var selectedIds by remember(playlist.playlistUrl) {
        mutableStateOf(playlist.entries.map { it.id }.toSet())
    }
    var itemAudioIds by remember(playlist.playlistUrl) {
        mutableStateOf(setOf<String>())
    }
    var videoPreset by remember { mutableStateOf(BatchQualityPreset.V1080) }
    var audioPreset by remember { mutableStateOf(BatchQualityPreset.MP3) }
    var showVideoMenu by remember { mutableStateOf(false) }
    var showAudioMenu by remember { mutableStateOf(false) }

    val videoPresets = remember { BatchQualityPreset.entries.filter { !it.isAudioOnly } }
    val audioPresets = remember { BatchQualityPreset.entries.filter { it.isAudioOnly } }
    val selectedEntries = playlist.entries.filter { it.id in selectedIds }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${playlist.entries.size} items · ${stringResource(R.string.playlist_queue_limit_note)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // 2 sleek side-by-side dropdown pills (no horizontal swipe, all options visible on tap)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Video quality dropdown pill
                    Box(modifier = Modifier.weight(1.2f)) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showVideoMenu = true },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.VideoFile, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(videoPreset.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                }
                                Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                        }
                        DropdownMenu(expanded = showVideoMenu, onDismissRequest = { showVideoMenu = false }) {
                            videoPresets.forEach { preset ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = preset.label,
                                            fontWeight = if (preset == videoPreset) FontWeight.Bold else FontWeight.Normal,
                                            color = if (preset == videoPreset) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        videoPreset = preset
                                        showVideoMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Audio format dropdown pill
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showAudioMenu = true },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AudioFile, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(audioPreset.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                }
                                Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                        }
                        DropdownMenu(expanded = showAudioMenu, onDismissRequest = { showAudioMenu = false }) {
                            audioPresets.forEach { preset ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = preset.label,
                                            fontWeight = if (preset == audioPreset) FontWeight.Bold else FontWeight.Normal,
                                            color = if (preset == audioPreset) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        audioPreset = preset
                                        showAudioMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Select All / Clear / All Audio quick toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedIds.size}/${playlist.entries.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = { itemAudioIds = emptySet() }) {
                            Icon(Icons.Default.VideoFile, null, modifier = Modifier.size(16.dp))
                        }
                        TextButton(onClick = { itemAudioIds = playlist.entries.map { it.id }.toSet() }) {
                            Icon(Icons.Default.AudioFile, null, modifier = Modifier.size(16.dp))
                        }
                        TextButton(onClick = { selectedIds = playlist.entries.map { it.id }.toSet() }) {
                            Text(stringResource(R.string.playlist_select_all))
                        }
                        TextButton(onClick = { selectedIds = emptySet() }) {
                            Text(stringResource(R.string.action_clear))
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Scrollable entry list with per-item Video/Audio toggle & Tune live quality peek
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(playlist.entries, key = { it.id }) { entry ->
                        val checked = entry.id in selectedIds
                        val isAudioMode = entry.id in itemAudioIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedIds = if (checked) selectedIds - entry.id else selectedIds + entry.id
                                }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        if (entry.durationSec > 0L) append(formatDuration(entry.durationSec) + " · ")
                                        append(if (isAudioMode) audioPreset.label else videoPreset.label)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isAudioMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    itemAudioIds = if (isAudioMode) itemAudioIds - entry.id else itemAudioIds + entry.id
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (isAudioMode) Icons.Default.AudioFile else Icons.Default.VideoFile,
                                    contentDescription = if (isAudioMode) "Audio" else "Video",
                                    tint = if (isAudioMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { onInspectItem(entry) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = stringResource(R.string.playlist_custom_quality),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Text(stringResource(R.string.btn_not_now))
                    }
                    Button(
                        onClick = {
                            val pairs = selectedEntries.map { entry ->
                                val preset = if (entry.id in itemAudioIds) audioPreset else videoPreset
                                entry to preset
                            }
                            onDownload(pairs)
                        },
                        enabled = selectedEntries.isNotEmpty(),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.weight(1.6f).height(42.dp)
                    ) {
                        Text(stringResource(R.string.playlist_download_selected, selectedEntries.size), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
