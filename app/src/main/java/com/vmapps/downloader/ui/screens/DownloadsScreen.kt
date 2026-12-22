package com.vmapps.downloader.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vmapps.downloader.R
import com.vmapps.downloader.data.model.DownloadState
import com.vmapps.downloader.data.model.TransferFilter
import com.vmapps.downloader.data.model.TransferItem
import com.vmapps.downloader.engine.DirectFileProbe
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
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    var linkInput by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = linkInput,
            onValueChange = { linkInput = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(stringResource(R.string.hint_paste_link)) },
            isError = inputError != null,
            trailingIcon = {
                IconButton(onClick = {
                    val clip = clipboard.getText()?.text?.trim().orEmpty()
                    if (clip.isNotBlank()) linkInput = clip
                }) {
                    Icon(Icons.Default.ContentPaste, contentDescription = "Paste")
                }
            }
        )
        if (inputError != null) {
            Text(
                text = inputError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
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
                Text(
                    text = stringResource(R.string.status_fetching_formats),
                    modifier = Modifier.padding(start = 8.dp)
                )
            } else {
                Icon(Icons.Default.Download, contentDescription = null)
                Text(
                    text = stringResource(R.string.btn_download),
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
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

        Spacer(modifier = Modifier.height(12.dp))
        if (transfers.isEmpty()) {
            Text(
                text = stringResource(R.string.empty_downloads),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp)
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(transfers, key = { it.id }) { item ->
                    TransferCard(
                        item = item,
                        onOpen = { onOpenFile(item) },
                        onPause = { onPause(item.id) },
                        onResume = { onResume(item.id) },
                        onRemove = { onRemove(item.id) }
                    )
                }
            }
        }
    }

    // Real Video & Audio Quality Picker Dialog
    if (mediaProbe != null) {
        val videoFormats = mediaProbe.formats.filter { !it.isAudioOnly }
        val audioFormats = mediaProbe.formats.filter { it.isAudioOnly }

        AlertDialog(
            onDismissRequest = onDismissMediaProbe,
            title = {
                Text(
                    text = mediaProbe.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (mediaProbe.uploader.isNotBlank()) {
                        item {
                            Text(
                                text = mediaProbe.uploader,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (videoFormats.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.picker_video_section),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(videoFormats, key = { it.formatId }) { option ->
                            FormatPickerRow(option = option) {
                                linkInput = ""
                                onPickMediaFormat(mediaProbe, option)
                            }
                        }
                    }

                    if (audioFormats.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.picker_audio_section),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        items(audioFormats, key = { it.formatId }) { option ->
                            FormatPickerRow(option = option) {
                                linkInput = ""
                                onPickMediaFormat(mediaProbe, option)
                            }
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
private fun FormatPickerRow(option: MediaFormatOption, onClick: () -> Unit) {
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
            Text(
                text = option.label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 10.dp)
            )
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
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.titleMedium,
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
                if (item.state == DownloadState.FINISHED && item.savePath.isNotBlank()) {
                    IconButton(onClick = onOpen) {
                        Icon(Icons.Default.OpenInNew, contentDescription = "Open")
                    }
                } else if (item.state == DownloadState.DOWNLOADING || item.state == DownloadState.QUEUED) {
                    IconButton(onClick = onPause) {
                        Icon(Icons.Default.Pause, contentDescription = "Pause")
                    }
                } else if (item.state != DownloadState.FINISHED) {
                    IconButton(onClick = onResume) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Resume")
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove")
                }
            }

            if (item.totalBytes > 0L && item.state != DownloadState.FINISHED) {
                Spacer(modifier = Modifier.height(6.dp))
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
