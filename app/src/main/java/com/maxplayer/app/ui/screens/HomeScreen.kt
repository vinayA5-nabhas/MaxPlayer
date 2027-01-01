package com.maxplayer.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maxplayer.app.data.*
import com.maxplayer.app.ui.theme.MaxGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    videos: List<VideoItem>,
    audios: List<AudioItem>,
    playlists: List<UserPlaylist>,
    positions: Map<String, Long>,
    settings: AppSettings,
    hasPermission: Boolean,
    playingAudio: AudioItem?,
    isAudioPlaying: Boolean,
    onToggleAudioPlayPause: () -> Unit,
    onCloseAudioPlayer: () -> Unit,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit,
    onOpenAudio: (AudioItem) -> Unit,
    onOpenNetworkStream: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onTogglePlaylistItem: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var showAllVideos by remember { mutableStateOf(false) }
    var showRecentVideos by remember { mutableStateOf(false) }
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    var showStreamDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(SortMode.DATE_DESC) }
    var showSortMenu by remember { mutableStateOf(false) }
    var musicSubTab by remember { mutableIntStateOf(0) }
    var playlistPickerUri by remember { mutableStateOf<String?>(null) }

    // Filter excluded folders & search query
    val visibleVideos = remember(videos, settings.excludedFolders, searchQuery, sortMode) {
        val base = videos.filter { it.folderName !in settings.excludedFolders }
            .filter { searchQuery.isBlank() || it.title.contains(searchQuery, ignoreCase = true) }
        when (sortMode) {
            SortMode.DATE_DESC -> base.sortedByDescending { it.dateAddedSec }
            SortMode.NAME_ASC -> base.sortedBy { it.title.lowercase() }
            SortMode.SIZE_DESC -> base.sortedByDescending { it.sizeBytes }
            SortMode.DURATION_DESC -> base.sortedByDescending { it.durationMs }
        }
    }

    val filteredAudios = remember(audios, searchQuery) {
        if (searchQuery.isBlank()) audios
        else audios.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.artist.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (showSearch) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search media...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        val title = when {
                            selectedTab == 0 && selectedFolder != null -> selectedFolder!!
                            selectedTab == 0 && showAllVideos -> "All Videos"
                            selectedTab == 0 && showRecentVideos -> "Recent Videos"
                            selectedTab == 0 -> "Max Player"
                            selectedTab == 1 -> "Music"
                            selectedPlaylistId != null -> playlists.firstOrNull { it.id == selectedPlaylistId }?.name ?: "Playlist"
                            else -> "Playlist"
                        }
                        Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    val canGoBack = showSearch ||
                        (selectedTab == 0 && (selectedFolder != null || showAllVideos || showRecentVideos)) ||
                        (selectedTab == 2 && selectedPlaylistId != null)
                    if (canGoBack) {
                        IconButton(onClick = {
                            if (showSearch) {
                                showSearch = false
                                searchQuery = ""
                            } else if (selectedTab == 0) {
                                selectedFolder = null
                                showAllVideos = false
                                showRecentVideos = false
                            } else {
                                selectedPlaylistId = null
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (!showSearch) {
                        IconButton(onClick = { showSearch = true }) {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        }
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Network Stream") },
                                leadingIcon = { Icon(Icons.Default.RssFeed, null) },
                                onClick = { showSortMenu = false; showStreamDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Refresh Media") },
                                leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                onClick = { showSortMenu = false; onRefresh() }
                            )
                            SortMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "Sort: ${mode.label}",
                                            color = if (sortMode == mode) MaxGreen else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Default.Sort, null) },
                                    onClick = { showSortMenu = false; sortMode = mode }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Default.Settings, null) },
                                onClick = { showSortMenu = false; onOpenSettings() }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column {
                // Mini Audio Player Bar
                playingAudio?.let { track ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        tonalElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.MusicNote, null, tint = MaxGreen)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                Text(track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = onToggleAudioPlayPause) {
                                Icon(
                                    if (isAudioPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = MaxGreen
                                )
                            }
                            IconButton(onClick = onCloseAudioPlayer) {
                                Icon(Icons.Default.Close, contentDescription = "Stop")
                            }
                        }
                    }
                }

                NavigationBar {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.VideoLibrary, contentDescription = "Video") },
                        label = { Text("Video") }
                    )
                    if (settings.showMusicTab) {
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Default.MusicNote, contentDescription = "Music") },
                            label = { Text("Music") }
                        )
                    }
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.QueueMusic, contentDescription = "Playlist") },
                        label = { Text("Playlist") }
                    )
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == 2 && selectedPlaylistId == null) {
                FloatingActionButton(
                    onClick = { showCreatePlaylistDialog = true },
                    containerColor = MaxGreen
                ) {
                    Icon(Icons.Default.Add, contentDescription = "New Playlist")
                }
            }
        }
    ) { padding ->
        if (!hasPermission) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.PermMedia, null, tint = MaxGreen, modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Allow media access so Max Player can scan your local videos and music.")
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onRequestPermission) {
                        Text("Grant Media Permission")
                    }
                }
            }
            return@Scaffold
        }

        when (selectedTab) {
            0 -> VideoTab(
                modifier = Modifier.padding(padding),
                videos = visibleVideos,
                positions = positions,
                showHistory = settings.showHistory,
                selectedFolder = selectedFolder,
                showAllVideos = showAllVideos,
                showRecentVideos = showRecentVideos,
                onSelectFolder = { selectedFolder = it },
                onShowAll = { showAllVideos = true },
                onShowRecent = { showRecentVideos = true },
                onOpenStream = { showStreamDialog = true },
                onOpenVideo = onOpenVideo,
                onAddToPlaylist = { playlistPickerUri = it.uri.toString() }
            )
            1 -> MusicTab(
                modifier = Modifier.padding(padding),
                audios = filteredAudios,
                subTab = musicSubTab,
                onSubTabChange = { musicSubTab = it },
                onOpenAudio = onOpenAudio
            )
            2 -> PlaylistTab(
                modifier = Modifier.padding(padding),
                playlists = playlists,
                selectedPlaylistId = selectedPlaylistId,
                videos = videos,
                onSelectPlaylist = { selectedPlaylistId = it },
                onDeletePlaylist = onDeletePlaylist,
                onOpenVideo = onOpenVideo
            )
        }
    }

    if (showStreamDialog) {
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showStreamDialog = false },
            title = { Text("Network Stream") },
            text = {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("HTTP / HLS (.m3u8) / DASH / MKV URL") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (url.isNotBlank()) {
                        showStreamDialog = false
                        onOpenNetworkStream(url.trim())
                    }
                }) { Text("Play") }
            },
            dismissButton = {
                TextButton(onClick = { showStreamDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCreatePlaylistDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("New Playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onCreatePlaylist(name)
                        showCreatePlaylistDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel") }
            }
        )
    }

    playlistPickerUri?.let { uriStr ->
        AlertDialog(
            onDismissRequest = { playlistPickerUri = null },
            title = { Text("Add to Playlist") },
            text = {
                LazyColumn {
                    items(playlists, key = { it.id }) { pl ->
                        val included = uriStr in pl.itemUris
                        ListItem(
                            headlineContent = { Text(pl.name) },
                            trailingContent = {
                                Checkbox(
                                    checked = included,
                                    onCheckedChange = { onTogglePlaylistItem(pl.id, uriStr) }
                                )
                            },
                            modifier = Modifier.clickable { onTogglePlaylistItem(pl.id, uriStr) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { playlistPickerUri = null }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun VideoTab(
    modifier: Modifier,
    videos: List<VideoItem>,
    positions: Map<String, Long>,
    showHistory: Boolean,
    selectedFolder: String?,
    showAllVideos: Boolean,
    showRecentVideos: Boolean,
    onSelectFolder: (String) -> Unit,
    onShowAll: () -> Unit,
    onShowRecent: () -> Unit,
    onOpenStream: () -> Unit,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit,
    onAddToPlaylist: (VideoItem) -> Unit
) {
    val grouped = remember(videos) { videos.groupBy { it.folderName } }
    val recentVideos = remember(videos) { videos.sortedByDescending { it.dateAddedSec }.take(15) }

    if (selectedFolder != null || showAllVideos || showRecentVideos) {
        val list = when {
            showAllVideos -> videos
            showRecentVideos -> recentVideos
            else -> grouped[selectedFolder].orEmpty()
        }
        if (list.isEmpty()) {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No videos found.")
            }
        } else {
            LazyColumn(modifier = modifier.fillMaxSize()) {
                items(list, key = { it.id }) { video ->
                    val watchedMs = if (showHistory) positions[video.uri.toString()] ?: 0L else 0L
                    val progress = if (video.durationMs > 0L && watchedMs > 0L) {
                        (watchedMs.toFloat() / video.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    Column(modifier = Modifier.clickable { onOpenVideo(video, list) }) {
                        ListItem(
                            headlineContent = {
                                Text(video.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            supportingContent = {
                                val res = if (video.height > 0) " • ${video.height}p" else ""
                                Text(
                                    "${MediaRepository.formatDuration(video.durationMs)} • ${MediaRepository.formatSize(video.sizeBytes)}$res"
                                )
                            },
                            leadingContent = {
                                Icon(Icons.Default.PlayCircleOutline, null, tint = MaxGreen, modifier = Modifier.size(34.dp))
                            },
                            trailingContent = {
                                IconButton(onClick = { onAddToPlaylist(video) }) {
                                    Icon(Icons.Default.PlaylistAdd, contentDescription = "Add to playlist")
                                }
                            }
                        )
                        if (progress > 0f) {
                            LinearProgressIndicator(
                                progress = { progress },
                                color = MaxGreen,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .height(2.dp)
                            )
                        }
                    }
                }
            }
        }
    } else {
        LazyColumn(modifier = modifier.fillMaxSize()) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        AssistChip(
                            onClick = onShowAll,
                            label = { Text("All Videos (${videos.size})") },
                            leadingIcon = { Icon(Icons.Default.VideoLibrary, null, Modifier.size(18.dp)) }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onShowRecent,
                            label = { Text("Recent") },
                            leadingIcon = { Icon(Icons.Default.History, null, Modifier.size(18.dp)) }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onOpenStream,
                            label = { Text("Network Stream") },
                            leadingIcon = { Icon(Icons.Default.RssFeed, null, Modifier.size(18.dp)) }
                        )
                    }
                }
            }

            item {
                Text(
                    text = "${grouped.size} FOLDERS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            if (recentVideos.isNotEmpty()) {
                item {
                    ListItem(
                        headlineContent = { Text("Recent") },
                        supportingContent = { Text("${recentVideos.size} recent videos", color = MaxGreen) },
                        leadingContent = { Icon(Icons.Default.Schedule, null, modifier = Modifier.size(36.dp)) },
                        modifier = Modifier.clickable { onShowRecent() }
                    )
                }
            }

            items(grouped.entries.toList()) { (folder, folderVideos) ->
                ListItem(
                    headlineContent = { Text(folder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text("${folderVideos.size} videos") },
                    leadingContent = { Icon(Icons.Default.Folder, null, modifier = Modifier.size(36.dp)) },
                    modifier = Modifier.clickable { onSelectFolder(folder) }
                )
            }
        }
    }
}

@Composable
private fun MusicTab(
    modifier: Modifier,
    audios: List<AudioItem>,
    subTab: Int,
    onSubTabChange: (Int) -> Unit,
    onOpenAudio: (AudioItem) -> Unit
) {
    val tabs = listOf("SONGS", "FOLDERS", "ALBUMS", "ARTISTS")
    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = subTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(selected = subTab == idx, onClick = { onSubTabChange(idx) }, text = { Text(title, maxLines = 1) })
            }
        }
        if (audios.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No song found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            when (subTab) {
                0 -> LazyColumn(Modifier.fillMaxSize()) {
                    items(audios, key = { it.id }) { track ->
                        ListItem(
                            headlineContent = { Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text("${track.artist} • ${MediaRepository.formatDuration(track.durationMs)}") },
                            leadingContent = { Icon(Icons.Default.MusicNote, null, tint = MaxGreen) },
                            modifier = Modifier.clickable { onOpenAudio(track) }
                        )
                    }
                }
                1 -> {
                    val byFolder = audios.groupBy { it.folderName }
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(byFolder.entries.toList()) { (folder, list) ->
                            ListItem(
                                headlineContent = { Text(folder) },
                                supportingContent = { Text("${list.size} songs") },
                                leadingContent = { Icon(Icons.Default.Folder, null) },
                                modifier = Modifier.clickable { list.firstOrNull()?.let(onOpenAudio) }
                            )
                        }
                    }
                }
                2 -> {
                    val byAlbum = audios.groupBy { it.album }
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(byAlbum.entries.toList()) { (album, list) ->
                            ListItem(
                                headlineContent = { Text(album) },
                                supportingContent = { Text("${list.size} songs") },
                                leadingContent = { Icon(Icons.Default.Album, null) },
                                modifier = Modifier.clickable { list.firstOrNull()?.let(onOpenAudio) }
                            )
                        }
                    }
                }
                else -> {
                    val byArtist = audios.groupBy { it.artist }
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(byArtist.entries.toList()) { (artist, list) ->
                            ListItem(
                                headlineContent = { Text(artist) },
                                supportingContent = { Text("${list.size} songs") },
                                leadingContent = { Icon(Icons.Default.Person, null) },
                                modifier = Modifier.clickable { list.firstOrNull()?.let(onOpenAudio) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistTab(
    modifier: Modifier,
    playlists: List<UserPlaylist>,
    selectedPlaylistId: String?,
    videos: List<VideoItem>,
    onSelectPlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit
) {
    val activePlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }
    if (activePlaylist != null) {
        val videoMap = remember(videos) { videos.associateBy { it.uri.toString() } }
        val playlistVideos = activePlaylist.itemUris.mapNotNull { videoMap[it] }
        if (playlistVideos.isEmpty()) {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No items in ${activePlaylist.name} yet. Tap + on any video to add it.")
            }
        } else {
            LazyColumn(modifier.fillMaxSize()) {
                items(playlistVideos, key = { it.id }) { video ->
                    ListItem(
                        headlineContent = { Text(video.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(MediaRepository.formatDuration(video.durationMs)) },
                        leadingContent = { Icon(Icons.Default.PlayCircleOutline, null, tint = MaxGreen) },
                        modifier = Modifier.clickable { onOpenVideo(video, playlistVideos) }
                    )
                }
            }
        }
    } else {
        LazyColumn(modifier.fillMaxSize()) {
            item {
                Text(
                    "${playlists.size} Playlist(s)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
            items(playlists, key = { it.id }) { pl ->
                ListItem(
                    headlineContent = { Text(pl.name) },
                    supportingContent = { Text("${pl.itemUris.size} item(s)") },
                    leadingContent = {
                        Icon(
                            if (pl.id == "favorites") Icons.Default.Favorite else Icons.Default.QueueMusic,
                            null,
                            tint = MaxGreen
                        )
                    },
                    trailingContent = {
                        if (pl.id != "favorites") {
                            IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete playlist")
                            }
                        }
                    },
                    modifier = Modifier.clickable { onSelectPlaylist(pl.id) }
                )
            }
        }
    }
}
