package com.vmapps.downloader.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.vmapps.downloader.ui.formatBytes

@Composable
fun DownloadsScreen(
    transfers: List<TransferItem>,
    selectedFilter: TransferFilter,
    inputError: String?,
    isAnalyzing: Boolean,
    mediaProbe: MediaProbeResult?,
    directFileProbe: DirectFileProbe?,
    onSelectFilter: (TransferFilter) -> Unit,
    onAnalyzeLink: (String) -> Unit,
    onPickMediaFormat: (MediaProbeResult, MediaFormatOption) -> Unit,
    onDismissMediaProbe: () -> Unit,
    onConfirmDirectFile: (DirectFileProbe) -> Unit,
    onDismissDirectProbe: () -> Unit,
    onOpenFile: (TransferItem) -> Unit,
    onOpenMagnet: (String) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    var linkInput by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    val detectedType = remember(linkInput) {
        if (linkInput.isBlank()) null else SmartLinkDetector.detect(linkInput.trim())
    }
    val detectedLabel = remember(linkInput) {
        val trimmed = linkInput.trim()
        when {
            trimmed.isBlank() -> null
            detectedType == DownloadType.TORRENT_MAGNET -> "Torrent / Magnet"
            detectedType == DownloadType.VIDEO -> "${SmartLinkDetector.siteLabel(trimmed).ifBlank { "Video" }} · Video / Audio"
            detectedType == DownloadType.AUDIO -> "Direct Audio"
            detectedType == DownloadType.CLOUD_LINK -> "Cloud File"
            else -> "Direct File"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
            if (transfers.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "${transfers.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Smart Link Composer Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                OutlinedTextField(
                    value = linkInput,
                    onValueChange = { linkInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.hint_paste_link)) },
                    isError = inputError != null,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (linkInput.isNotEmpty()) {
                                IconButton(onClick = { linkInput = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear))
                                }
                            }
                            IconButton(onClick = {
                                val clip = clipboard.getText()?.text?.trim().orEmpty()
                                if (clip.isNotBlank()) linkInput = clip
                            }) {
                                Icon(Icons.Default.ContentPaste, contentDescription = stringResource(R.string.action_paste))
                            }
                        }
                    }
                )

                if (detectedLabel != null && inputError == null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    AssistChip(
                        onClick = {},
                        leadingIcon = {
                            Icon(
                                imageVector = when (detectedType) {
                                    DownloadType.VIDEO -> Icons.Default.VideoFile
                                    DownloadType.AUDIO -> Icons.Default.AudioFile
                                    DownloadType.TORRENT_MAGNET -> Icons.Default.Link
                                    else -> Icons.Default.InsertDriveFile
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(detectedLabel, style = MaterialTheme.typography.labelMedium) }
                    )
                }

                if (inputError != null) {
                    Text(
                        text = inputError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                val ctaLabel = when {
                    isAnalyzing -> stringResource(R.string.status_fetching_formats)
                    detectedType == DownloadType.TORRENT_MAGNET -> stringResource(R.string.btn_add_magnet)
                    detectedType == DownloadType.VIDEO -> stringResource(R.string.btn_fetch_formats)
                    else -> stringResource(R.string.btn_download)
                }
                Button(
                    onClick = { onAnalyzeLink(linkInput) },
                    enabled = !isAnalyzing && linkInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isAnalyzing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = if (detectedType == DownloadType.TORRENT_MAGNET) Icons.Default.Link else Icons.Default.Download,
                            contentDescription = null
                        )
                    }
                    Text(text = ctaLabel, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Filter Row
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val chips = listOf(
                TransferFilter.ALL to R.string.filter_all,
                TransferFilter.ACTIVE to R.string.filter_active,
                TransferFilter.PAUSED to R.string.filter_paused,
                TransferFilter.FINISHED to R.string.filter_done,
                TransferFilter.ERRORS to R.string.filter_errors
            )
            items(chips) { (filter, labelRes) ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(stringResource(labelRes)) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (transfers.isEmpty()) {
            EmptyDownloaderGuide(modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(transfers, key = { it.id }) { item ->
                    TransferCard(
                        item = item,
                        onOpen = { onOpenFile(item) },
                        onOpenMagnet = { onOpenMagnet(item.url) },
                        onPause = { onPause(item.id) },
                        onResume = { onResume(item.id) },
                        onRemove = { onRemove(item.id) }
                    )
                }
            }
        }
    }

    // Enhanced Video & Audio Format Picker Dialog with Tabs, Duration & FAST/HD Badges
    if (mediaProbe != null) {
        val videoFormats = mediaProbe.formats.filter { !it.isAudioOnly }
        val audioFormats = mediaProbe.formats.filter { it.isAudioOnly }
        var pickerTab by remember(mediaProbe.url) { mutableIntStateOf(if (videoFormats.isNotEmpty()) 0 else 1) }

        AlertDialog(
            onDismissRequest = onDismissMediaProbe,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = mediaProbe.title,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val meta = buildString {
                        if (mediaProbe.uploader.isNotBlank()) append(mediaProbe.uploader)
                        if (mediaProbe.durationSec > 0L) {
                            if (isNotEmpty()) append(" · ")
                            append(formatDuration(mediaProbe.durationSec))
                        }
                    }
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = pickerTab == 0,
                            onClick = { pickerTab = 0 },
                            leadingIcon = { Icon(Icons.Default.VideoFile, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("${stringResource(R.string.picker_video_section)} (${videoFormats.size})") }
                        )
                        FilterChip(
                            selected = pickerTab == 1,
                            onClick = { pickerTab = 1 },
                            leadingIcon = { Icon(Icons.Default.AudioFile, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("${stringResource(R.string.picker_audio_section)} (${audioFormats.size})") }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider()
                    val visible = if (pickerTab == 0) videoFormats else audioFormats
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(visible, key = { it.formatId }) { option ->
                            FormatPickerRow(option = option) {
                                linkInput = ""
                                onPickMediaFormat(mediaProbe, option)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismissMediaProbe) {
                    Text(stringResource(R.string.update_dialog_later))
                }
            }
        )
    }

    // Direct File Probe Confirmation Dialog
    if (directFileProbe != null) {
        AlertDialog(
            onDismissRequest = onDismissDirectProbe,
            title = { Text(text = directFileProbe.fileName, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (directFileProbe.contentLength > 0L) {
                            "Size: ${formatBytes(directFileProbe.contentLength)}"
                        } else {
                            "Size: Unknown"
                        },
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
                Button(onClick = {
                    linkInput = ""
                    onConfirmDirectFile(directFileProbe)
                }) {
                    Text(stringResource(R.string.btn_download))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDirectProbe) {
                    Text(stringResource(R.string.update_dialog_later))
                }
            }
        )
    }
}

@Composable
private fun EmptyDownloaderGuide(modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.empty_downloads),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        GuideRow(
            icon = Icons.Default.VideoFile,
            title = stringResource(R.string.guide_video_title),
            subtitle = stringResource(R.string.guide_video_sub)
        )
        GuideRow(
            icon = Icons.Default.AudioFile,
            title = stringResource(R.string.guide_audio_title),
            subtitle = stringResource(R.string.guide_audio_sub)
        )
        GuideRow(
            icon = Icons.Default.Link,
            title = stringResource(R.string.guide_torrent_title),
            subtitle = stringResource(R.string.guide_torrent_sub)
        )
    }
}

@Composable
private fun GuideRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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

@Composable
private fun FormatPickerRow(option: MediaFormatOption, onClick: () -> Unit) {
    val isFastDirect = DirectMediaStreamFetcher.isEligible(option)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (option.isAudioOnly) Icons.Default.AudioFile else Icons.Default.VideoFile,
                contentDescription = null,
                tint = if (option.isAudioOnly) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isFastDirect) stringResource(R.string.badge_fast_direct) else stringResource(R.string.badge_hd_merge),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isFastDirect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        val sizeText = option.approximateSizeBytes?.takeIf { it > 0L }?.let { formatBytes(it) } ?: "Auto"
        Text(
            text = sizeText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TransferCard(
    item: TransferItem,
    onOpen: () -> Unit,
    onOpenMagnet: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit
) {
    val typeIcon = when (item.type) {
        DownloadType.VIDEO -> Icons.Default.VideoFile
        DownloadType.AUDIO -> Icons.Default.AudioFile
        DownloadType.TORRENT_MAGNET -> Icons.Default.Link
        else -> Icons.Default.InsertDriveFile
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (item.state == DownloadState.ERROR) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.secondaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = typeIcon,
                        contentDescription = null,
                        tint = if (item.state == DownloadState.ERROR) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.type.name} · ${item.state.name} · ${formatBytes(item.downloadedBytes)}" +
                            if (item.totalBytes > 0L) " / ${formatBytes(item.totalBytes)}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                when {
                    item.type == DownloadType.TORRENT_MAGNET -> {
                        IconButton(onClick = onOpenMagnet) {
                            Icon(Icons.Default.OpenInNew, contentDescription = "Open magnet")
                        }
                    }
                    item.state == DownloadState.FINISHED && item.savePath.isNotBlank() -> {
                        IconButton(onClick = onOpen) {
                            Icon(Icons.Default.OpenInNew, contentDescription = "Open")
                        }
                    }
                    item.state == DownloadState.DOWNLOADING || item.state == DownloadState.QUEUED -> {
                        IconButton(onClick = onPause) {
                            Icon(Icons.Default.Pause, contentDescription = "Pause")
                        }
                    }
                    item.state == DownloadState.ERROR -> {
                        IconButton(onClick = onResume) {
                            Icon(Icons.Default.Refresh, contentDescription = "Retry")
                        }
                    }
                    item.state != DownloadState.FINISHED -> {
                        IconButton(onClick = onResume) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Resume")
                        }
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove")
                }
            }

            if (item.totalBytes > 0L && item.state != DownloadState.FINISHED) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { item.progress },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (item.speedBytesPerSec > 0L) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${formatBytes(item.speedBytesPerSec)}/s",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            val hint = item.errorHint
            if (!hint.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.state == DownloadState.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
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
