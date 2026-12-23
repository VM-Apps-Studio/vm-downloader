package com.vmapps.downloader.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.vmapps.downloader.R
import com.vmapps.downloader.data.model.DownloadType
import com.vmapps.downloader.data.model.TransferItem
import com.vmapps.downloader.ui.formatBytes
import kotlinx.coroutines.delay
import java.io.File

private val playableAudioExts = setOf("mp3", "m4a", "opus", "ogg", "wav", "flac", "aac")
private val playableVideoExts = setOf("mp4", "mkv", "webm", "mov", "3gp", "m4v")

fun isAudioFile(item: TransferItem): Boolean {
    val ext = File(item.savePath).extension.lowercase()
    return ext in playableAudioExts || (item.type == DownloadType.AUDIO && ext !in playableVideoExts)
}

fun isPlayableMedia(item: TransferItem): Boolean {
    if (item.savePath.isBlank()) return false
    val file = File(item.savePath)
    if (!file.exists()) return false
    val ext = file.extension.lowercase()
    return ext in playableAudioExts || ext in playableVideoExts
}

@Composable
fun MediaPlayerDialog(
    item: TransferItem,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isAudio = remember(item.savePath) { isAudioFile(item) }
    val primary = MaterialTheme.colorScheme.primary

    var isPlaying by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isFullscreen by remember { mutableStateOf(false) }

    val exoPlayer = remember(item.savePath) {
        ExoPlayer.Builder(context).build().apply {
            val mediaItem = MediaItem.fromUri(File(item.savePath).toURI().toString())
            setMediaItem(mediaItem)
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackError = error.localizedMessage ?: "Unsupported format"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, isPlaying) {
        while (true) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (durationMs <= 0L) {
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
            delay(300L)
        }
    }

    val extLabel = File(item.savePath).extension.uppercase().ifBlank { if (isAudio) "AUDIO" else "VIDEO" }
    val sizeLabel = if (item.totalBytes > 0L) formatBytes(item.totalBytes) else ""

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        if (isAudio) {
            AudioPlayerCard(
                title = item.fileName,
                subtitle = listOfNotNull(extLabel, sizeLabel.takeIf { it.isNotBlank() }).joinToString(" · "),
                primary = primary,
                isPlaying = isPlaying,
                currentPosMs = currentPosMs,
                durationMs = durationMs,
                error = playbackError,
                onSeek = { exoPlayer.seekTo(it) },
                onBack10 = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                onFwd10 = {
                    val target = exoPlayer.currentPosition + 10_000L
                    exoPlayer.seekTo(if (durationMs > 0L) target.coerceAtMost(durationMs) else target)
                },
                onTogglePlay = {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                },
                onOpenExternal = {
                    onDismiss()
                    onOpenExternal()
                },
                onDismiss = onDismiss
            )
        } else {
            VideoPlayerSurface(
                exoPlayer = exoPlayer,
                title = item.fileName,
                badge = extLabel,
                primary = primary,
                isPlaying = isPlaying,
                controlsVisible = controlsVisible,
                isFullscreen = isFullscreen,
                currentPosMs = currentPosMs,
                durationMs = durationMs,
                error = playbackError,
                onToggleControls = { controlsVisible = !controlsVisible },
                onToggleFullscreen = { isFullscreen = !isFullscreen },
                onSeek = { exoPlayer.seekTo(it) },
                onBack10 = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                onFwd10 = {
                    val target = exoPlayer.currentPosition + 10_000L
                    exoPlayer.seekTo(if (durationMs > 0L) target.coerceAtMost(durationMs) else target)
                },
                onTogglePlay = {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                },
                onOpenExternal = {
                    onDismiss()
                    onOpenExternal()
                },
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
private fun AudioPlayerCard(
    title: String,
    subtitle: String,
    primary: Color,
    isPlaying: Boolean,
    currentPosMs: Long,
    durationMs: Long,
    error: String?,
    onSeek: (Long) -> Unit,
    onBack10: () -> Unit,
    onFwd10: () -> Unit,
    onTogglePlay: () -> Unit,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF0E1525),
        tonalElevation = 12.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            primary.copy(alpha = 0.24f),
                            Color(0xFF0E1525),
                            Color(0xFF0A0F1B)
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = primary.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Row {
                        IconButton(onClick = onOpenExternal) {
                            Icon(Icons.Default.OpenInNew, contentDescription = stringResource(R.string.player_open_external), tint = Color.White.copy(alpha = 0.85f))
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.player_close), tint = Color.White.copy(alpha = 0.85f))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Soft glowing audio emblem
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(primary.copy(alpha = 0.45f), primary.copy(alpha = 0.10f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(primary.copy(alpha = 0.26f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (error != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = error, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onOpenExternal) {
                        Text(stringResource(R.string.player_open_external))
                    }
                } else {
                    Spacer(modifier = Modifier.height(14.dp))
                    val safeDuration = durationMs.coerceAtLeast(1L)
                    Slider(
                        value = (currentPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { onSeek((it * safeDuration).toLong()) },
                        colors = SliderDefaults.colors(
                            thumbColor = primary,
                            activeTrackColor = primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatTimeMs(currentPosMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                        Text(formatTimeMs(durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack10, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Replay10, contentDescription = "-10s", tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(primary)
                                .clickable(onClick = onTogglePlay),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color(0xFF06101F),
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        IconButton(onClick = onFwd10, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Forward10, contentDescription = "+10s", tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoPlayerSurface(
    exoPlayer: ExoPlayer,
    title: String,
    badge: String,
    primary: Color,
    isPlaying: Boolean,
    controlsVisible: Boolean,
    isFullscreen: Boolean,
    currentPosMs: Long,
    durationMs: Long,
    error: String?,
    onToggleControls: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onSeek: (Long) -> Unit,
    onBack10: () -> Unit,
    onFwd10: () -> Unit,
    onTogglePlay: () -> Unit,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit
) {
    val containerModifier = if (isFullscreen) {
        Modifier
            .fillMaxSize()
            .background(Color(0xFF070B14))
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF070B14))
    }

    Box(modifier = containerModifier) {
        val videoBoxModifier = if (isFullscreen) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9.5f)
        }

        Box(
            modifier = videoBoxModifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggleControls
                )
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = exoPlayer
                    }
                },
                update = { it.player = exoPlayer },
                modifier = Modifier.fillMaxSize()
            )

            if (error != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(error, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = onOpenExternal) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.player_open_external))
                        }
                    }
                }
            } else {
                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.70f),
                                        Color.Black.copy(alpha = 0.12f),
                                        Color.Black.copy(alpha = 0.78f)
                                    )
                                )
                            )
                    ) {
                        // Top bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = primary.copy(alpha = 0.25f)
                            ) {
                                Text(
                                    text = badge,
                                    color = primary,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = title,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onOpenExternal) {
                                Icon(Icons.Default.OpenInNew, contentDescription = stringResource(R.string.player_open_external), tint = Color.White)
                            }
                            IconButton(onClick = onToggleFullscreen) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                    contentDescription = "Fullscreen",
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.player_close), tint = Color.White)
                            }
                        }

                        // Center floating symbolic controls
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(22.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onBack10,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                            ) {
                                Icon(Icons.Default.Replay10, contentDescription = "-10s", tint = Color.White)
                            }
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(primary.copy(alpha = 0.92f))
                                    .clickable(onClick = onTogglePlay),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color(0xFF06101F),
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                            IconButton(
                                onClick = onFwd10,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                            ) {
                                Icon(Icons.Default.Forward10, contentDescription = "+10s", tint = Color.White)
                            }
                        }

                        // Bottom seek bar
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            val safeDuration = durationMs.coerceAtLeast(1L)
                            Slider(
                                value = (currentPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f),
                                onValueChange = { onSeek((it * safeDuration).toLong()) },
                                colors = SliderDefaults.colors(
                                    thumbColor = primary,
                                    activeTrackColor = primary,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(formatTimeMs(currentPosMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                                Text(formatTimeMs(durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
