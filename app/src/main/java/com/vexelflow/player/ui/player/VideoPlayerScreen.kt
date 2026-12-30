package com.vexelflow.player.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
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
import com.vexelflow.player.data.db.FavoriteEntity
import com.vexelflow.player.data.db.PlaybackPositionEntity
import com.vexelflow.player.data.db.PlaybackTelemetryTracker
import com.vexelflow.player.data.db.VexelDatabase
import com.vexelflow.player.data.db.VideoMarkerEntity
import com.vexelflow.player.data.rememberMediaThumbnail
import com.vexelflow.player.model.CcFolderStore
import com.vexelflow.player.model.CcPresets
import com.vexelflow.player.model.MediaFolder
import com.vexelflow.player.model.MediaItemLocal
import com.vexelflow.player.model.MediaType
import com.vexelflow.player.service.PlaybackBridge
import com.vexelflow.player.ui.components.CcStudioSheet
import com.vexelflow.player.ui.components.DeviceStatus
import com.vexelflow.player.ui.components.SpeedSelectorSheet
import com.vexelflow.player.ui.components.VerticalGestureBar
import com.vexelflow.player.ui.components.VideoMarkersSheet
import com.vexelflow.player.ui.components.formatSpeedLabel
import com.vexelflow.player.ui.components.rememberDeviceStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun VideoPlayerScreen(
    playlist: List<MediaItemLocal>,
    initialIndex: Int,
    folderName: String,
    videoFolders: List<MediaFolder> = emptyList(),
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val persistScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    val dao = remember { VexelDatabase.getInstance(context).playbackSessionDao() }
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    val deviceStatus = rememberDeviceStatus()

    var currentIndex by remember { mutableIntStateOf(initialIndex) }
    var isPlaying by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekPosMs by remember { mutableLongStateOf(0L) }
    var speed by remember { mutableFloatStateOf(1.00f) }

    val currentFolderKey = remember(playlist, folderName) { playlist.firstOrNull()?.folderKey ?: folderName }
    val initialFolderCc = remember(currentFolderKey, folderName) {
        CcFolderStore.loadForFolder(context, currentFolderKey, folderName)
    }
    var ccParams by remember { mutableStateOf(initialFolderCc ?: CcPresets.Original) }
    var hasSavedFolderCc by remember { mutableStateOf(initialFolderCc != null) }
    var showCcSheet by remember { mutableStateOf(false) }
    var showMarkersSheet by remember { mutableStateOf(false) }

    var isLocked by remember { mutableStateOf(false) }
    var showLockChip by remember { mutableStateOf(false) }
    var lockChipTick by remember { mutableIntStateOf(0) }

    var showControls by remember { mutableStateOf(true) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showCarousel by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var resumeBannerText by remember { mutableStateOf<String?>(null) }

    val initialBrightness = remember {
        val attr = activity?.window?.attributes?.screenBrightness ?: -1f
        if (attr in 0.01f..1.0f) attr
        else (Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f).coerceIn(0.05f, 1.0f)
    }
    var currentBrightness by remember { mutableFloatStateOf(initialBrightness) }
    var showGestureBar by remember { mutableStateOf(false) }
    var isDraggingGesture by remember { mutableStateOf(false) }
    var isVolumeGesture by remember { mutableStateOf(false) }
    var gestureProgress by remember { mutableFloatStateOf(0f) }
    var gesturePercent by remember { mutableIntStateOf(0) }
    var gestureTick by remember { mutableIntStateOf(0) }

    val currentItem = playlist.getOrNull(currentIndex)
    val favKeysFlow = remember { dao.observeFavoriteKeysByType(MediaType.VIDEO.name) }
    val favKeysList by favKeysFlow.collectAsState(initial = emptyList())
    val favKeySet = remember(favKeysList) { favKeysList.toSet() }
    val isCurrentFavorite = currentItem?.let { it.favoriteKey(MediaType.VIDEO) in favKeySet } == true

    val markersFlow = remember(currentItem?.id) {
        currentItem?.let { dao.observeMarkersForVideo(it.id) } ?: flowOf(emptyList())
    }
    val videoMarkers by markersFlow.collectAsState(initial = emptyList())
    val activeMarker = remember(videoMarkers, currentPosMs) {
        videoMarkers.firstOrNull { currentPosMs in it.startMs..it.endMs }
    }

    fun savePosition(item: MediaItemLocal?, posMs: Long, durMs: Long) {
        if (item == null) return
        val key = item.favoriteKey(MediaType.VIDEO)
        val safeDur = if (durMs > 0L) durMs else item.durationMs
        persistScope.launch {
            if (safeDur > 0L && (posMs >= safeDur - 5000L || posMs >= (safeDur * 0.95).toLong())) dao.clearPlaybackPosition(key)
            else if (posMs >= 5000L) dao.upsertPlaybackPosition(PlaybackPositionEntity(key, item.id, MediaType.VIDEO.name, posMs, safeDur, System.currentTimeMillis()))
        }
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            setHandleAudioBecomingNoisy(true)
            setMediaItems(playlist.map { MediaItem.fromUri(it.uri) }, initialIndex, 0L)
            prepare()
            playWhenReady = true
        }
    }

    val telemetry = remember {
        PlaybackTelemetryTracker(context, MediaType.VIDEO, folderName) {
            val p = exoPlayer.currentPosition; if (p > 0L) p else currentPosMs
        }
    }

    LaunchedEffect(currentIndex) {
        val item = playlist.getOrNull(currentIndex) ?: return@LaunchedEffect
        val saved = withContext(Dispatchers.IO) { dao.getPlaybackPosition(item.favoriteKey(MediaType.VIDEO)) }
        if (saved != null && saved.positionMs >= 5000L && (saved.durationMs <= 0L || saved.positionMs < saved.durationMs - 5000L)) {
            if (exoPlayer.currentPosition < 3000L) {
                exoPlayer.seekTo(saved.positionMs); currentPosMs = saved.positionMs
                resumeBannerText = "Continuando desde ${formatTime(saved.positionMs)}"
                delay(4500L); resumeBannerText = null
            }
        }
    }

    DisposableEffect(Unit) {
        PlaybackBridge.pauseBackgroundAudio()
        playlist.getOrNull(initialIndex)?.let {
            telemetry.startOrSwitchTrack(it, currentlyPlaying = exoPlayer.isPlaying)
        }
        val insets = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        insets?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets?.hide(WindowInsetsCompat.Type.systemBars())

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                telemetry.onIsPlayingChanged(playing)
                if (!playing) {
                    val p = exoPlayer.currentPosition.takeIf { it > 0L } ?: currentPosMs
                    val d = exoPlayer.duration.takeIf { it > 0L } ?: durationMs
                    savePosition(playlist.getOrNull(currentIndex), p, d)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                savePosition(playlist.getOrNull(currentIndex), currentPosMs, durationMs)
                val idx = exoPlayer.currentMediaItemIndex
                if (idx in playlist.indices) {
                    currentIndex = idx; currentPosMs = 0L
                    telemetry.startOrSwitchTrack(playlist[idx], currentlyPlaying = exoPlayer.isPlaying)
                }
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            val lastPos = exoPlayer.currentPosition.takeIf { it > 0L } ?: currentPosMs
            val lastDur = exoPlayer.duration.takeIf { it > 0L } ?: durationMs
            savePosition(playlist.getOrNull(currentIndex), lastPos, lastDur)
            exoPlayer.removeListener(listener)
            telemetry.stopAndFlush()
            exoPlayer.release()
            insets?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { win -> val lp = win.attributes; lp.screenBrightness = -1f; win.attributes = lp }
        }
    }

    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            if (!isSeeking) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (pos > 0L || exoPlayer.playbackState != Player.STATE_ENDED) currentPosMs = pos
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                durationMs = dur
                if (dur > 0L) telemetry.updateKnownDuration(dur)
            }
            tick++
            if (tick % 40 == 0) {
                telemetry.periodicCheckpoint()
                savePosition(playlist.getOrNull(currentIndex), currentPosMs, durationMs)
            }
            delay(250L)
        }
    }

    LaunchedEffect(showControls, isPlaying, showCarousel, showSpeedSheet, showCcSheet, showMarkersSheet, isSeeking) {
        if (showControls && isPlaying && !showCarousel && !showSpeedSheet && !showCcSheet && !showMarkersSheet && !isSeeking) {
            delay(3500L); showControls = false
        }
    }

    LaunchedEffect(isDraggingGesture, gestureTick) {
        if (!isDraggingGesture && showGestureBar) { delay(200L); showGestureBar = false }
    }

    LaunchedEffect(lockChipTick, isLocked) {
        if (isLocked && lockChipTick > 0) { delay(2200L); showLockChip = false }
    }

    BackHandler {
        when {
            isLocked -> { showLockChip = true; lockChipTick++ }
            showCarousel -> showCarousel = false
            else -> onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
            .pointerInput(containerSize, isLocked) {
                if (isLocked) return@pointerInput
                var dragMode = 0; var dragAccumY = 0f; var volumeFloat = 0f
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
                        if (dragMode == 2) volumeFloat = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                    },
                    onDragEnd = { dragMode = 0; isDraggingGesture = false; gestureTick++ },
                    onDragCancel = { dragMode = 0; isDraggingGesture = false; gestureTick++ },
                    onVerticalDrag = { _, dragAmount ->
                        val h = containerSize.height.toFloat().coerceAtLeast(300f)
                        when (dragMode) {
                            1 -> {
                                isDraggingGesture = true
                                currentBrightness = (currentBrightness - dragAmount / (h * 0.65f)).coerceIn(0.02f, 1.0f)
                                activity?.window?.let { win -> val lp = win.attributes; lp.screenBrightness = currentBrightness; win.attributes = lp }
                                isVolumeGesture = false; gestureProgress = currentBrightness
                                gesturePercent = (currentBrightness * 100f).roundToInt().coerceIn(1, 100); showGestureBar = true
                            }
                            2 -> {
                                isDraggingGesture = true
                                volumeFloat = (volumeFloat + (-dragAmount / (h * 0.55f)) * maxVolume).coerceIn(0f, maxVolume.toFloat())
                                val targetVol = volumeFloat.roundToInt().coerceIn(0, maxVolume)
                                if (targetVol != audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) {
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                }
                                isVolumeGesture = true; gestureProgress = targetVol.toFloat() / maxVolume.toFloat()
                                gesturePercent = (gestureProgress * 100f).roundToInt().coerceIn(0, 100); showGestureBar = true
                            }
                            3 -> {
                                dragAccumY += dragAmount
                                if (dragAccumY < -28f) { showCarousel = true; showControls = true }
                                else if (dragAccumY > 28f) showCarousel = false
                            }
                        }
                    }
                )
            }
            .clickable(remember { MutableInteractionSource() }, null) {
                when {
                    isLocked -> { showLockChip = !showLockChip; if (showLockChip) lockChipTick++ }
                    showCarousel -> showCarousel = false
                    else -> showControls = !showControls
                }
            }
    ) {
        CcVideoSurface(exoPlayer, ccParams, resizeMode, Modifier.fillMaxSize())

        VideoControlsOverlay(
            visible = showControls && !isLocked,
            title = currentItem?.name ?: "Video",
            subtitle = "$folderName • ${currentIndex + 1}/${playlist.size}",
            isPlaying = isPlaying,
            isFavorite = isCurrentFavorite,
            isCcActive = ccParams.presetName != "Original",
            markers = videoMarkers,
            activeMarker = activeMarker,
            hasPrevious = exoPlayer.hasPreviousMediaItem(),
            hasNext = exoPlayer.hasNextMediaItem(),
            activePosMs = if (isSeeking) seekPosMs else currentPosMs,
            durationMs = durationMs,
            playlistSize = playlist.size,
            speed = speed,
            deviceStatus = deviceStatus,
            onClose = onClose,
            onLock = { isLocked = true; showControls = false; showCarousel = false; showLockChip = true; lockChipTick++ },
            onToggleFavorite = {
                val item = currentItem ?: return@VideoControlsOverlay
                val key = item.favoriteKey(MediaType.VIDEO)
                scope.launch {
                    if (key in favKeySet) dao.removeFavorite(key)
                    else dao.upsertFavorite(FavoriteEntity(key, item.id, MediaType.VIDEO.name, item.name, System.currentTimeMillis()))
                }
            },
            onToggleResize = {
                resizeMode = when (resizeMode) {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            onToggleRotate = {
                isLandscape = !isLandscape
                activity?.requestedOrientation = if (isLandscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            },
            onPrevious = { exoPlayer.seekToPreviousMediaItem() },
            onNext = { exoPlayer.seekToNextMediaItem() },
            onReplay10 = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
            onForward10 = { exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(exoPlayer.duration.coerceAtLeast(0L))) },
            onTogglePlay = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
            onSeekChange = { isSeeking = true; seekPosMs = it },
            onSeekFinish = { exoPlayer.seekTo(seekPosMs); isSeeking = false },
            onJumpToMs = { ms -> exoPlayer.seekTo(ms); currentPosMs = ms },
            onToggleCarousel = { showCarousel = !showCarousel },
            onOpenMarkers = { showMarkersSheet = true },
            onOpenCc = { showCcSheet = true },
            onOpenSpeed = { showSpeedSheet = true }
        )

        if (!isLocked && !showControls && !showCarousel && activeMarker != null && activeMarker.endMs > currentPosMs + 1500L) {
            Surface(
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(18.dp).clickable {
                    exoPlayer.seekTo(activeMarker.endMs); currentPosMs = activeMarker.endMs
                },
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.80f),
                contentColor = Color.White,
                border = BorderStroke(1.dp, Color(activeMarker.colorHex))
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(activeMarker.colorHex)))
                    Text("Saltar ${activeMarker.label} →", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (isLocked && showLockChip) {
            Surface(
                modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp).pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { isLocked = false; showLockChip = false; showControls = true })
                },
                shape = RoundedCornerShape(22.dp),
                color = Color.Black.copy(alpha = 0.86f),
                contentColor = Color.White,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Toca 2 veces aquí para desbloquear", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (showGestureBar && !isLocked) {
            VerticalGestureBar(isVolumeGesture, gestureProgress, gesturePercent, Modifier.align(Alignment.Center))
        }

        resumeBannerText?.let { msg ->
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color.Black.copy(alpha = 0.84f),
                contentColor = Color.White,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
            ) {
                Row(Modifier.padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(msg, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = {
                        exoPlayer.seekTo(0L); currentPosMs = 0L; resumeBannerText = null
                        currentItem?.let { persistScope.launch { dao.clearPlaybackPosition(it.favoriteKey(MediaType.VIDEO)) } }
                    }) { Text("Reiniciar", color = MaterialTheme.colorScheme.primary) }
                }
            }
        }

        FolderCarouselOverlay(
            visible = showCarousel && !isLocked,
            folderName = folderName,
            playlist = playlist,
            currentIndex = currentIndex,
            onSelectIndex = { exoPlayer.seekToDefaultPosition(it); exoPlayer.play(); showCarousel = false },
            onDismiss = { showCarousel = false },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (showSpeedSheet) {
        SpeedSelectorSheet(speed, { speed = it; exoPlayer.playbackParameters = PlaybackParameters(it) }) { showSpeedSheet = false }
    }

    if (showCcSheet) {
        CcStudioSheet(
            params = ccParams,
            currentFolderKey = currentFolderKey,
            currentFolderName = folderName,
            videoFolders = videoFolders,
            hasSavedFolderProfile = hasSavedFolderCc,
            onParamsChange = { ccParams = it },
            onApplyToFolders = { keys ->
                CcFolderStore.saveForFolders(context, keys, ccParams)
                if (currentFolderKey in keys) hasSavedFolderCc = true
                showCcSheet = false
            },
            onClearCurrentFolder = {
                CcFolderStore.clearForFolder(context, currentFolderKey, folderName)
                hasSavedFolderCc = false; ccParams = CcPresets.Original
            },
            onDismiss = { showCcSheet = false }
        )
    }

    if (showMarkersSheet && currentItem != null) {
        VideoMarkersSheet(
            mediaId = currentItem.id,
            currentPosMs = currentPosMs,
            durationMs = durationMs.takeIf { it > 0L } ?: currentItem.durationMs,
            markers = videoMarkers,
            onSaveMarker = { marker -> scope.launch { dao.upsertMarker(marker) } },
            onDeleteMarker = { id -> scope.launch { dao.deleteMarkerById(id) } },
            onJumpTo = { ms -> exoPlayer.seekTo(ms); currentPosMs = ms },
            onDismiss = { showMarkersSheet = false }
        )
    }
}

