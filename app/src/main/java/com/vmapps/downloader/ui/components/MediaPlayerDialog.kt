package com.vmapps.downloader.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.vmapps.downloader.R
import com.vmapps.downloader.data.model.DownloadType
import com.vmapps.downloader.data.model.TransferItem
import com.vmapps.downloader.ui.formatBytes
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.roundToInt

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
    val view = LocalView.current

    var isPlaying by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var videoAspectRatio by remember { mutableFloatStateOf(16f / 9f) }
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

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    videoAspectRatio = ratio.coerceIn(0.45f, 2.4f)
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

    // Keep screen awake strictly while a video is actively playing
    DisposableEffect(view, isAudio, isPlaying) {
        val shouldKeepOn = !isAudio && isPlaying
        view.keepScreenOn = shouldKeepOn
        onDispose {
            view.keepScreenOn = false
        }
    }

    LaunchedEffect(exoPlayer, isPlaying) {
        while (true) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (durationMs <= 0L) {
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
            delay(250L)
        }
    }

    // Auto-hide center video overlay smoothly after 3 seconds while playing
    LaunchedEffect(controlsVisible, isPlaying, isAudio) {
        if (!isAudio && controlsVisible && isPlaying) {
            delay(3000L)
            controlsVisible = false
        }
    }

    val extLabel = File(item.savePath).extension.uppercase().ifBlank { if (isAudio) "AUDIO" else "VIDEO" }
    val sizeLabel = if (item.totalBytes > 0L) formatBytes(item.totalBytes) else ""

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (isFullscreen && !isAudio) 0.98f else 0.78f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { if (!isFullscreen) onDismiss() }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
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
                        videoAspectRatio = videoAspectRatio,
                        isPlaying = isPlaying,
                        controlsVisible = controlsVisible,
                        isFullscreen = isFullscreen,
                        currentPosMs = currentPosMs,
                        durationMs = durationMs,
                        error = playbackError,
                        onToggleControls = { controlsVisible = !controlsVisible },
                        onToggleFullscreen = { isFullscreen = !isFullscreen },
                        onSeek = {
                            exoPlayer.seekTo(it)
                            currentPosMs = it
                        },
                        onBack10 = {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            controlsVisible = true
                        },
                        onFwd10 = {
                            val target = exoPlayer.currentPosition + 10_000L
                            exoPlayer.seekTo(if (durationMs > 0L) target.coerceAtMost(durationMs) else target)
                            controlsVisible = true
                        },
                        onTogglePlay = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            controlsVisible = true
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
    }
}

@Composable
private fun PlayerCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    sizeDp: Int = 34,
    iconSizeDp: Int = 18,
    bgAlpha: Float = 0.14f
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = bgAlpha))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSizeDp.dp)
        )
    }
}

/**
 * Sleek custom 3.5dp seek bar with a compact 12dp circular thumb (replaces clunky M3 Slider).
 */
