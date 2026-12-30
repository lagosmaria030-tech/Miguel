package com.vexelflow.player.ui.player

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.vexelflow.player.data.db.FavoriteEntity
import com.vexelflow.player.data.db.VexelDatabase
import com.vexelflow.player.data.rememberMediaThumbnail
import com.vexelflow.player.model.MediaItemLocal
import com.vexelflow.player.model.MediaType
import com.vexelflow.player.service.PlaybackBridge
import com.vexelflow.player.service.VexelAudioService
import com.vexelflow.player.ui.components.HorizontalVolumeBar
import com.vexelflow.player.ui.components.SpeedSelectorSheet
import com.vexelflow.player.ui.components.VerticalGestureBar
import com.vexelflow.player.ui.components.formatSpeedLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioPlayerScreen(
    playlist: List<MediaItemLocal>,
    initialIndex: Int,
    folderName: String,
    resumeExisting: Boolean = false,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { VexelDatabase.getInstance(context).playbackSessionDao() }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var currentVolume by remember { mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var lastNonZeroVolume by remember { mutableIntStateOf(currentVolume.takeIf { it > 0 } ?: (maxVolume / 2).coerceAtLeast(1)) }
    var currentIndex by remember { mutableIntStateOf(initialIndex) }
    var isPlaying by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekPosMs by remember { mutableLongStateOf(0L) }
    var speed by remember { mutableFloatStateOf(1.00f) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showVolHud by remember { mutableStateOf(false) }
    var volHudTick by remember { mutableIntStateOf(0) }

    val currentItem = playlist.getOrNull(currentIndex)
    val favKeysFlow = remember { dao.observeFavoriteKeysByType(MediaType.AUDIO.name) }
    val favKeysList by favKeysFlow.collectAsState(initial = emptyList())
    val favKeySet = remember(favKeysList) { favKeysList.toSet() }
    val isCurrentFavorite = currentItem?.let { it.favoriteKey(MediaType.AUDIO) in favKeySet } == true

    val sessionToken = remember { SessionToken(context, ComponentName(context, VexelAudioService::class.java)) }
    val controllerFuture = remember(sessionToken) { MediaController.Builder(context, sessionToken).buildAsync() }
    var controller by remember { mutableStateOf<MediaController?>(null) }

    DisposableEffect(controllerFuture) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val idx = controller?.currentMediaItemIndex ?: return
                if (idx in playlist.indices) currentIndex = idx
            }
        }
        controllerFuture.addListener({
            val ctrl = runCatching { controllerFuture.get() }.getOrNull() ?: return@addListener
            controller = ctrl
            PlaybackBridge.lastPlaylist = playlist
            PlaybackBridge.lastFolderTitle = folderName
            ctrl.addListener(listener)
            if (resumeExisting && ctrl.mediaItemCount > 0) {
                val idx = ctrl.currentMediaItemIndex
                if (idx in playlist.indices) currentIndex = idx
                isPlaying = ctrl.isPlaying
                currentPosMs = ctrl.currentPosition.coerceAtLeast(0L)
                durationMs = ctrl.duration.coerceAtLeast(0L)
                speed = ctrl.playbackParameters.speed
            } else {
                val mediaItems = playlist.map { item ->
                    val extras = Bundle().apply {
                        putString("folderName", folderName)
                        putLong("durationMs", item.durationMs)
                        putLong("mediaId", item.id)
                    }
                    MediaItem.Builder()
                        .setMediaId(item.id.toString())
                        .setUri(item.uri)
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle(item.name)
                                .setArtist(item.artist ?: "Artista desconocido")
                                .setExtras(extras)
                                .build()
                        )
                        .build()
                }
                ctrl.setMediaItems(mediaItems, initialIndex, 0L)
                ctrl.prepare()
                ctrl.play()
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            controller?.removeListener(listener)
            MediaController.releaseFuture(controllerFuture)
        }
    }

    LaunchedEffect(controller) {
        val ctrl = controller ?: return@LaunchedEffect
        while (true) {
            if (!isSeeking) {
                currentPosMs = ctrl.currentPosition.coerceAtLeast(0L)
                durationMs = ctrl.duration.coerceAtLeast(0L)
            }
            isPlaying = ctrl.isPlaying
            val sysVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (sysVol != currentVolume) {
                currentVolume = sysVol
                if (sysVol > 0) lastNonZeroVolume = sysVol
                showVolHud = true
                volHudTick++
            }
            delay(250L)
        }
    }

    LaunchedEffect(volHudTick) {
        if (volHudTick > 0) {
            delay(200L)
            showVolHud = false
        }
    }

    BackHandler { onClose() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") } },
                title = {
                    Column {
                        Text(folderName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Pista ${currentIndex + 1} de ${playlist.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val item = currentItem ?: return@IconButton
                        val key = item.favoriteKey(MediaType.AUDIO)
                        scope.launch {
                            if (key in favKeySet) dao.removeFavorite(key)
                            else dao.upsertFavorite(FavoriteEntity(key, item.id, MediaType.AUDIO.name, item.name, System.currentTimeMillis()))
                        }
                    }) {
                        Icon(if (isCurrentFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, "Favorito", tint = if (isCurrentFavorite) Color(0xFFFACC15) else MaterialTheme.colorScheme.onSurface)
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.padding(end = 10.dp).clickable { showSpeedSheet = true }
                    ) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Speed, "Velocidad", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(formatSpeedLabel(speed), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            AudioPlayerBody(
                folderName = folderName, playlist = playlist, currentIndex = currentIndex, currentItem = currentItem,
                isPlaying = isPlaying, activePosMs = if (isSeeking) seekPosMs else currentPosMs, durationMs = durationMs,
                speed = speed, currentVolume = currentVolume, maxVolume = maxVolume,
                hasPrevious = controller?.hasPreviousMediaItem() == true, hasNext = controller?.hasNextMediaItem() == true,
                onVolumeChange = { v ->
                    val c = v.coerceIn(0, maxVolume); currentVolume = c; if (c > 0) lastNonZeroVolume = c
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, c, 0)
                },
                onToggleMute = {
                    val t = if (currentVolume > 0) 0 else lastNonZeroVolume; currentVolume = t
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, t, 0)
                },
                onSeekChange = { isSeeking = true; seekPosMs = it },
                onSeekFinish = { controller?.seekTo(seekPosMs); isSeeking = false },
                onPrevious = { controller?.seekToPreviousMediaItem() },
                onReplay10 = { controller?.let { it.seekTo((it.currentPosition - 10_000L).coerceAtLeast(0L)) } },
                onTogglePlay = { controller?.let { if (it.isPlaying) it.pause() else it.play() } },
                onForward10 = { controller?.let { it.seekTo((it.currentPosition + 10_000L).coerceAtMost(it.duration.coerceAtLeast(0L))) } },
                onNext = { controller?.seekToNextMediaItem() },
                onOpenSpeed = { showSpeedSheet = true },
                onSelectTrack = { idx -> controller?.let { it.seekToDefaultPosition(idx); it.play() } }
            )
            if (showVolHud) {
                val frac = currentVolume.toFloat() / maxVolume.toFloat()
                VerticalGestureBar(true, frac, (frac * 100f).roundToInt(), Modifier.align(Alignment.Center))
            }
        }
    }

    if (showSpeedSheet) {
        SpeedSelectorSheet(speed, { speed = it; controller?.playbackParameters = PlaybackParameters(it) }) { showSpeedSheet = false }
    }
}

@Composable
private fun AudioPlayerBody(
    folderName: String,
    playlist: List<MediaItemLocal>,
    currentIndex: Int,
    currentItem: MediaItemLocal?,
    isPlaying: Boolean,
    activePosMs: Long,
    durationMs: Long,
    speed: Float,
    currentVolume: Int,
    maxVolume: Int,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onVolumeChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onSeekChange: (Long) -> Unit,
    onSeekFinish: () -> Unit,
    onPrevious: () -> Unit,
    onReplay10: () -> Unit,
    onTogglePlay: () -> Unit,
    onForward10: () -> Unit,
    onNext: () -> Unit,
    onOpenSpeed: () -> Unit,
    onSelectTrack: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val coverArt = rememberMediaThumbnail(currentItem?.uri, MediaType.AUDIO, currentItem?.id ?: -1L)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(135.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (coverArt != null) {
                Image(
                    bitmap = coverArt,
                    contentDescription = currentItem?.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(62.dp)
                )
            }
        }

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = currentItem?.name ?: "Audio",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = buildString {
                    append(currentItem?.artist ?: "Artista desconocido")
                    if (!currentItem?.extension.isNullOrBlank()) {
                        append(" • ")
                        append(currentItem?.extension)
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        HorizontalVolumeBar(
            currentVolume = currentVolume,
            maxVolume = maxVolume,
            onVolumeChange = onVolumeChange,
            onToggleMute = onToggleMute
        )

        Column(Modifier.fillMaxWidth()) {
            Slider(
                value = activePosMs.toFloat(),
                onValueChange = { onSeekChange(it.toLong()) },
                onValueChangeFinished = onSeekFinish,
                valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat()
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatAudioTime(activePosMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatAudioTime(durationMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevious, enabled = hasPrevious) {
                    Icon(Icons.Rounded.SkipPrevious, "Anterior", modifier = Modifier.size(32.dp))
                }
                IconButton(onClick = onReplay10) {
                    Icon(Icons.Rounded.Replay10, "-10s", modifier = Modifier.size(28.dp))
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp).clickable(onClick = onTogglePlay)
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
                    Icon(Icons.Rounded.Forward10, "+10s", modifier = Modifier.size(28.dp))
                }
                IconButton(onClick = onNext, enabled = hasNext) {
                    Icon(Icons.Rounded.SkipNext, "Siguiente", modifier = Modifier.size(32.dp))
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                FilledTonalButton(onClick = onOpenSpeed) {
                    Icon(Icons.Rounded.Speed, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Velocidad: ${formatSpeedLabel(speed)}")
                }
            }
        }

        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            Text("Siguiente en $folderName", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            LazyRow(contentPadding = PaddingValues(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(playlist, key = { _, item -> item.id }) { index, item ->
                    val isCurrent = index == currentIndex
                    val itemArt = rememberMediaThumbnail(item.uri, MediaType.AUDIO, item.id)
                    Card(
                        modifier = Modifier.width(170.dp).clickable { onSelectTrack(index) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        border = if (isCurrent) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.background),
                                contentAlignment = Alignment.Center
                            ) {
                                if (itemArt != null) {
                                    Image(itemArt, item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.Rounded.MusicNote, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodySmall, fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(formatAudioTime(item.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatAudioTime(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