@Composable
private fun VideoControlsOverlay(
    visible: Boolean,
    title: String,
    subtitle: String,
    isPlaying: Boolean,
    isFavorite: Boolean,
    isCcActive: Boolean,
    markers: List<VideoMarkerEntity>,
    activeMarker: VideoMarkerEntity?,
    hasPrevious: Boolean,
    hasNext: Boolean,
    activePosMs: Long,
    durationMs: Long,
    playlistSize: Int,
    speed: Float,
    deviceStatus: DeviceStatus,
    onClose: () -> Unit,
    onLock: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleResize: () -> Unit,
    onToggleRotate: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onReplay10: () -> Unit,
    onForward10: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekChange: (Long) -> Unit,
    onSeekFinish: () -> Unit,
    onJumpToMs: (Long) -> Unit,
    onToggleCarousel: () -> Unit,
    onOpenMarkers: () -> Unit,
    onOpenCc: () -> Unit,
    onOpenSpeed: () -> Unit
) {
    val remainingMs = (durationMs - activePosMs).coerceAtLeast(0L)
    AnimatedVisibility(visible, enter = fadeIn(tween(300)), exit = fadeOut(tween(300)), modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))) {
            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Cerrar", tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onLock) { Icon(Icons.Rounded.LockOpen, "Bloquear", tint = Color.White) }
                IconButton(onClick = onToggleFavorite) {
                    Icon(if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, "Favorito", tint = if (isFavorite) Color(0xFFFACC15) else Color.White)
                }
                IconButton(onClick = onToggleResize) { Icon(Icons.Rounded.AspectRatio, "Escala", tint = Color.White) }
                IconButton(onClick = onToggleRotate) { Icon(Icons.Rounded.ScreenRotation, "Rotar", tint = Color.White) }
            }

            Row(modifier = Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious, enabled = hasPrevious) {
                    Icon(Icons.Rounded.SkipPrevious, "Anterior", tint = if (hasPrevious) Color.White else Color.Gray, modifier = Modifier.size(32.dp))
                }
                IconButton(onClick = onReplay10) { Icon(Icons.Rounded.Replay10, "-10s", tint = Color.White, modifier = Modifier.size(32.dp)) }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f), modifier = Modifier.size(62.dp).clickable(onClick = onTogglePlay)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pausa", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(34.dp))
                    }
                }
                IconButton(onClick = onForward10) { Icon(Icons.Rounded.Forward10, "+10s", tint = Color.White, modifier = Modifier.size(32.dp)) }
                IconButton(onClick = onNext, enabled = hasNext) {
                    Icon(Icons.Rounded.SkipNext, "Siguiente", tint = if (hasNext) Color.White else Color.Gray, modifier = Modifier.size(32.dp))
                }
            }

            Column(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp)) {
                activeMarker?.let { seg ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Color(seg.colorHex)))
                            Text(seg.label, color = Color(seg.colorHex), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        if (seg.endMs > activePosMs + 1500L) {
                            Surface(shape = RoundedCornerShape(12.dp), color = Color(seg.colorHex).copy(alpha = 0.22f), border = BorderStroke(1.dp, Color(seg.colorHex)), modifier = Modifier.clickable { onJumpToMs(seg.endMs) }) {
                                Text("Saltar →", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                    }
                }
                ThinDraggableProgressBar(activePosMs, durationMs, markers, onSeekChange, onSeekFinish)
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("${formatTime(activePosMs)} / ${formatTime(durationMs)}", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(if (deviceStatus.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            Text("${deviceStatus.batteryPercent}%", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("-${formatTime(remainingMs)} / ${formatTime(durationMs)}", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Text(deviceStatus.dateText, color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(deviceStatus.timeText, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (markers.isNotEmpty()) Color(0xFFFACC15).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                            border = if (markers.isNotEmpty()) BorderStroke(1.dp, Color(0xFFFACC15)) else null,
                            modifier = Modifier.clickable(onClick = onOpenMarkers)
                        ) {
                            Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Rounded.Bookmarks, "Marcadores", tint = if (markers.isNotEmpty()) Color(0xFFFACC15) else Color.White, modifier = Modifier.size(14.dp))
                                if (markers.isNotEmpty()) Text("${markers.size}", color = Color(0xFFFACC15), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(shape = RoundedCornerShape(18.dp), color = Color.White.copy(alpha = 0.16f), contentColor = Color.White, modifier = Modifier.clickable(onClick = onToggleCarousel)) {
                            Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Rounded.FolderOpen, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Text("$playlistSize", color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isCcActive) MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                            border = if (isCcActive) BorderStroke(1.dp, MaterialTheme.colorScheme.secondary) else null,
                            modifier = Modifier.clickable(onClick = onOpenCc)
                        ) {
                            Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Rounded.Tune, null, tint = if (isCcActive) MaterialTheme.colorScheme.secondary else Color.White, modifier = Modifier.size(14.dp))
                                Text("CC", color = if (isCcActive) MaterialTheme.colorScheme.secondary else Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            contentColor = MaterialTheme.colorScheme.primary,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.clickable(onClick = onOpenSpeed)
                        ) {
                            Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Rounded.Speed, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                Text(formatSpeedLabel(speed), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinDraggableProgressBar(
    posMs: Long, durMs: Long, markers: List<VideoMarkerEntity>,
    onSeekChange: (Long) -> Unit, onSeekFinish: () -> Unit
) {
    val safeDur = durMs.coerceAtLeast(1L).toFloat()
    val frac = (posMs.toFloat() / safeDur).coerceIn(0f, 1f)
    val primaryColor = MaterialTheme.colorScheme.primary
    var barWidth by remember { mutableIntStateOf(1) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .onSizeChanged { barWidth = it.width.coerceAtLeast(1) }
            .pointerInput(durMs) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / barWidth.toFloat()).coerceIn(0f, 1f)
                    onSeekChange((ratio * safeDur).toLong()); onSeekFinish()
                }
            }
            .pointerInput(durMs) {
                detectHorizontalDragGestures(
                    onDragEnd = { onSeekFinish() },
                    onDragCancel = { onSeekFinish() },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val ratio = (change.position.x / barWidth.toFloat()).coerceIn(0f, 1f)
                        onSeekChange((ratio * safeDur).toLong())
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxWidth().height(12.dp)) {
            val barH = 4.dp.toPx()
            val yTop = (size.height - barH) / 2f
            val corner = CornerRadius(barH / 2f, barH / 2f)
            drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(0f, yTop), Size(size.width, barH), corner)
            markers.forEach { m ->
                val sF = (m.startMs.toFloat() / safeDur).coerceIn(0f, 1f)
                val eF = (m.endMs.toFloat() / safeDur).coerceIn(sF, 1f)
                val w = (eF - sF) * size.width
                if (w > 1f) drawRect(Color(m.colorHex).copy(alpha = 0.85f), Offset(sF * size.width, yTop), Size(w, barH))
            }
            if (frac > 0.002f) drawRoundRect(primaryColor, Offset(0f, yTop), Size(size.width * frac, barH), corner)
            markers.forEach { m ->
                val sx = (m.startMs.toFloat() / safeDur).coerceIn(0f, 1f) * size.width
                val ex = (m.endMs.toFloat() / safeDur).coerceIn(0f, 1f) * size.width
                drawLine(Color.White, Offset(sx, yTop - 2.dp.toPx()), Offset(sx, yTop + barH + 2.dp.toPx()), strokeWidth = 1.5.dp.toPx())
                drawLine(Color.White, Offset(ex, yTop - 2.dp.toPx()), Offset(ex, yTop + barH + 2.dp.toPx()), strokeWidth = 1.5.dp.toPx())
            }
            drawCircle(primaryColor, radius = 5.5.dp.toPx(), center = Offset(size.width * frac, size.height / 2f))
        }
    }
}

@Composable
private fun FolderCarouselOverlay(
    visible: Boolean, folderName: String, playlist: List<MediaItemLocal>, currentIndex: Int,
    onSelectIndex: (Int) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(), modifier = modifier) {
        Surface(Modifier.fillMaxWidth(), color = Color(0xF50D0F12), contentColor = Color.White, shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)) {
            Column(Modifier.navigationBarsPadding().padding(vertical = 12.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("En esta carpeta: $folderName", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Cerrar carrusel", tint = Color.White) }
                }
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(playlist, key = { _, item -> item.id }) { index, item ->
                        val isCurrent = index == currentIndex
                        val thumb = rememberMediaThumbnail(item.uri, MediaType.VIDEO, item.id)
                        Card(
                            modifier = Modifier.width(172.dp).clickable { onSelectIndex(index) },
                            colors = CardDefaults.cardColors(containerColor = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color(0xFF171A21), contentColor = Color.White),
                            border = if (isCurrent) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column {
                                Box(Modifier.fillMaxWidth().height(94.dp).background(Color.Black), contentAlignment = Alignment.Center) {
                                    if (thumb != null) Image(thumb, item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    else Icon(Icons.Rounded.VideoFile, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(30.dp))
                                    Surface(color = Color.Black.copy(alpha = 0.78f), shape = RoundedCornerShape(4.dp), modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp)) {
                                        Text(formatTime(item.durationMs), color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                }
                                Text(item.name, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall, fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%02d:%02d", m, s)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this; is ContextWrapper -> baseContext.findActivity(); else -> null
}
