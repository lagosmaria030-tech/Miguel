package com.vexelflow.player.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.vexelflow.player.data.db.PlaybackTelemetryTracker
import com.vexelflow.player.model.MediaItemLocal
import com.vexelflow.player.model.MediaType
import com.vexelflow.player.ui.components.SpeedSelectorSheet
import com.vexelflow.player.ui.components.formatSpeedLabel
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun VideoPlayerScreen(
    playlist: List<MediaItemLocal>,
    initialIndex: Int,
    folderName: String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }

    var currentIndex by remember { mutableIntStateOf(initialIndex) }
    var isPlaying by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekPosMs by remember { mutableLongStateOf(0L) }
    var speed by remember { mutableFloatStateOf(1.00f) }

    var showControls by remember { mutableStateOf(true) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showCarousel by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val initialBrightness = remember {
        val attr = activity?.window?.attributes?.screenBrightness ?: -1f
        if (attr in 0.01f..1.0f) attr
        else {
            val sys = Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                128
            )
            (sys / 255f).coerceIn(0.05f, 1.0f)
        }
    }
    var currentBrightness by remember { mutableFloatStateOf(initialBrightness) }
    var gestureIndicatorText by remember { mutableStateOf<String?>(null) }
    var isVolumeGesture by remember { mutableStateOf(false) }
    var gestureTick by remember { mutableIntStateOf(0) }

    val currentItem = playlist.getOrNull(currentIndex)

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            setHandleAudioBecomingNoisy(true)
            val mediaItems = playlist.map { MediaItem.fromUri(it.uri) }
            setMediaItems(mediaItems, initialIndex, 0L)
            prepare()
            playWhenReady = true
        }
    }

    val telemetry = remember {
        PlaybackTelemetryTracker(
            context = context,
            mediaType = MediaType.VIDEO,
            folderName = folderName,
            videoPosProvider = {
                val p = exoPlayer.currentPosition
                if (p > 0L) p else currentPosMs
            }
        )
    }

    DisposableEffect(Unit) {
        playlist.getOrNull(initialIndex)?.let {
            telemetry.startOrSwitchTrack(it, currentlyPlaying = exoPlayer.isPlaying)
        }

        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                telemetry.onIsPlayingChanged(playing)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val idx = exoPlayer.currentMediaItemIndex
                if (idx in playlist.indices) {
                    currentIndex = idx
                    telemetry.startOrSwitchTrack(
                        playlist[idx],
                        currentlyPlaying = exoPlayer.isPlaying
                    )
                }
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
            telemetry.stopAndFlush()
            exoPlayer.release()
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = -1f
                win.attributes = lp
            }
        }
    }

    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            if (!isSeeking) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (pos > 0L || exoPlayer.playbackState != Player.STATE_ENDED) {
                    currentPosMs = pos
                }
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                durationMs = dur
                if (dur > 0L) telemetry.updateKnownDuration(dur)
            }
            tick++
            if (tick % 40 == 0) {
                telemetry.periodicCheckpoint()
            }
            delay(250L)
        }
    }

    LaunchedEffect(showControls, isPlaying, showCarousel, showSpeedSheet) {
        if (showControls && isPlaying && !showCarousel && !showSpeedSheet) {
            delay(3500L)
            showControls = false
        }
    }

    LaunchedEffect(gestureTick) {
        if (gestureTick > 0) {
            delay(1000L)
            gestureIndicatorText = null
        }
    }

    BackHandler {
        if (showCarousel) showCarousel = false else onClose()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
            .pointerInput(containerSize) {
                var dragMode = 0
                var dragAccumY = 0f
                var volumeFloat = 0f
                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        dragAccumY = 0f
                        val w = containerSize.width.toFloat().coerceAtLeast(1f)
                        val h = containerSize.height.toFloat().coerceAtLeast(1f)
                        dragMode = when {
                            startOffset.y > h * 0.78f -> 3
                            startOffset.x < w * 0.5f -> 1
                            else -> 2
                        }
                        if (dragMode == 2) {
                            volumeFloat = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                        }
                    },
                    onDragEnd = { dragMode = 0 },
                    onDragCancel = { dragMode = 0 },
                    onVerticalDrag = { _, dragAmount ->
                        val h = containerSize.height.toFloat().coerceAtLeast(300f)
                        when (dragMode) {
                            1 -> {
                                val delta = -dragAmount / (h * 0.65f)
                                currentBrightness = (currentBrightness + delta).coerceIn(0.02f, 1.0f)
                                activity?.window?.let { win ->
                                    val lp = win.attributes
                                    lp.screenBrightness = currentBrightness
                                    win.attributes = lp
                                }
                                val pct = (currentBrightness * 100f).roundToInt().coerceIn(1, 100)
                                isVolumeGesture = false
                                gestureIndicatorText = "Brillo: $pct%"
                                gestureTick++
                            }
                            2 -> {
                                val deltaVol = (-dragAmount / (h * 0.55f)) * maxVolume
                                volumeFloat = (volumeFloat + deltaVol).coerceIn(0f, maxVolume.toFloat())
                                val targetVol = volumeFloat.roundToInt().coerceIn(0, maxVolume)
                                val currentSysVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                if (targetVol != currentSysVol) {
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                }
                                val pct = ((targetVol.toFloat() / maxVolume) * 100f).roundToInt().coerceIn(0, 100)
                                isVolumeGesture = true
                                gestureIndicatorText = "Volumen: $pct%"
                                gestureTick++
                            }
                            3 -> {
                                dragAccumY += dragAmount
                                if (dragAccumY < -28f) {
                                    showCarousel = true
                                    showControls = true
                                } else if (dragAccumY > 28f) {
                                    showCarousel = false
                                }
                            }
                        }
                    }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (showCarousel) showCarousel = false else showControls = !showControls
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    this.resizeMode = resizeMode
                }
            },
            update = { playerView ->
                playerView.resizeMode = resizeMode
            }
        )

        VideoControlsOverlay(
            visible = showControls,
            title = currentItem?.name ?: "Video",
            subtitle = "$folderName • ${currentIndex + 1}/${playlist.size}",
            isPlaying = isPlaying,
            hasPrevious = exoPlayer.hasPreviousMediaItem(),
            hasNext = exoPlayer.hasNextMediaItem(),
            activePosMs = if (isSeeking) seekPosMs else currentPosMs,
            durationMs = durationMs,
            playlistSize = playlist.size,
            speed = speed,
            onClose = onClose,
            onToggleResize = {
                resizeMode = when (resizeMode) {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            onToggleRotate = {
                isLandscape = !isLandscape
                activity?.requestedOrientation = if (isLandscape) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            },
            onPrevious = { exoPlayer.seekToPreviousMediaItem() },
            onNext = { exoPlayer.seekToNextMediaItem() },
            onReplay10 = {
                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
            },
            onForward10 = {
                val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur))
            },
            onTogglePlay = {
                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
            },
            onSeekChange = { pos ->
                isSeeking = true
                seekPosMs = pos
            },
            onSeekFinish = {
                exoPlayer.seekTo(seekPosMs)
                isSeeking = false
            },
            onToggleCarousel = { showCarousel = !showCarousel },
            onOpenSpeed = { showSpeedSheet = true }
        )

        gestureIndicatorText?.let { label ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color.Black.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isVolumeGesture) Icons.Rounded.VolumeUp else Icons.Rounded.BrightnessHigh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = label,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        FolderCarouselOverlay(
            visible = showCarousel,
            folderName = folderName,
            playlist = playlist,
            currentIndex = currentIndex,
            onSelectIndex = { index ->
                exoPlayer.seekToDefaultPosition(index)
                exoPlayer.play()
                showCarousel = false
            },
            onDismiss = { showCarousel = false },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (showSpeedSheet) {
        SpeedSelectorSheet(
            currentSpeed = speed,
            onSpeedChange = { newSpeed ->
                speed = newSpeed
                exoPlayer.playbackParameters = PlaybackParameters(newSpeed)
            },
            onDismiss = { showSpeedSheet = false }
        )
    }
}

