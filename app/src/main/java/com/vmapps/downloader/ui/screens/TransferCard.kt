package com.vmapps.downloader.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vmapps.downloader.R
import com.vmapps.downloader.data.model.DownloadState
import com.vmapps.downloader.data.model.DownloadType
import com.vmapps.downloader.data.model.TransferItem
import com.vmapps.downloader.ui.FileActionsHelper
import com.vmapps.downloader.ui.components.isPlayableMedia
import com.vmapps.downloader.ui.formatBytes


@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TransferCard(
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
                                    contentDescription = if (playable) stringResource(R.string.cd_play) else stringResource(R.string.cd_open),
                                    tint = if (playable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        item.state == DownloadState.DOWNLOADING || item.state == DownloadState.QUEUED -> {
                            IconButton(onClick = onPause, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Pause, contentDescription = stringResource(R.string.cd_pause), modifier = Modifier.size(19.dp))
                            }
                        }
                        item.state == DownloadState.ERROR -> {
                            IconButton(onClick = onResume, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.cd_retry), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                            }
                        }
                        item.state != DownloadState.FINISHED -> {
                            IconButton(onClick = onResume, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.cd_resume), modifier = Modifier.size(19.dp))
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
