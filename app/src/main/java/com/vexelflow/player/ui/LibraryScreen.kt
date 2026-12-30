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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.vexelflow.player.data.MediaScanner
import com.vexelflow.player.model.MediaFolder
import com.vexelflow.player.model.MediaItemLocal
import com.vexelflow.player.model.MediaType
import com.vexelflow.player.model.StorageLocation
import com.vexelflow.player.ui.history.HistoryScreen
import com.vexelflow.player.ui.player.AudioPlayerScreen
import com.vexelflow.player.ui.player.VideoPlayerScreen
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen() {
    val context = LocalContext.current

    var hasPermission by remember { mutableStateOf(checkMediaPermission(context)) }
    var activeTab by remember { mutableIntStateOf(0) }
    var folders by remember { mutableStateOf<List<MediaFolder>>(emptyList()) }
    var selectedFolder by remember { mutableStateOf<MediaFolder?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var storageFilter by remember { mutableIntStateOf(0) } // 0 = Todo, 1 = Interno, 2 = SD

    var activePlaylist by remember { mutableStateOf<List<MediaItemLocal>>(emptyList()) }
    var activeIndex by remember { mutableIntStateOf(-1) }
    var activePlayerType by remember { mutableStateOf<MediaType?>(null) }
    var activeFolderTitle by remember { mutableStateOf("Vexel Flow") }

    val currentMediaType = if (activeTab == 1) MediaType.AUDIO else MediaType.VIDEO

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermission = checkMediaPermission(context)
        if (hasPermission) {
            refreshTrigger++
        }
    }

    LaunchedEffect(hasPermission, activeTab, refreshTrigger) {
        if (hasPermission && activeTab != 2) {
            isLoading = true
            folders = MediaScanner.scanFolders(context, currentMediaType)
            selectedFolder = selectedFolder?.let { current ->
                folders.find { it.key == current.key }
            }
            isLoading = false
        }
    }

    val filteredFolders = remember(folders, storageFilter, searchQuery) {
        val byStorage = when (storageFilter) {
            1 -> folders.filter { it.storageLocation == StorageLocation.INTERNAL }
            2 -> folders.filter { it.storageLocation == StorageLocation.SD_CARD }
            else -> folders
        }
        val q = searchQuery.trim()
        if (q.isBlank()) byStorage
        else byStorage.filter { it.name.contains(q, ignoreCase = true) }
    }

    val globalMatchingFiles = remember(folders, storageFilter, searchQuery, selectedFolder) {
        val q = searchQuery.trim()
        if (selectedFolder != null || q.isBlank()) emptyList()
        else {
            val baseFolders = when (storageFilter) {
                1 -> folders.filter { it.storageLocation == StorageLocation.INTERNAL }
                2 -> folders.filter { it.storageLocation == StorageLocation.SD_CARD }
                else -> folders
            }
            baseFolders.flatMap { it.items }.filter { item ->
                item.name.contains(q, ignoreCase = true) ||
                    (item.artist?.contains(q, ignoreCase = true) == true)
            }
        }
    }

    if (activePlayerType == MediaType.VIDEO && activeIndex in activePlaylist.indices) {
        VideoPlayerScreen(
            playlist = activePlaylist,
            initialIndex = activeIndex,
            folderName = activeFolderTitle,
            onClose = {
                activePlayerType = null
                activeIndex = -1
            }
        )
        return
    }

    if (activePlayerType == MediaType.AUDIO && activeIndex in activePlaylist.indices) {
        AudioPlayerScreen(
            playlist = activePlaylist,
            initialIndex = activeIndex,
            folderName = activeFolderTitle,
            onClose = {
                activePlayerType = null
                activeIndex = -1
            }
        )
        return
    }

    BackHandler(enabled = (selectedFolder != null || isSearchOpen) && activeTab != 2) {
        if (isSearchOpen && searchQuery.isNotBlank()) {
            searchQuery = ""
        } else if (isSearchOpen) {
            isSearchOpen = false
        } else {
            selectedFolder = null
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
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Volver"
                            )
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
                            activeTab == 0 -> "${filteredFolders.size} carpetas de video"
                            else -> "${filteredFolders.size} carpetas de audio"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (hasPermission && activeTab != 2) {
                        IconButton(
                            onClick = {
                                isSearchOpen = !isSearchOpen
                                if (!isSearchOpen) searchQuery = ""
                            }
                        ) {
                            Icon(
                                imageVector = if (isSearchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = "Buscar"
                            )
                        }
                        IconButton(onClick = { refreshTrigger++ }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Actualizar"
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (selectedFolder == null || activeTab == 2) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    NavigationBarItem(
                        selected = activeTab == 0,
                        onClick = {
                            activeTab = 0
                            selectedFolder = null
                            searchQuery = ""
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.VideoLibrary,
                                contentDescription = "Videos"
                            )
                        },
                        label = { Text("Videos") }
                    )
                    NavigationBarItem(
                        selected = activeTab == 1,
                        onClick = {
                            activeTab = 1
                            selectedFolder = null
                            searchQuery = ""
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.LibraryMusic,
                                contentDescription = "Audio"
                            )
                        },
                        label = { Text("Audio") }
                    )
                    NavigationBarItem(
                        selected = activeTab == 2,
                        onClick = {
                            activeTab = 2
                            selectedFolder = null
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Historial"
                            )
                        },
                        label = { Text("Historial") }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (hasPermission && activeTab != 2 && isSearchOpen) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    placeholder = {
                        Text(
                            if (selectedFolder != null) "Buscar archivo en esta carpeta..."
                            else "Buscar carpeta, video o canción..."
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Limpiar")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            if (hasPermission && activeTab != 2 && selectedFolder == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = storageFilter == 0,
                        onClick = { storageFilter = 0 },
                        label = { Text("Todo") }
                    )
                    FilterChip(
                        selected = storageFilter == 1,
                        onClick = { storageFilter = 1 },
                        label = { Text("Interno") }
                    )
                    FilterChip(
                        selected = storageFilter == 2,
                        onClick = { storageFilter = 2 },
                        label = { Text("Tarjeta SD") }
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    activeTab == 2 -> {
                        HistoryScreen()
                    }

                    !hasPermission -> {
                        PermissionRequestView(
                            onRequest = {
                                permissionLauncher.launch(requiredPermissions())
                            },
                            onOpenSettings = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                                context.startActivity(intent)
                            },
                            onRecheck = {
                                hasPermission = checkMediaPermission(context)
                                if (hasPermission) refreshTrigger++
                            }
                        )
                    }

                    isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    selectedFolder == null -> {
                        if (filteredFolders.isEmpty() && globalMatchingFiles.isEmpty()) {
                            EmptyLibraryView(
                                label = when {
                                    searchQuery.isNotBlank() -> "Sin resultados para \"$searchQuery\""
                                    storageFilter == 2 -> "No se encontraron archivos en Tarjeta SD"
                                    currentMediaType == MediaType.VIDEO -> "No se encontraron videos en el teléfono"
                                    else -> "No se encontraron audios en el teléfono"
                                },
                                onRefresh = { refreshTrigger++ }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (filteredFolders.isNotEmpty()) {
                                    if (searchQuery.isNotBlank()) {
                                        item {
                                            Text(
                                                text = "Carpetas (${filteredFolders.size})",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    items(filteredFolders, key = { it.key }) { folder ->
                                        FolderCard(
                                            folder = folder,
                                            onClick = { selectedFolder = folder }
                                        )
                                    }
                                }
                                if (globalMatchingFiles.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "Archivos encontrados (${globalMatchingFiles.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.padding(top = 6.dp)
                                        )
                                    }
                                    items(globalMatchingFiles, key = { "search_${it.id}" }) { item ->
                                        MediaFileCard(
                                            item = item,
                                            type = currentMediaType,
                                            onClick = {
                                                val parentItems = folders.find { it.key == item.folderKey }?.items ?: globalMatchingFiles
                                                activePlaylist = parentItems
                                                activeIndex = parentItems.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                                activeFolderTitle = item.folderName
                                                activePlayerType = currentMediaType
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        val q = searchQuery.trim()
                        val folderItems = if (q.isBlank()) {
                            selectedFolder!!.items
                        } else {
                            selectedFolder!!.items.filter { item ->
                                item.name.contains(q, ignoreCase = true) ||
                                    (item.artist?.contains(q, ignoreCase = true) == true)
                            }
                        }
                        if (folderItems.isEmpty()) {
                            EmptyLibraryView(
                                label = "Sin archivos que coincidan con \"$searchQuery\"",
                                onRefresh = { searchQuery = "" }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(folderItems, key = { it.id }) { item ->
                                    MediaFileCard(
                                        item = item,
                                        type = currentMediaType,
                                        onClick = {
                                            val fullList = selectedFolder!!.items
                                            activePlaylist = fullList
                                            activeIndex = fullList.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                            activeFolderTitle = selectedFolder!!.name
                                            activePlayerType = currentMediaType
                                        }
                                    )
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
private fun FolderCard(
    folder: MediaFolder,
    onClick: () -> Unit
) {
    val isSd = folder.storageLocation == StorageLocation.SD_CARD
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = if (isSd) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f)
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isSd) Icons.Rounded.SdCard else Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = if (isSd) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = folder.storageLocation.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSd) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text(
                        text = "${folder.items.size} archivos • ${formatSize(folder.totalSizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaFileCard(
    item: MediaItemLocal,
    type: MediaType,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (type == MediaType.VIDEO) {
                        Icons.Rounded.VideoFile
                    } else {
                        Icons.Rounded.AudioFile
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (item.extension.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.extension,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    val meta = buildString {
                        append(formatDuration(item.durationMs))
                        append(" • ")
                        append(formatSize(item.sizeBytes))
                        if (!item.artist.isNullOrBlank()) {
                            append(" • ")
                            append(item.artist)
                        }
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Reproducir",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun PermissionRequestView(
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    onRecheck: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Acceso a tus archivos locales",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Vexel Flow funciona 100% offline. Necesita permiso para listar tus carpetas de videos y música.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onRequest,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Conceder permiso")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onOpenSettings,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Abrir Ajustes de la app")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onRecheck,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Ya di permiso / Recargar")
        }
    }
}

@Composable
private fun EmptyLibraryView(
    label: String,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRefresh) {
            Text("Volver a escanear")
        }
    }
}

private fun requiredPermissions(): Array<String> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO
        )
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
}

private fun checkMediaPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val videoGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_MEDIA_VIDEO
        ) == PackageManager.PERMISSION_GRANTED
        val audioGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_MEDIA_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val partialGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            false
        }
        videoGranted || audioGranted || partialGranted
    } else {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private fun formatSize(bytes: Long): String {
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}