@Composable
private fun VideoControlsOverlay(
    visible: Boolean,
    title: String,
    subtitle: String,
    isPlaying: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    activePosMs: Long,
    durationMs: Long,
    playlistSize: Int,
    speed: Float,
    onClose: () -> Unit,
    onToggleResize: () -> Unit,
    onToggleRotate: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onReplay10: () -> Unit,
    onForward10: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekChange: (Long) -> Unit,
    onSeekFinish: () -> Unit,
    onToggleCarousel: () -> Unit,
    onOpenSpeed: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Cerrar",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                IconButton(onClick = onToggleResize) {
                    Icon(
                        imageVector = Icons.Rounded.AspectRatio,
                        contentDescription = "Escala",
                        tint = Color.White
                    )
                }
                IconButton(onClick = onToggleRotate) {
                    Icon(
                        imageVector = Icons.Rounded.ScreenRotation,
                        contentDescription = "Rotar",
                        tint = Color.White
                    )
                }
            }

            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevious, enabled = hasPrevious) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Anterior",
                        tint = if (hasPrevious) Color.White else Color.Gray,
                        modifier = Modifier.size(34.dp)
                    )
                }
                IconButton(onClick = onReplay10) {
                    Icon(
                        imageVector = Icons.Rounded.Replay10,
                        contentDescription = "-10s",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    modifier = Modifier
                        .size(64.dp)
                        .clickable(onClick = onTogglePlay)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pausa",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                IconButton(onClick = onForward10) {
                    Icon(
                        imageVector = Icons.Rounded.Forward10,
                        contentDescription = "+10s",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
                IconButton(onClick = onNext, enabled = hasNext) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Siguiente",
                        tint = if (hasNext) Color.White else Color.Gray,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Slider(
                    value = activePosMs.toFloat(),
                    onValueChange = { onSeekChange(it.toLong()) },
                    onValueChangeFinished = onSeekFinish,
                    valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${formatTime(activePosMs)} / ${formatTime(durationMs)}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.clickable(onClick = onToggleCarousel)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Carpeta ($playlistSize)",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.clickable(onClick = onOpenSpeed)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = formatSpeedLabel(speed),
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderCarouselOverlay(
    visible: Boolean,
    folderName: String,
    playlist: List<MediaItemLocal>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "En esta carpeta: $folderName",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar carrusel")
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(playlist, key = { _, item -> item.id }) { index, item ->
                        val isCurrent = index == currentIndex
                        Card(
                            modifier = Modifier
                                .width(175.dp)
                                .clickable { onSelectIndex(index) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isCurrent) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                            border = if (isCurrent) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            } else null,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VideoFile,
                                        contentDescription = null,
                                        tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = formatTime(item.durationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
