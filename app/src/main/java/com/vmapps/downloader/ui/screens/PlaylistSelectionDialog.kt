package com.vmapps.downloader.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vmapps.downloader.R
import com.vmapps.downloader.engine.PlaylistEntry
import com.vmapps.downloader.engine.PlaylistProbeResult
import com.vmapps.downloader.ui.BatchQualityPreset


internal fun formatDuration(totalSec: Long): String {
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
internal fun PlaylistSelectionDialog(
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
