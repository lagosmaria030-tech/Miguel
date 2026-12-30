package com.vexelflow.player.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.vexelflow.player.data.MediaScanner
import com.vexelflow.player.data.db.VexelDatabase
import com.vexelflow.player.data.rememberMediaThumbnail
import com.vexelflow.player.model.MediaFolder
import com.vexelflow.player.model.MediaItemLocal
import com.vexelflow.player.model.MediaType
import com.vexelflow.player.model.SortOrder
import com.vexelflow.player.model.StorageLocation
import com.vexelflow.player.service.MiniPlayerState
import com.vexelflow.player.service.PlaybackBridge
import com.vexelflow.player.ui.history.HistoryScreen
import com.vexelflow.player.ui.player.AudioPlayerScreen
import com.vexelflow.player.ui.player.VideoPlayerScreen
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen() {
    val context = LocalContext.current
    val dao = remember { VexelDatabase.getInstance(context).playbackSessionDao() }

    var hasPermission by remember { mutableStateOf(checkMediaPermission(context)) }
    var activeTab by remember { mutableIntStateOf(0) }
    var folders by remember { mutableStateOf<List<MediaFolder>>(emptyList()) }
    var selectedFolder by remember { mutableStateOf<MediaFolder?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var notifAsked by remember { mutableStateOf(false) }

    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var libraryFilter by remember { mutableIntStateOf(0) }
    var sortOrder by remember { mutableStateOf(SortOrder.NAME) }
    var showSortMenu by remember { mutableStateOf(false) }

    var activePlaylist by remember { mutableStateOf<List<MediaItemLocal>>(emptyList()) }
    var activeIndex by remember { mutableIntStateOf(-1) }
    var activePlayerType by remember { mutableStateOf<MediaType?>(null) }
    var activeFolderTitle by remember { mutableStateOf("Vexel Flow") }
    var resumeAudioExisting by remember { mutableStateOf(false) }

    val currentMediaType = if (activeTab == 1) MediaType.AUDIO else MediaType.VIDEO
    val miniPlayerState by PlaybackBridge.miniState.collectAsState()

    val favKeysFlow = remember(currentMediaType) { dao.observeFavoriteKeysByType(currentMediaType.name) }
    val favKeysList by favKeysFlow.collectAsState(initial = emptyList())
    val favoriteKeySet = remember(favKeysList) { favKeysList.toSet() }

    val videoPosFlow = remember { dao.observePositionsByType(MediaType.VIDEO.name) }
    val videoPosList by videoPosFlow.collectAsState(initial = emptyList())
    val videoProgressMap = remember(videoPosList) {
        videoPosList.associate { pos ->
            val frac = if (pos.durationMs > 0L) (pos.positionMs.toFloat() / pos.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
            pos.mediaKey to frac
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasPermission = checkMediaPermission(context)
        if (hasPermission) refreshTrigger++
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(hasPermission) {
        if (hasPermission && !notifAsked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifAsked = true
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(hasPermission, activeTab, refreshTrigger) {
        if (hasPermission && activeTab != 2) {
            isLoading = true
            folders = MediaScanner.scanFolders(context, currentMediaType)
            selectedFolder = selectedFolder?.let { c -> folders.find { it.key == c.key } }
            isLoading = false
        }
    }

    fun sortItems(items: List<MediaItemLocal>): List<MediaItemLocal> = when (sortOrder) {
        SortOrder.NAME -> items.sortedBy { it.name.lowercase() }
        SortOrder.DATE -> items.sortedByDescending { it.dateModifiedSec }
        SortOrder.SIZE -> items.sortedByDescending { it.sizeBytes }
        SortOrder.DURATION -> items.sortedByDescending { it.durationMs }
    }

    val sortedFilteredFolders = remember(folders, libraryFilter, searchQuery, sortOrder) {
        if (libraryFilter == 3) emptyList()
        else {
            val base = when (libraryFilter) {
                1 -> folders.filter { it.storageLocation == StorageLocation.INTERNAL }
                2 -> folders.filter { it.storageLocation == StorageLocation.SD_CARD }
                else -> folders
            }
            val q = searchQuery.trim()
            val byQ = if (q.isBlank()) base else base.filter { it.name.contains(q, true) }
            when (sortOrder) {
                SortOrder.NAME -> byQ.sortedBy { it.name.lowercase() }
                SortOrder.DATE -> byQ.sortedByDescending { it.latestModifiedSec }
                SortOrder.SIZE -> byQ.sortedByDescending { it.totalSizeBytes }
                SortOrder.DURATION -> byQ.sortedByDescending { it.totalDurationMs }
            }
        }
    }

    val favoriteItems = remember(folders, favoriteKeySet, searchQuery, sortOrder, currentMediaType) {
        val q = searchQuery.trim()
        val favs = folders.flatMap { it.items }.filter { it.favoriteKey(currentMediaType) in favoriteKeySet }
        sortItems(if (q.isBlank()) favs else favs.filter { it.name.contains(q, true) || it.artist?.contains(q, true) == true })
    }

    val globalMatchingFiles = remember(folders, libraryFilter, searchQuery, selectedFolder, sortOrder) {
        val q = searchQuery.trim()
        if (selectedFolder != null || q.isBlank() || libraryFilter == 3) emptyList()
        else {
            val base = when (libraryFilter) {
                1 -> folders.filter { it.storageLocation == StorageLocation.INTERNAL }
                2 -> folders.filter { it.storageLocation == StorageLocation.SD_CARD }
                else -> folders
            }
            sortItems(base.flatMap { it.items }.filter { it.name.contains(q, true) || it.artist?.contains(q, true) == true })
        }
    }

    if (activePlayerType == MediaType.VIDEO && activeIndex in activePlaylist.indices) {
        VideoPlayerScreen(activePlaylist, activeIndex, activeFolderTitle, folders) { activePlayerType = null; activeIndex = -1 }
        return
    }
    if (activePlayerType == MediaType.AUDIO && activeIndex in activePlaylist.indices) {
        AudioPlayerScreen(activePlaylist, activeIndex, activeFolderTitle, resumeAudioExisting) {
            activePlayerType = null; activeIndex = -1; resumeAudioExisting = false
        }
        return
    }

    BackHandler(enabled = (selectedFolder != null || isSearchOpen) && activeTab != 2) {
        when {
            isSearchOpen && searchQuery.isNotBlank() -> searchQuery = ""
            isSearchOpen -> isSearchOpen = false
            else -> selectedFolder = null
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                navigationIcon = {
                    if (selectedFolder != null && activeTab != 2) {
                        IconButton(onClick = { selectedFolder = null }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver")
                        }
                    }
                },
                title = {
                    Column {
                        Text(
                            text = when {
                                activeTab == 2 -> "Historial y Calendario"
                                selectedFolder != null -> selectedFolder!!.name
                                else -> "Vexel Flow"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = when {
                            activeTab == 2 -> "Registro offline de precisión"
                            !hasPermission -> "Permiso requerido"
                            selectedFolder != null -> "${selectedFolder!!.items.size} archivos • ${selectedFolder!!.storageLocation.label}"
                            libraryFilter == 3 -> "${favoriteItems.size} favoritos (${if (activeTab == 0) "Videos" else "Audio"})"
                            activeTab == 0 -> "${sortedFilteredFolders.size} carpetas de video"
                            else -> "${sortedFilteredFolders.size} carpetas de audio"
                        }
                        Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    if (hasPermission && activeTab != 2) {
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(Icons.AutoMirrored.Rounded.Sort, "Ordenar")
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                SortOrder.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        leadingIcon = {
                                            if (sortOrder == option) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                                        },
                                        onClick = { sortOrder = option; showSortMenu = false }
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { isSearchOpen = !isSearchOpen; if (!isSearchOpen) searchQuery = "" }) {
                            Icon(if (isSearchOpen) Icons.Rounded.Close else Icons.Rounded.Search, "Buscar")
                        }
                        IconButton(onClick = { refreshTrigger++ }) {
                            Icon(Icons.Rounded.Refresh, "Actualizar")
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth()) {
                miniPlayerState?.let { ms ->
                    AudioMiniPlayerBar(
                        state = ms,
                        onOpenFullPlayer = {
                            val pl = PlaybackBridge.lastPlaylist
                            if (pl.isNotEmpty()) {
                                activePlaylist = pl
                                activeIndex = PlaybackBridge.currentIndex().coerceIn(pl.indices)
                                activeFolderTitle = PlaybackBridge.lastFolderTitle
                                resumeAudioExisting = true
                                activePlayerType = MediaType.AUDIO
                            }
                        },
                        onPrevious = { PlaybackBridge.skipPrevious() },
                        onTogglePlay = { PlaybackBridge.togglePlayPause() },
                        onNext = { PlaybackBridge.skipNext() }
                    )
                }
                if (selectedFolder == null || activeTab == 2) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationBarItem(
                            selected = activeTab == 0,
                            onClick = { activeTab = 0; selectedFolder = null; searchQuery = "" },
                            icon = { Icon(Icons.Rounded.VideoLibrary, "Videos") },
                            label = { Text("Videos") }
                        )
                        NavigationBarItem(
                            selected = activeTab == 1,
                            onClick = { activeTab = 1; selectedFolder = null; searchQuery = "" },
                            icon = { Icon(Icons.Rounded.LibraryMusic, "Audio") },
                            label = { Text("Audio") }
                        )
                        NavigationBarItem(
                            selected = activeTab == 2,
                            onClick = { activeTab = 2; selectedFolder = null },
                            icon = { Icon(Icons.Rounded.CalendarMonth, "Historial") },
                            label = { Text("Historial") }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            if (hasPermission && activeTab != 2 && isSearchOpen) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    placeholder = {
                        Text(when {
                            selectedFolder != null -> "Buscar archivo en esta carpeta..."
                            libraryFilter == 3 -> "Buscar en favoritos..."
                            else -> "Buscar carpeta, video o canción..."
                        })
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) IconButton(onClick = { searchQuery = "" }) { Icon(Icons.Rounded.Close, "Limpiar") }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            if (hasPermission && activeTab != 2 && selectedFolder == null) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = libraryFilter == 0, onClick = { libraryFilter = 0 }, label = { Text("Todo") })
                    FilterChip(selected = libraryFilter == 1, onClick = { libraryFilter = 1 }, label = { Text("Interno") })
                    FilterChip(selected = libraryFilter == 2, onClick = { libraryFilter = 2 }, label = { Text("Tarjeta SD") })
                    FilterChip(
                        selected = libraryFilter == 3,
                        onClick = { libraryFilter = 3 },
                        leadingIcon = {
                            Icon(Icons.Rounded.Star, null, Modifier.size(16.dp), tint = if (libraryFilter == 3) Color(0xFFFACC15) else MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        label = { Text("Favoritos") }
                    )
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    activeTab == 2 -> HistoryScreen()
                    !hasPermission -> PermissionRequestView(
                        onRequest = { permissionLauncher.launch(requiredPermissions()) },
                        onOpenSettings = {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                        },
                        onRecheck = { hasPermission = checkMediaPermission(context); if (hasPermission) refreshTrigger++ }
                    )
                    isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    selectedFolder == null && libraryFilter == 3 -> {
                        if (favoriteItems.isEmpty()) {
                            EmptyLibraryView("Aún no tienes favoritos aquí. Toca la estrella dentro del reproductor para guardarlos.") { libraryFilter = 0 }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (currentMediaType == MediaType.AUDIO) {
                                    item {
                                        ShuffleRowButton {
                                            val shuffled = favoriteItems.shuffled()
                                            activePlaylist = shuffled; activeIndex = 0
                                            activeFolderTitle = "Audio Favoritos"; resumeAudioExisting = false
                                            activePlayerType = MediaType.AUDIO
                                        }
                                    }
                                }
                                items(favoriteItems, key = { "fav_${it.id}" }) { item ->
                                    val prog = if (currentMediaType == MediaType.VIDEO) videoProgressMap[item.favoriteKey(MediaType.VIDEO)] else null
                                    MediaFileCard(item, currentMediaType, prog) {
                                        activePlaylist = favoriteItems
                                        activeIndex = favoriteItems.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                        activeFolderTitle = if (activeTab == 0) "Videos Favoritos" else "Audio Favoritos"
                                        resumeAudioExisting = false; activePlayerType = currentMediaType
                                    }
                                }
                            }
                        }
                    }
                    selectedFolder == null -> {
                        if (sortedFilteredFolders.isEmpty() && globalMatchingFiles.isEmpty()) {
                            EmptyLibraryView(
                                when {
                                    searchQuery.isNotBlank() -> "Sin resultados para \"$searchQuery\""
                                    libraryFilter == 2 -> "No se encontraron archivos en Tarjeta SD"
                                    currentMediaType == MediaType.VIDEO -> "No se encontraron videos en el teléfono"
                                    else -> "No se encontraron audios en el teléfono"
                                }
                            ) { refreshTrigger++ }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (sortedFilteredFolders.isNotEmpty()) {
                                    if (searchQuery.isNotBlank()) {
                                        item { Text("Carpetas (${sortedFilteredFolders.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                                    }
                                    items(sortedFilteredFolders, key = { it.key }) { folder ->
                                        FolderCard(folder, currentMediaType) { selectedFolder = folder }
                                    }
                                }
                                if (globalMatchingFiles.isNotEmpty()) {
                                    item { Text("Archivos encontrados (${globalMatchingFiles.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 6.dp)) }
                                    items(globalMatchingFiles, key = { "search_${it.id}" }) { item ->
                                        val prog = if (currentMediaType == MediaType.VIDEO) videoProgressMap[item.favoriteKey(MediaType.VIDEO)] else null
                                        MediaFileCard(item, currentMediaType, prog) {
                                            val parent = folders.find { it.key == item.folderKey }?.items ?: globalMatchingFiles
                                            activePlaylist = sortItems(parent)
                                            activeIndex = activePlaylist.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                            activeFolderTitle = item.folderName; resumeAudioExisting = false
                                            activePlayerType = currentMediaType
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val q = searchQuery.trim()
                        val raw = if (q.isBlank()) selectedFolder!!.items else selectedFolder!!.items.filter {
                            it.name.contains(q, true) || it.artist?.contains(q, true) == true
                        }
                        val sortedList = sortItems(raw)
                        if (sortedList.isEmpty()) {
                            EmptyLibraryView("Sin archivos que coincidan con \"$searchQuery\"") { searchQuery = "" }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (currentMediaType == MediaType.AUDIO) {
                                    item {
                                        ShuffleRowButton {
                                            activePlaylist = sortedList.shuffled(); activeIndex = 0
                                            activeFolderTitle = selectedFolder!!.name; resumeAudioExisting = false
                                            activePlayerType = MediaType.AUDIO
                                        }
                                    }
                                }
                                items(sortedList, key = { it.id }) { item ->
                                    val prog = if (currentMediaType == MediaType.VIDEO) videoProgressMap[item.favoriteKey(MediaType.VIDEO)] else null
                                    MediaFileCard(item, currentMediaType, prog) {
                                        activePlaylist = sortedList
                                        activeIndex = sortedList.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                        activeFolderTitle = selectedFolder!!.name; resumeAudioExisting = false
                                        activePlayerType = currentMediaType
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioMiniPlayerBar(
    state: MiniPlayerState,
    onOpenFullPlayer: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit
) {
    val art = rememberMediaThumbnail(state.uri, MediaType.AUDIO, state.mediaId)
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clickable(onClick = onOpenFullPlayer),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                if (art != null) Image(art, state.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Icon(Icons.Rounded.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(state.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.artist, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onPrevious, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.SkipPrevious, "Anterior")
            }
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(38.dp)) {
                Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pausa", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.SkipNext, "Siguiente")
            }
        }
    }
}

@Composable
private fun ShuffleRowButton(onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
            modifier = Modifier.clickable(onClick = onClick)
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Shuffle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text("REPROD. ALEATORIA", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun FolderCard(folder: MediaFolder, type: MediaType, onClick: () -> Unit) {
    val isSd = folder.storageLocation == StorageLocation.SD_CARD
    val sample = folder.items.firstOrNull()
    val thumb = rememberMediaThumbnail(sample?.uri, type, sample?.id ?: -1L)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) Image(thumb, folder.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Icon(
                    imageVector = if (type == MediaType.VIDEO) Icons.Rounded.Folder else Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = if (type == MediaType.VIDEO) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(26.dp)
                )
                if (type == MediaType.AUDIO || thumb != null) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp)
                    ) {
                        Icon(Icons.Rounded.Folder, null, tint = Color.White, modifier = Modifier.padding(2.dp).size(11.dp))
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(folder.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = if (isSd) MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(if (isSd) Icons.Rounded.SdCard else Icons.Rounded.PhoneAndroid, null, tint = if (isSd) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                            Text(folder.storageLocation.label, style = MaterialTheme.typography.labelSmall, color = if (isSd) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Text("${folder.items.size} archivos • ${formatSize(folder.totalSizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun MediaFileCard(item: MediaItemLocal, type: MediaType, progressFraction: Float?, onClick: () -> Unit) {
    val thumb = rememberMediaThumbnail(item.uri, type, item.id)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = (if (type == MediaType.VIDEO) Modifier.width(84.dp).height(48.dp) else Modifier.size(46.dp))
                        .clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumb != null) Image(thumb, item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Icon(if (type == MediaType.VIDEO) Icons.Rounded.VideoFile else Icons.Rounded.AudioFile, null, tint = MaterialTheme.colorScheme.secondary)
                    if (type == MediaType.VIDEO) {
                        Surface(color = Color.Black.copy(alpha = 0.78f), shape = RoundedCornerShape(4.dp), modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp)) {
                            Text(formatDuration(item.durationMs), color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (item.extension.isNotBlank()) {
                            Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                Text(item.extension, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                        val meta = buildString {
                            if (type == MediaType.AUDIO) { append(formatDuration(item.durationMs)); append(" • ") }
                            append(formatSize(item.sizeBytes))
                            if (!item.artist.isNullOrBlank()) { append(" • "); append(item.artist) }
                        }
                        Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.PlayArrow, "Reproducir", tint = MaterialTheme.colorScheme.primary)
            }
            if (progressFraction != null && progressFraction > 0.02f && progressFraction < 0.96f) {
                Box(Modifier.fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.12f))) {
                    Box(Modifier.fillMaxWidth(progressFraction).height(3.dp).background(MaterialTheme.colorScheme.primary))
                }
            }
        }
    }
}

@Composable
private fun PermissionRequestView(onRequest: () -> Unit, onOpenSettings: () -> Unit, onRecheck: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Acceso a tus archivos locales", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text("Vexel Flow funciona 100% offline. Necesita permiso para listar tus carpetas de videos y música.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) { Text("Conceder permiso") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) { Text("Abrir Ajustes de la app") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onRecheck, modifier = Modifier.fillMaxWidth()) { Text("Ya di permiso / Recargar") }
    }
}

@Composable
private fun EmptyLibraryView(label: String, onRefresh: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRefresh) { Text("Volver a escanear") }
    }
}

private fun requiredPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

private fun checkMediaPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val v = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        val a = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        val p = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED else false
        v || a || p
    } else ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

private fun formatDuration(ms: Long): String {
    val total = ms / 1000; val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%02d:%02d", m, s)
}

private fun formatSize(bytes: Long): String {
    val kb = bytes / 1024.0; val mb = kb / 1024.0; val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}