@Composable
private fun VmSlimSeekBar(
    progress: Float,
    accentColor: Color,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var trackWidthPx by remember { mutableIntStateOf(1) }
    val clamped = progress.coerceIn(0f, 1f)
    val density = LocalDensity.current
    val thumbSizePx = with(density) { 12.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .onSizeChanged { trackWidthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onSeekFraction((offset.x / trackWidthPx.toFloat()).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onSeekFraction((change.position.x / trackWidthPx.toFloat()).coerceIn(0f, 1f))
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Inactive track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.22f))
        )
        // Active track
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction = clamped)
                .height(3.5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(accentColor)
        )
        // Compact circular thumb
        val thumbOffsetX = ((trackWidthPx - thumbSizePx) * clamped).roundToInt()
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffsetX, 0) }
                .size(12.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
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
        shape = RoundedCornerShape(26.dp),
        color = Color(0xFF0E1525),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            primary.copy(alpha = 0.20f),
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlayerCircleIconButton(
                            icon = Icons.Default.OpenInNew,
                            contentDescription = stringResource(R.string.player_open_external),
                            onClick = onOpenExternal
                        )
                        PlayerCircleIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = stringResource(R.string.player_close),
                            onClick = onDismiss
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(primary.copy(alpha = 0.42f), primary.copy(alpha = 0.08f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(primary.copy(alpha = 0.26f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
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
                    VmSlimSeekBar(
                        progress = (currentPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f),
                        accentColor = primary,
                        onSeekFraction = { onSeek((it * safeDuration).toLong()) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatTimeMs(currentPosMs), fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.72f))
                        Text(formatTimeMs(durationMs), fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.72f))
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack10, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Replay10, contentDescription = "-10s", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(primary)
                                .clickable(onClick = onTogglePlay),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
                                tint = Color(0xFF06101F),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        IconButton(onClick = onFwd10, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Forward10, contentDescription = "+10s", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Balanced 3-layer modern video player:
 * 1) Dedicated Top Bar (badge + crisp title + 3 uniform circular icon buttons)
 * 2) Clean Dynamic-Aspect Video Surface (auto-fading translucent controls)
 * 3) Dedicated Slim Bottom Bar (3.5dp seek track + clean timestamps)
 */
@Composable
private fun VideoPlayerSurface(
    exoPlayer: ExoPlayer,
    title: String,
    badge: String,
    primary: Color,
    videoAspectRatio: Float,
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
    val surfaceModifier = if (isFullscreen) {
        Modifier.fillMaxSize()
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    }

    Surface(
        modifier = surfaceModifier,
        shape = RoundedCornerShape(if (isFullscreen) 0.dp else 22.dp),
        color = Color(0xFF0C121E),
        border = if (isFullscreen) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.09f))
    ) {
        Column(modifier = if (isFullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
            // Layer 1: Dedicated Clean Top Bar (ZERO overlap with video content)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = primary.copy(alpha = 0.22f)
                ) {
                    Text(
                        text = badge,
                        color = primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerCircleIconButton(
                        icon = Icons.Default.OpenInNew,
                        contentDescription = stringResource(R.string.player_open_external),
                        onClick = onOpenExternal
                    )
                    PlayerCircleIconButton(
                        icon = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        contentDescription = "Fullscreen",
                        onClick = onToggleFullscreen
                    )
                    PlayerCircleIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = stringResource(R.string.player_close),
                        onClick = onDismiss
                    )
                }
            }

            // Layer 2: Pure Dynamic-Aspect Video Surface
            val videoContainerModifier = if (isFullscreen) {
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color.Black)
            } else {
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 210.dp, max = 520.dp)
                    .aspectRatio(videoAspectRatio, matchHeightConstraintsFirst = videoAspectRatio < 1f)
                    .background(Color.Black)
                    .align(Alignment.CenterHorizontally)
            }

            Box(
                modifier = videoContainerModifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleControls
                    ),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            player = exoPlayer
                        }
                    },
                    update = {
                        it.player = exoPlayer
                        it.keepScreenOn = isPlaying
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (error != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.80f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(error, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = onOpenExternal) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.player_open_external))
                            }
                        }
                    }
                } else {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = controlsVisible || !isPlaying,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlayerCircleIconButton(
                                icon = Icons.Default.Replay10,
                                contentDescription = "-10s",
                                onClick = onBack10,
                                sizeDp = 42,
                                iconSizeDp = 22,
                                bgAlpha = 0.45f
                            )
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.60f))
                                    .clickable(onClick = onTogglePlay),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            PlayerCircleIconButton(
                                icon = Icons.Default.Forward10,
                                contentDescription = "+10s",
                                onClick = onFwd10,
                                sizeDp = 42,
                                iconSizeDp = 22,
                                bgAlpha = 0.45f
                            )
                        }
                    }
                }
            }

            // Layer 3: Dedicated Slim Bottom Bar (3.5dp seek track + crisp timestamps)
            if (error == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    val safeDuration = durationMs.coerceAtLeast(1L)
                    VmSlimSeekBar(
                        progress = (currentPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f),
                        accentColor = primary,
                        onSeekFraction = { onSeek((it * safeDuration).toLong()) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatTimeMs(currentPosMs),
                            fontSize = 11.5.sp,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        Text(
                            text = formatTimeMs(durationMs),
                            fontSize = 11.5.sp,
                            color = Color.White.copy(alpha = 0.78f)
                        )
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
