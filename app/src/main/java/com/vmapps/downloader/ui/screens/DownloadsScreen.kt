package com.vmapps.downloader.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SwapVert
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.vmapps.downloader.R
import com.vmapps.downloader.data.model.DownloadState
import com.vmapps.downloader.data.model.DownloadType
import com.vmapps.downloader.data.model.SmartLinkDetector
import com.vmapps.downloader.data.model.TransferFilter
import com.vmapps.downloader.data.model.TransferItem
import com.vmapps.downloader.engine.DirectFileProbe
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
                                        contentDescription = stringResource(R.string.cd_pause_selected),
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
                                        contentDescription = stringResource(R.string.cd_resume_selected),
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
                                    contentDescription = stringResource(R.string.cd_filter_status),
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
