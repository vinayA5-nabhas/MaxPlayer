package com.maxplayer.app.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.LruCache
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.Player
import com.maxplayer.app.data.*
import com.maxplayer.app.ui.theme.MaxGreen
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    videos: List<VideoItem>,
    audios: List<AudioItem>,
    playlists: List<UserPlaylist>,
    positions: Map<String, Long>,
    savedDurations: Map<String, Long>,
    firstSeenMap: Map<String, Long>,
    playedUris: Set<String>,
    navState: HomeNavState,
    onNavStateChange: (HomeNavState) -> Unit,
    settings: AppSettings,
    hasPermission: Boolean,
    isRefreshing: Boolean,
    isBackgroundScanning: Boolean,
    playingAudio: AudioItem?,
    isAudioPlaying: Boolean,
    audioPositionMs: Long,
    audioDurationMs: Long,
    audioShuffleEnabled: Boolean,
    audioRepeatMode: Int,
    onHashPin: (String) -> String,
    onUpdateSettings: (AppSettings) -> Unit,
    onToggleAudioPlayPause: () -> Unit,
    onAudioNext: () -> Unit,
    onAudioPrevious: () -> Unit,
    onAudioSeekTo: (Long) -> Unit,
    onToggleAudioShuffle: () -> Unit,
    onCycleAudioRepeat: () -> Unit,
    onCloseAudioPlayer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onRequestPermission: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onRefresh: () -> Unit,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit,
    onOpenAudio: (AudioItem, List<AudioItem>) -> Unit,
    onOpenNetworkStream: (String) -> Unit,
    openPrivacyRequest: Boolean = false,
    onPrivacyRequestHandled: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onTogglePlaylistItem: (String, String) -> Unit,
    onAddItemsToPlaylist: (String, Collection<String>) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onDeleteVideos: (List<VideoItem>) -> Unit,
    onDeleteAudios: (List<AudioItem>) -> Unit,
    onRenameVideo: (VideoItem, String) -> Unit,
    onRenameAudio: (AudioItem, String) -> Unit,
    onCopyVideos: (List<VideoItem>, File) -> Unit,
    onMoveVideos: (List<VideoItem>, File) -> Unit,
    onExitApp: () -> Unit
) {
    val context = LocalContext.current
    val selectedTab = navState.selectedTab
    val videoViewMode = navState.videoViewMode
    val selectedFolder = navState.selectedFolder
    val selectedDirectory = navState.selectedDirectory
    val selectedPlaylistId = navState.selectedPlaylistId

    fun setSelectedTab(tab: Int) { onNavStateChange(navState.copy(selectedTab = tab)) }
    fun setVideoViewMode(mode: VideoViewMode) { onNavStateChange(navState.copy(videoViewMode = mode)) }
    fun setSelectedFolder(folder: String?) { onNavStateChange(navState.copy(selectedFolder = folder)) }
    fun setSelectedDirectory(dir: String?) { onNavStateChange(navState.copy(selectedDirectory = dir)) }
    fun setSelectedPlaylistId(id: String?) { onNavStateChange(navState.copy(selectedPlaylistId = id)) }

    val homeDefaultViewMode = if (settings.homeMediaViewMode == "VIDEOS") VideoViewMode.ALL_VIDEOS else VideoViewMode.FOLDERS
    val isSubVideoMode = videoViewMode == VideoViewMode.RECENT ||
        videoViewMode == VideoViewMode.PRIVACY ||
        videoViewMode == VideoViewMode.DIRECTORIES

    LaunchedEffect(settings.showHistory, videoViewMode) {
        if (!settings.showHistory && videoViewMode == VideoViewMode.RECENT) {
            onNavStateChange(navState.copy(videoViewMode = homeDefaultViewMode))
        }
    }

    var showStreamDialog by remember { mutableStateOf(false) }
    var showDownloaderDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val sortByField = settings.sortByField
    val sortAscending = settings.sortAscending
    var showSortDialog by remember { mutableStateOf(false) }
    var musicSubTab by remember { mutableIntStateOf(0) }
    var selectedMusicGroup by remember { mutableStateOf<Pair<Int, String>?>(null) } // (subTab 1..3, groupName)
    var showAudioPlayerSheet by remember { mutableStateOf(false) }

    val visibleTabs = remember(settings.showMusicTab) {
        if (settings.showMusicTab) listOf(0, 1, 2) else listOf(0, 2)
    }
    val pagerScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = visibleTabs.indexOf(selectedTab).coerceAtLeast(0),
        pageCount = { visibleTabs.size }
    )

    // Open Privacy PIN prompt when navigated from Settings -> Privacy
    LaunchedEffect(openPrivacyRequest) {
        if (openPrivacyRequest) {
            showPinDialog = true
            onPrivacyRequestHandled()
        }
    }

    // Multi-select state (supports Video Folders, Videos, Music Groups & Songs)
    var selectionMode by remember { mutableStateOf(false) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedFolders by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedAudioUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedMusicGroups by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showSelectionMoreMenu by remember { mutableStateOf(false) }
    var pendingDeleteTargets by remember { mutableStateOf<Pair<List<VideoItem>, Int>?>(null) } // videos, selectedFolderCount (0 = video mode)
    var pendingDeleteAudios by remember { mutableStateOf<Pair<List<AudioItem>, Int>?>(null) } // audios, selectedGroupCount
    var propertiesVideos by remember { mutableStateOf<List<VideoItem>?>(null) }
    var propertiesAudios by remember { mutableStateOf<List<AudioItem>?>(null) }
    var renameTargetVideo by remember { mutableStateOf<VideoItem?>(null) }
    var renameTargetAudio by remember { mutableStateOf<AudioItem?>(null) }
    var folderActionTargets by remember { mutableStateOf<Pair<List<VideoItem>, Boolean>?>(null) } // videos, isMove
    var playlistPickerUris by remember { mutableStateOf<List<String>?>(null) }

    // Partition videos cleanly: Library vs Privacy Vault
    val libraryVideos = remember(videos, settings.excludedFolders, settings.privateUris, settings.hiddenUris, sortByField, sortAscending) {
        val base = videos.filter {
            it.folderName !in settings.excludedFolders &&
                it.uri.toString() !in settings.privateUris &&
                it.uri.toString() !in settings.hiddenUris
        }

        when (sortByField) {
            "NAME" -> if (sortAscending) base.sortedBy { it.title.lowercase() } else base.sortedByDescending { it.title.lowercase() }
            "SIZE" -> if (sortAscending) base.sortedBy { it.sizeBytes } else base.sortedByDescending { it.sizeBytes }
            "DURATION" -> if (sortAscending) base.sortedBy { it.durationMs } else base.sortedByDescending { it.durationMs }
            "LOCATION" -> if (sortAscending) base.sortedBy { it.relativePath.lowercase() } else base.sortedByDescending { it.relativePath.lowercase() }
            else -> if (sortAscending) base.sortedBy { it.dateAddedSec } else base.sortedByDescending { it.dateAddedSec }
        }
    }

    val privateVideos = remember(videos, settings.privateUris) {
        videos.filter { it.uri.toString() in settings.privateUris }
    }

    val isFolderSelectionContext = selectedTab == 0 &&
        selectedFolder == null &&
        selectedDirectory == null &&
        videoViewMode == VideoViewMode.FOLDERS

    val isMusicSelectionContext = selectedTab == 1
    val isMusicGroupSelectionContext = selectedTab == 1 && musicSubTab != 0 && selectedMusicGroup == null

    // Resolve currently selected VideoItems whether user selected folders or individual videos
    fun resolveSelectedVideos(): List<VideoItem> {
        return if (isFolderSelectionContext) {
            libraryVideos.filter { it.folderName in selectedFolders }
        } else {
            val source = if (videoViewMode == VideoViewMode.PRIVACY) privateVideos else libraryVideos
            source.filter { it.uri.toString() in selectedUris }
        }
    }

    // Resolve currently selected AudioItems whether user selected songs or music groups (folders/albums/artists)
    fun resolveSelectedAudios(): List<AudioItem> {
        return if (isMusicGroupSelectionContext) {
            audios.filter { a ->
                val groupKey = when (musicSubTab) {
                    1 -> a.folderName
                    2 -> a.album
                    else -> a.artist
                }
                groupKey in selectedMusicGroups
            }
        } else {
            audios.filter { it.uri.toString() in selectedAudioUris }
        }
    }

    val visibleSelectableFolders = remember(libraryVideos) {
        libraryVideos.map { it.folderName }.distinct()
    }
    val visibleSelectableVideoUris = remember(libraryVideos, privateVideos, selectedFolder, selectedDirectory, videoViewMode) {
        val activeList = when {
            selectedFolder != null -> libraryVideos.filter { it.folderName == selectedFolder }
            selectedDirectory != null -> libraryVideos.filter { it.relativePath == selectedDirectory }
            videoViewMode == VideoViewMode.ALL_VIDEOS -> libraryVideos
            videoViewMode == VideoViewMode.RECENT -> libraryVideos.sortedByDescending { it.dateAddedSec }.take(15)
            videoViewMode == VideoViewMode.PRIVACY -> privateVideos
            else -> emptyList()
        }
        activeList.map { it.uri.toString() }
    }
    val visibleSelectableMusicGroups = remember(audios, musicSubTab) {
        when (musicSubTab) {
            1 -> audios.map { it.folderName }.distinct()
            2 -> audios.map { it.album }.distinct()
            3 -> audios.map { it.artist }.distinct()
            else -> emptyList()
        }
    }
    val visibleSelectableAudioUris = remember(audios, selectedMusicGroup) {
        val grp = selectedMusicGroup
        val list = if (grp == null) {
            audios
        } else {
            audios.filter { a ->
                when (grp.first) {
                    1 -> a.folderName == grp.second
                    2 -> a.album == grp.second
                    else -> a.artist == grp.second
                }
            }
        }
        list.map { it.uri.toString() }
    }

    val selectionCount = when {
        isMusicGroupSelectionContext -> selectedMusicGroups.size
        isMusicSelectionContext -> selectedAudioUris.size
        isFolderSelectionContext -> selectedFolders.size
        else -> selectedUris.size
    }
    val totalSelectableCount = when {
        isMusicGroupSelectionContext -> visibleSelectableMusicGroups.size
        isMusicSelectionContext -> visibleSelectableAudioUris.size
        isFolderSelectionContext -> visibleSelectableFolders.size
        else -> visibleSelectableVideoUris.size
    }
    val isAllSelected = totalSelectableCount > 0 && when {
        isMusicGroupSelectionContext -> visibleSelectableMusicGroups.all { it in selectedMusicGroups }
        isMusicSelectionContext -> visibleSelectableAudioUris.all { it in selectedAudioUris }
        isFolderSelectionContext -> visibleSelectableFolders.all { it in selectedFolders }
        else -> visibleSelectableVideoUris.all { it in selectedUris }
    }

    fun shareAudios(targets: List<AudioItem>) {
        if (targets.isEmpty()) return
        val shareUris = MediaRepository.resolveShareableAudioUris(context, targets)
        if (shareUris.isEmpty()) {
            Toast.makeText(context, "Unable to share selected audio file(s)", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = if (shareUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "audio/*"
                putExtra(Intent.EXTRA_STREAM, shareUris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "audio/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, shareUris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share audio"))
        }.onFailure {
            Toast.makeText(context, "No app available to share", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareVideos(targets: List<VideoItem>) {
        if (targets.isEmpty()) return
        val shareUris = MediaRepository.resolveShareableUris(context, targets)
        if (shareUris.isEmpty()) {
            Toast.makeText(context, "Unable to share selected file(s)", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = if (shareUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "video/*"
                putExtra(Intent.EXTRA_STREAM, shareUris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "video/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, shareUris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share video"))
        }.onFailure {
            Toast.makeText(context, "No app available to share", Toast.LENGTH_SHORT).show()
        }
    }

    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    fun exitSelection() {
        selectionMode = false
        selectedUris = emptySet()
        selectedFolders = emptySet()
        selectedAudioUris = emptySet()
        selectedMusicGroups = emptySet()
        showSelectionMoreMenu = false
    }

    // Clear selection automatically if the user changes view mode, folder, or music subtab
    LaunchedEffect(selectedTab, videoViewMode, selectedFolder, selectedDirectory, musicSubTab, selectedMusicGroup) {
        exitSelection()
    }

    // Sync left/right swipe gestures on Home screen with the active bottom bar tab
    LaunchedEffect(pagerState.settledPage, visibleTabs) {
        val tabAtPage = visibleTabs.getOrNull(pagerState.settledPage) ?: 0
        if (tabAtPage != selectedTab) {
            exitSelection()
            setSelectedTab(tabAtPage)
        }
    }

    // Sync programmatic tab changes (Back button, Search selection, etc.) into HorizontalPager
    LaunchedEffect(selectedTab, visibleTabs) {
        val targetPage = visibleTabs.indexOf(selectedTab).coerceAtLeast(0)
        if (pagerState.currentPage != targetPage) {
            pagerState.animateScrollToPage(targetPage)
        }
    }

    // Intercept system Back button inside HomeScreen:
    // Go back through inner screens first; only quit the app on double-press Back at the root Video screen.
    BackHandler(enabled = !showSearch) {
        when {
            showAudioPlayerSheet -> showAudioPlayerSheet = false
            selectionMode -> exitSelection()
            selectedTab == 0 && selectedFolder != null -> setSelectedFolder(null)
            selectedTab == 0 && selectedDirectory != null -> setSelectedDirectory(null)
            selectedTab == 0 && isSubVideoMode -> setVideoViewMode(homeDefaultViewMode)
            selectedTab == 1 && selectedMusicGroup != null -> selectedMusicGroup = null
            selectedTab == 2 && selectedPlaylistId != null -> setSelectedPlaylistId(null)
            selectedTab != 0 -> setSelectedTab(0)
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs < 2000L) {
                    onExitApp()
                } else {
                    lastBackPressMs = now
                    Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Dedicated, distraction-free Search Screen matching clean full-screen dark design
    if (showSearch) {
        SearchScreen(
            activeTab = selectedTab,
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            videos = libraryVideos,
            audios = audios,
            playlists = playlists,
            positions = positions,
            savedDurations = savedDurations,
            showPlayedProgress = settings.showFieldProgress,
            onClose = {
                showSearch = false
                searchQuery = ""
            },
            onOpenVideo = { video, results ->
                showSearch = false
                searchQuery = ""
                onOpenVideo(video, results)
            },
            onOpenAudio = { audio ->
                showSearch = false
                searchQuery = ""
                onOpenAudio(audio, audios)
            },
            onSelectPlaylist = { plId ->
                showSearch = false
                searchQuery = ""
                onNavStateChange(navState.copy(selectedTab = 2, selectedPlaylistId = plId))
            },
            onAddToPlaylist = { uriStr ->
                playlistPickerUris = listOf(uriStr)
            }
        )
    } else {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        if (selectionMode) {
                            Surface(
                                onClick = { exitSelection() },
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Cancel selection",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (totalSelectableCount > 0) "$selectionCount / $totalSelectableCount Selected" else "$selectionCount Selected",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            val title = when {
                                selectedTab == 0 && selectedFolder != null -> selectedFolder!!
                                selectedTab == 0 && selectedDirectory != null -> selectedDirectory!!
                                selectedTab == 0 && videoViewMode == VideoViewMode.RECENT -> "Recent"
                                selectedTab == 0 && videoViewMode == VideoViewMode.DIRECTORIES -> "Directories"
                                selectedTab == 0 && videoViewMode == VideoViewMode.PRIVACY -> "Privacy Vault"
                                selectedTab == 0 -> "Max Player"
                                selectedTab == 1 && selectedMusicGroup != null -> selectedMusicGroup!!.second
                                selectedTab == 1 -> "Music"
                                selectedPlaylistId != null -> playlists.firstOrNull { it.id == selectedPlaylistId }?.name ?: "Playlist"
                                else -> "Playlist"
                            }
                            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    navigationIcon = {
                        val canGoBack = !selectionMode && (
                            (selectedTab == 0 && (selectedFolder != null || selectedDirectory != null || isSubVideoMode)) ||
                            (selectedTab == 1 && selectedMusicGroup != null) ||
                            (selectedTab == 2 && selectedPlaylistId != null)
                        )
                        if (canGoBack) {
                            IconButton(onClick = {
                                when {
                                    selectedTab == 0 && selectedFolder != null -> setSelectedFolder(null)
                                    selectedTab == 0 && selectedDirectory != null -> setSelectedDirectory(null)
                                    selectedTab == 0 && isSubVideoMode -> setVideoViewMode(homeDefaultViewMode)
                                    selectedTab == 1 && selectedMusicGroup != null -> selectedMusicGroup = null
                                    else -> setSelectedPlaylistId(null)
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        }
                    },
                    actions = {
                        if (selectionMode) {
                            val hasSelection = selectionCount > 0
                            // 1. Single Select-All toggle button at top
                            Surface(
                                onClick = {
                                    when {
                                        isMusicGroupSelectionContext -> {
                                            selectedMusicGroups = if (isAllSelected) emptySet() else visibleSelectableMusicGroups.toSet()
                                            if (selectedMusicGroups.isEmpty()) selectionMode = false
                                        }
                                        isMusicSelectionContext -> {
                                            selectedAudioUris = if (isAllSelected) emptySet() else visibleSelectableAudioUris.toSet()
                                            if (selectedAudioUris.isEmpty()) selectionMode = false
                                        }
                                        isFolderSelectionContext -> {
                                            selectedFolders = if (isAllSelected) emptySet() else visibleSelectableFolders.toSet()
                                            if (selectedFolders.isEmpty()) selectionMode = false
                                        }
                                        else -> {
                                            selectedUris = if (isAllSelected) emptySet() else visibleSelectableVideoUris.toSet()
                                            if (selectedUris.isEmpty()) selectionMode = false
                                        }
                                    }
                                },
                                color = if (isAllSelected) MaxGreen.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.padding(end = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(38.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SelectAll,
                                        contentDescription = if (isAllSelected) "Deselect all" else "Select all",
                                        tint = if (isAllSelected) MaxGreen else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // 2. Privacy Lock / Unlock (for videos)
                            if (!isMusicSelectionContext) {
                                IconButton(
                                    enabled = hasSelection,
                                    onClick = {
                                        val targetUris = resolveSelectedVideos().map { it.uri.toString() }.toSet()
                                        if (targetUris.isNotEmpty()) {
                                            if (videoViewMode == VideoViewMode.PRIVACY) {
                                                onUpdateSettings(settings.copy(privateUris = settings.privateUris - targetUris))
                                                Toast.makeText(context, "Unhidden from Privacy Vault", Toast.LENGTH_SHORT).show()
                                            } else {
                                                onUpdateSettings(settings.copy(privateUris = settings.privateUris + targetUris))
                                                Toast.makeText(context, "Moved ${targetUris.size} video(s) to Privacy Vault", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        exitSelection()
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (videoViewMode == VideoViewMode.PRIVACY) Icons.Default.LockOpen else Icons.Default.Lock,
                                        contentDescription = "Privacy"
                                    )
                                }
                            }

                            // 3. Delete (Permanent deletion with confirmation — supports both Videos & Audio)
                            IconButton(
                                enabled = hasSelection,
                                onClick = {
                                    if (isMusicSelectionContext) {
                                        val targets = resolveSelectedAudios()
                                        if (targets.isNotEmpty()) {
                                            pendingDeleteAudios = Pair(targets, if (isMusicGroupSelectionContext) selectedMusicGroups.size else 0)
                                        }
                                    } else {
                                        val targets = resolveSelectedVideos()
                                        if (targets.isNotEmpty()) {
                                            pendingDeleteTargets = Pair(targets, if (isFolderSelectionContext) selectedFolders.size else 0)
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete"
                                )
                            }

                            // 4. More Actions icon (replaces 3 vertical dots)
                            Box {
                                IconButton(
                                    enabled = hasSelection,
                                    onClick = { showSelectionMoreMenu = true }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Apps,
                                        contentDescription = "More actions"
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSelectionMoreMenu,
                                    onDismissRequest = { showSelectionMoreMenu = false }
                                ) {
                                    if (isMusicSelectionContext) {
                                        DropdownMenuItem(
                                            text = { Text("Add to playlist") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) },
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                val uris = resolveSelectedAudios().map { it.uri.toString() }
                                                if (uris.isNotEmpty()) playlistPickerUris = uris
                                            }
                                        )
                                        if (!isMusicGroupSelectionContext && selectionCount == 1) {
                                            DropdownMenuItem(
                                                text = { Text("Rename") },
                                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                                                onClick = {
                                                    showSelectionMoreMenu = false
                                                    val single = resolveSelectedAudios().firstOrNull()
                                                    if (single != null) renameTargetAudio = single
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Share") },
                                            leadingIcon = { Icon(Icons.Default.Share, null) },
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                shareAudios(resolveSelectedAudios())
                                                exitSelection()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Info") },
                                            leadingIcon = { Icon(Icons.Default.Info, null) },
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                val targets = resolveSelectedAudios()
                                                if (targets.isNotEmpty()) propertiesAudios = targets
                                            }
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = { Text("Add to playlist") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) },
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                val uris = resolveSelectedVideos().map { it.uri.toString() }
                                                if (uris.isNotEmpty()) playlistPickerUris = uris
                                            }
                                        )
                                        if (!isFolderSelectionContext && selectionCount == 1) {
                                            DropdownMenuItem(
                                                text = { Text("Rename") },
                                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                                                onClick = {
                                                    showSelectionMoreMenu = false
                                                    val single = resolveSelectedVideos().firstOrNull()
                                                    if (single != null) renameTargetVideo = single
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Share") },
                                            leadingIcon = { Icon(Icons.Default.Share, null) },
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                shareVideos(resolveSelectedVideos())
                                                exitSelection()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Copy") },
                                            leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                val targets = resolveSelectedVideos()
                                                if (targets.isNotEmpty()) folderActionTargets = Pair(targets, false)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Move") },
                                            leadingIcon = { Icon(Icons.Default.DriveFileMove, null) },
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                val targets = resolveSelectedVideos()
                                                if (targets.isNotEmpty()) folderActionTargets = Pair(targets, true)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Hide") },
                                            leadingIcon = { Icon(Icons.Default.VisibilityOff, null) },
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                if (isFolderSelectionContext) {
                                                    val foldersToHide = selectedFolders
                                                    onUpdateSettings(settings.copy(excludedFolders = settings.excludedFolders + foldersToHide))
                                                    Toast.makeText(
                                                        context,
                                                        "Hidden ${foldersToHide.size} folder${if (foldersToHide.size == 1) "" else "s"}",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                } else {
                                                    val urisToHide = resolveSelectedVideos().map { it.uri.toString() }.toSet()
                                                    onUpdateSettings(settings.copy(hiddenUris = settings.hiddenUris + urisToHide))
                                                    Toast.makeText(
                                                        context,
                                                        "Hidden ${urisToHide.size} video${if (urisToHide.size == 1) "" else "s"} (restore in Settings)",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                                exitSelection()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Info") },
                                            leadingIcon = { Icon(Icons.Default.Info, null) },
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                val targets = resolveSelectedVideos()
                                                if (targets.isNotEmpty()) propertiesVideos = targets
                                            }
                                        )
                                    }
                                }
                            }
                        } else {
                            IconButton(onClick = {
                                searchQuery = ""
                                showSearch = true
                            }) {
                                Icon(Icons.Default.Search, contentDescription = "Search")
                            }
                            if (selectedTab == 0) {
                                IconButton(onClick = { showSortDialog = true }) {
                                    Icon(Icons.Default.Tune, contentDescription = "Quick Settings & Sort")
                                }
                            }
                            IconButton(onClick = onOpenSettings) {
                                Icon(Icons.Default.Settings, contentDescription = "Settings")
                            }
                        }
                    }
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    playingAudio?.let { track ->
                        val effectiveAudioDur = if (audioDurationMs > 0L) audioDurationMs else track.durationMs
                        val audioProg = if (effectiveAudioDur > 0L) {
                            (audioPositionMs.toFloat() / effectiveAudioDur.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            tonalElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clickable { showAudioPlayerSheet = true }
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaxGreen.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.MusicNote, null, tint = MaxGreen, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = track.artist,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = onAudioPrevious,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(
                                        onClick = onToggleAudioPlayPause,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(
                                            if (isAudioPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = "Play/Pause",
                                            tint = MaxGreen,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = onAudioNext,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.SkipNext, contentDescription = "Next", modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(
                                        onClick = onCloseAudioPlayer,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Stop", modifier = Modifier.size(18.dp))
                                    }
                                }
                                if (effectiveAudioDur > 0L) {
                                    LinearProgressIndicator(
                                        progress = { audioProg },
                                        color = MaxGreen,
                                        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.5.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Sleek Floating Bottom Dock: Navigation Pill (Video, Music, Playlist) + Separate Network Stream & Downloader Buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isLight = settings.themeMode == AppThemeMode.LIGHT
                        val pillBg = if (isLight) Color.White else Color(0xFF1A1D21)
                        val pillBorder = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.09f)

                        Surface(
                            color = pillBg,
                            shape = RoundedCornerShape(32.dp),
                            border = BorderStroke(1.dp, pillBorder),
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FloatingDockTabButton(
                                    icon = Icons.Default.VideoLibrary,
                                    contentDescription = "Video",
                                    selected = selectedTab == 0,
                                    onClick = {
                                        exitSelection()
                                        setSelectedTab(0)
                                        val idx = visibleTabs.indexOf(0)
                                        if (idx >= 0) pagerScope.launch { pagerState.animateScrollToPage(idx) }
                                    }
                                )
                                if (settings.showMusicTab) {
                                    FloatingDockTabButton(
                                        icon = Icons.Default.MusicNote,
                                        contentDescription = "Music",
                                        selected = selectedTab == 1,
                                        onClick = {
                                            exitSelection()
                                            setSelectedTab(1)
                                            val idx = visibleTabs.indexOf(1)
                                            if (idx >= 0) pagerScope.launch { pagerState.animateScrollToPage(idx) }
                                        }
                                    )
                                }
                                FloatingDockTabButton(
                                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                                    contentDescription = "Playlist",
                                    selected = selectedTab == 2,
                                    onClick = {
                                        exitSelection()
                                        setSelectedTab(2)
                                        val idx = visibleTabs.indexOf(2)
                                        if (idx >= 0) pagerScope.launch { pagerState.animateScrollToPage(idx) }
                                    }
                                )
                            }
                        }

                        Spacer(Modifier.width(10.dp))

                        // Separate Floating Action Buttons: Network Stream & Downloader
                        FloatingDockActionButton(
                            icon = Icons.Default.RssFeed,
                            contentDescription = "Network Stream",
                            onClick = { showStreamDialog = true }
                        )

                        Spacer(Modifier.width(8.dp))

                        FloatingDockActionButton(
                            icon = Icons.Default.Download,
                            contentDescription = "Downloader",
                            onClick = { showDownloaderDialog = true }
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
                        Icon(Icons.Default.FolderOpen, null, tint = MaxGreen, modifier = Modifier.size(64.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Media & Notification Permissions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Allow Photos & videos, Music & audio, and Notifications so Max Player can scan your media library and display playback controls in the notification bar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(20.dp))
                        Button(onClick = onRequestPermission) {
                            Text("Allow Media & Notifications")
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(onClick = onRequestAllFilesAccess) {
                                Text("Allow All Files Access (MKV & Folders)")
                            }
                        }
                    }
                }
                return@Scaffold
            }

            val pullRefreshState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    ThumbnailCache.clear()
                    onRefresh()
                },
                state = pullRefreshState,
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullRefreshState,
                        isRefreshing = isRefreshing,
                        color = MaxGreen,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (isBackgroundScanning && !isRefreshing) {
                        LinearProgressIndicator(
                            color = MaxGreen,
                            trackColor = MaxGreen.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        )
                    }
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = !selectionMode,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) { pageIndex ->
                        when (visibleTabs.getOrElse(pageIndex) { 0 }) {
                            0 -> VideoTab(
                                modifier = Modifier.fillMaxSize(),
                                libraryVideos = libraryVideos,
                                privateVideos = privateVideos,
                                positions = positions,
                                savedDurations = savedDurations,
                                firstSeenMap = firstSeenMap,
                                playedUris = playedUris,
                                settings = settings,
                                showHistory = settings.showHistory,
                                viewMode = videoViewMode,
                                selectedFolder = selectedFolder,
                                selectedDirectory = selectedDirectory,
                                selectionMode = selectionMode,
                                selectedUris = selectedUris,
                                selectedFolders = selectedFolders,
                                onToggleSelect = { uriStr ->
                                    selectionMode = true
                                    selectedUris = if (uriStr in selectedUris) selectedUris - uriStr else selectedUris + uriStr
                                    if (selectedUris.isEmpty()) selectionMode = false
                                },
                                onToggleSelectFolder = { folder ->
                                    selectionMode = true
                                    selectedFolders = if (folder in selectedFolders) selectedFolders - folder else selectedFolders + folder
                                    if (selectedFolders.isEmpty()) selectionMode = false
                                },
                                onSelectFolder = { setSelectedFolder(it) },
                                onSelectDirectory = { setSelectedDirectory(it) },
                                onChangeViewMode = { mode ->
                                    if (mode == VideoViewMode.PRIVACY) {
                                        showPinDialog = true
                                    } else {
                                        setVideoViewMode(mode)
                                    }
                                },
                                sortByField = sortByField,
                                sortAscending = sortAscending,
                                onOpenVideo = onOpenVideo,
                                onAddToPlaylist = { playlistPickerUris = listOf(it.uri.toString()) },
                                onUnhideFromPrivacy = { video ->
                                    onUpdateSettings(settings.copy(privateUris = settings.privateUris - video.uri.toString()))
                                }
                            )
                            1 -> MusicTab(
                                modifier = Modifier.fillMaxSize(),
                                audios = audios,
                                subTab = musicSubTab,
                                selectedGroup = selectedMusicGroup,
                                playingAudioUri = playingAudio?.uri?.toString(),
                                isAudioPlaying = isAudioPlaying,
                                selectionMode = selectionMode && isMusicSelectionContext,
                                selectedAudioUris = selectedAudioUris,
                                selectedMusicGroups = selectedMusicGroups,
                                onSubTabChange = {
                                    musicSubTab = it
                                    selectedMusicGroup = null
                                },
                                onSelectGroup = { grp -> selectedMusicGroup = grp },
                                onToggleSelectAudio = { uriStr ->
                                    selectionMode = true
                                    selectedAudioUris = if (uriStr in selectedAudioUris) selectedAudioUris - uriStr else selectedAudioUris + uriStr
                                    if (selectedAudioUris.isEmpty()) selectionMode = false
                                },
                                onToggleSelectMusicGroup = { grpName ->
                                    selectionMode = true
                                    selectedMusicGroups = if (grpName in selectedMusicGroups) selectedMusicGroups - grpName else selectedMusicGroups + grpName
                                    if (selectedMusicGroups.isEmpty()) selectionMode = false
                                },
                                onOpenAudio = onOpenAudio,
                                onAddAudioToPlaylist = { playlistPickerUris = listOf(it.uri.toString()) }
                            )
                            else -> PlaylistTab(
                                modifier = Modifier.fillMaxSize(),
                                playlists = playlists,
                                selectedPlaylistId = selectedPlaylistId,
                                videos = videos,
                                audios = audios,
                                onSelectPlaylist = { setSelectedPlaylistId(it) },
                                onDeletePlaylist = onDeletePlaylist,
                                onOpenVideo = onOpenVideo,
                                onOpenAudio = onOpenAudio
                            )
                        }
                    }
                }
            }
        }
    }

    // Network Stream Dialog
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

    // Direct Video Downloader Dialog (Android DownloadManager)
    if (showDownloaderDialog) {
        var url by remember { mutableStateOf("") }
        var fileName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDownloaderDialog = false },
            title = { Text("Direct Video Downloader") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter a direct MP4 / MKV / WebM video link to save it to Movies/MaxPlayer.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Direct Video URL (https://...)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = fileName,
                        onValueChange = { fileName = it },
                        label = { Text("File name (optional, e.g. clip.mp4)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = url.trim()
                    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                        runCatching {
                            val uri = Uri.parse(trimmed)
                            val name = fileName.trim().ifBlank {
                                uri.lastPathSegment?.takeIf { it.contains(".") } ?: "MaxPlayer_${System.currentTimeMillis()}.mp4"
                            }
                            val req = DownloadManager.Request(uri)
                                .setTitle(name)
                                .setDescription("Downloading with Max Player")
                                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                .setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, "MaxPlayer/$name")
                            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                            dm.enqueue(req)
                            Toast.makeText(context, "Download started: $name", Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            Toast.makeText(context, "Download failed: ${it.message}", Toast.LENGTH_SHORT).show()
                        }
                        showDownloaderDialog = false
                    } else {
                        Toast.makeText(context, "Enter a valid http:// or https:// URL", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Download") }
            },
            dismissButton = {
                TextButton(onClick = { showDownloaderDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Privacy Vault PIN Dialog
    if (showPinDialog) {
        val isSettingPin = settings.privacyPinHash.isBlank()
        var pinInput by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (isSettingPin) "Set Privacy PIN" else "Unlock Privacy Vault") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isSettingPin) "Create a 4-digit PIN to protect private videos."
                        else "Enter your 4-digit Privacy PIN.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                        label = { Text("4-digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    pinError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pinInput.length < 4) {
                        pinError = "PIN must be 4 digits."
                    } else if (isSettingPin) {
                        onUpdateSettings(settings.copy(privacyPinHash = onHashPin(pinInput)))
                        showPinDialog = false
                        setVideoViewMode(VideoViewMode.PRIVACY)
                    } else if (onHashPin(pinInput) == settings.privacyPinHash) {
                        showPinDialog = false
                        setVideoViewMode(VideoViewMode.PRIVACY)
                    } else {
                        pinError = "Incorrect PIN. Try again."
                    }
                }) { Text(if (isSettingPin) "Save PIN" else "Unlock") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Create Playlist Dialog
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

    // Add-to-Playlist Picker Dialog
    playlistPickerUris?.let { uris ->
        AlertDialog(
            onDismissRequest = { playlistPickerUris = null },
            title = { Text("Add to Playlist") },
            text = {
                LazyColumn {
                    items(playlists, key = { it.id }) { pl ->
                        val included = uris.all { it in pl.itemUris }
                        ListItem(
                            headlineContent = { Text(pl.name) },
                            trailingContent = {
                                Checkbox(
                                    checked = included,
                                    onCheckedChange = {
                                        if (uris.size == 1) onTogglePlaylistItem(pl.id, uris.first())
                                        else onAddItemsToPlaylist(pl.id, uris)
                                    }
                                )
                            },
                            modifier = Modifier.clickable {
                                if (uris.size == 1) onTogglePlaylistItem(pl.id, uris.first())
                                else onAddItemsToPlaylist(pl.id, uris)
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    playlistPickerUris = null
                    exitSelection()
                }) { Text("Done") }
            }
        )
    }

    // Permanent Delete Confirmation Dialog (strictly deletes ONLY video files)
    pendingDeleteTargets?.let { (targets, folderCount) ->
        val totalBytes = remember(targets) { targets.sumOf { it.sizeBytes } }
        val titleText = if (folderCount > 0) {
            "Delete videos in $folderCount folder${if (folderCount == 1) "" else "s"}?"
        } else {
            "Delete ${targets.size} video${if (targets.size == 1) "" else "s"}?"
        }
        val bodyText = if (folderCount > 0) {
            "Permanently delete ${targets.size} video${if (targets.size == 1) "" else "s"} (${MediaRepository.formatSize(totalBytes)}) in the selected folder${if (folderCount == 1) "" else "s"}? Other non-video files and the folder itself will NOT be deleted."
        } else if (targets.size == 1) {
            "Permanently delete \"${targets.first().title}\" (${MediaRepository.formatSize(totalBytes)}) from device storage? This cannot be undone."
        } else {
            "Permanently delete ${targets.size} selected videos (${MediaRepository.formatSize(totalBytes)}) from device storage? This cannot be undone."
        }

        AlertDialog(
            onDismissRequest = { pendingDeleteTargets = null },
            title = { Text(titleText) },
            text = { Text(bodyText) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteTargets = null
                    exitSelection()
                    onDeleteVideos(targets)
                }) {
                    Text("Delete Videos", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTargets = null }) { Text("Cancel") }
            }
        )
    }

    // Properties Dialog (for 1 or multiple selected videos)
    propertiesVideos?.let { targets ->
        val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
        val totalSize = remember(targets) { targets.sumOf { it.sizeBytes } }
        val totalDuration = remember(targets) { targets.sumOf { it.durationMs } }

        AlertDialog(
            onDismissRequest = { propertiesVideos = null },
            title = { Text("Properties") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (targets.size == 1) {
                        val v = targets.first()
                        PropertyRow("File name", v.title)
                        PropertyRow("Folder", v.folderName)
                        PropertyRow("Location", v.relativePath)
                        PropertyRow("Size", MediaRepository.formatSize(v.sizeBytes))
                        PropertyRow("Duration", MediaRepository.formatDuration(v.durationMs))
                        if (v.width > 0 && v.height > 0) {
                            PropertyRow("Resolution", "${v.width} × ${v.height}")
                        }
                        if (v.dateAddedSec > 0L) {
                            PropertyRow("Modified", dateFormat.format(Date(v.dateAddedSec * 1000L)))
                        }
                    } else {
                        val folders = targets.map { it.folderName }.distinct()
                        PropertyRow("Selected items", "${targets.size} videos")
                        PropertyRow("Total size", MediaRepository.formatSize(totalSize))
                        PropertyRow("Total duration", MediaRepository.formatDuration(totalDuration))
                        PropertyRow("Folders", folders.joinToString(", "))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { propertiesVideos = null }) { Text("OK", color = MaxGreen) }
            }
        )
    }

    // Rename Video Dialog
    renameTargetVideo?.let { target ->
        val origExt = target.title.substringAfterLast('.', "")
        val initialBase = if (origExt.isNotEmpty()) target.title.substringBeforeLast('.') else target.title
        var newName by remember(target.uri) { mutableStateOf(initialBase) }

        AlertDialog(
            onDismissRequest = { renameTargetVideo = null },
            title = { Text("Rename video") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("New name") },
                        singleLine = true
                    )
                    if (origExt.isNotEmpty()) {
                        Text(
                            text = "Extension .$origExt will be kept automatically",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = newName.trim()
                    if (trimmed.isNotEmpty()) {
                        renameTargetVideo = null
                        exitSelection()
                        onRenameVideo(target, trimmed)
                    }
                }) { Text("Rename", color = MaxGreen, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { renameTargetVideo = null }) { Text("Cancel") }
            }
        )
    }

    // Copy / Move Destination Folder Picker Dialog
    folderActionTargets?.let { (targets, isMove) ->
        val destFolders = remember(videos) { MediaRepository.getDestinationFolders(context, videos) }
        var showCreateFolderInput by remember { mutableStateOf(false) }
        var newFolderName by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { folderActionTargets = null },
            title = { Text(if (isMove) "Move ${targets.size} video(s) to" else "Copy ${targets.size} video(s) to") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (showCreateFolderInput) {
                        OutlinedTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            label = { Text("New folder name (in Movies)") },
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { showCreateFolderInput = false }) { Text("Back") }
                            TextButton(onClick = {
                                val clean = newFolderName.trim().replace(Regex("[\\/:*?\"<>|]"), "_")
                                if (clean.isNotEmpty()) {
                                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), clean)
                                    folderActionTargets = null
                                    exitSelection()
                                    if (isMove) onMoveVideos(targets, dir) else onCopyVideos(targets, dir)
                                }
                            }) { Text(if (isMove) "Move here" else "Copy here", color = MaxGreen) }
                        }
                    } else {
                        TextButton(onClick = { showCreateFolderInput = true }) {
                            Icon(Icons.Default.CreateNewFolder, null, tint = MaxGreen, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Create new folder", color = MaxGreen)
                        }
                        LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                            items(destFolders, key = { it.absolutePath }) { dir ->
                                ListItem(
                                    headlineContent = { Text(dir.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    supportingContent = { Text(dir.absolutePath, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp) },
                                    leadingContent = { Icon(Icons.Default.Folder, null, tint = MaxGreen) },
                                    modifier = Modifier.clickable {
                                        folderActionTargets = null
                                        exitSelection()
                                        if (isMove) onMoveVideos(targets, dir) else onCopyVideos(targets, dir)
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { folderActionTargets = null }) { Text("Cancel") }
            }
        )
    }

    // Permanent Audio Delete Confirmation Dialog (strictly deletes ONLY audio files)
    pendingDeleteAudios?.let { (targets, groupCount) ->
        val totalBytes = remember(targets) { targets.sumOf { it.sizeBytes } }
        val sizeStr = if (totalBytes > 0L) " (${MediaRepository.formatSize(totalBytes)})" else ""
        val titleText = if (groupCount > 0) {
            "Delete songs in $groupCount item${if (groupCount == 1) "" else "s"}?"
        } else {
            "Delete ${targets.size} audio file${if (targets.size == 1) "" else "s"}?"
        }
        val bodyText = if (targets.size == 1) {
            "Permanently delete \"${targets.first().title}\"$sizeStr from device storage? This cannot be undone."
        } else {
            "Permanently delete ${targets.size} audio files$sizeStr from device storage? Other non-audio files and folders will NOT be deleted."
        }

        AlertDialog(
            onDismissRequest = { pendingDeleteAudios = null },
            title = { Text(titleText) },
            text = { Text(bodyText) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteAudios = null
                    exitSelection()
                    onDeleteAudios(targets)
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteAudios = null }) { Text("Cancel") }
            }
        )
    }

    // Rename Audio Dialog
    renameTargetAudio?.let { target ->
        val initialBase = target.title.substringBeforeLast('.').ifBlank { target.title }
        var newName by remember(target.uri) { mutableStateOf(initialBase) }

        AlertDialog(
            onDismissRequest = { renameTargetAudio = null },
            title = { Text("Rename audio") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New file name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = newName.trim()
                    if (trimmed.isNotEmpty()) {
                        renameTargetAudio = null
                        exitSelection()
                        onRenameAudio(target, trimmed)
                    }
                }) { Text("Rename", color = MaxGreen, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { renameTargetAudio = null }) { Text("Cancel") }
            }
        )
    }

    // Audio Info / Properties Dialog
    propertiesAudios?.let { targets ->
        val totalSize = remember(targets) { targets.sumOf { it.sizeBytes } }
        val totalDur = remember(targets) { targets.sumOf { it.durationMs } }
        AlertDialog(
            onDismissRequest = { propertiesAudios = null },
            title = { Text("Audio Info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (targets.size == 1) {
                        val a = targets.first()
                        PropertyRow("Title", a.title)
                        PropertyRow("Artist", a.artist)
                        PropertyRow("Album", a.album)
                        PropertyRow("Folder", a.folderName)
                        if (a.durationMs > 0L) PropertyRow("Duration", MediaRepository.formatDuration(a.durationMs))
                        if (a.sizeBytes > 0L) PropertyRow("Size", MediaRepository.formatSize(a.sizeBytes))
                    } else {
                        PropertyRow("Selected songs", "${targets.size}")
                        if (totalDur > 0L) PropertyRow("Total duration", MediaRepository.formatDuration(totalDur))
                        if (totalSize > 0L) PropertyRow("Total size", MediaRepository.formatSize(totalSize))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { propertiesAudios = null }) { Text("OK", color = MaxGreen) }
            }
        )
    }

    // Full Now Playing Audio Player Popup (opens when tapping Mini Audio Bar)
    if (showAudioPlayerSheet) {
        val track = playingAudio
        if (track == null) {
            showAudioPlayerSheet = false
        } else {
            val effectiveDur = if (audioDurationMs > 0L) audioDurationMs else track.durationMs
            var scrubbing by remember { mutableStateOf(false) }
            var scrubPos by remember { mutableLongStateOf(audioPositionMs) }
            val shownPos = if (scrubbing) scrubPos else audioPositionMs

            Dialog(
                onDismissRequest = { showAudioPlayerSheet = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .widthIn(max = 440.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Now Playing",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            IconButton(onClick = { showAudioPlayerSheet = false }) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Minimize")
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Music Artwork Card
                        Box(
                            modifier = Modifier
                                .size(170.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(MaxGreen.copy(alpha = 0.14f))
                                .border(1.dp, MaxGreen.copy(alpha = 0.35f), RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = MaxGreen,
                                modifier = Modifier.size(72.dp)
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${track.artist} • ${track.album}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(16.dp))

                        // Seekbar
                        Slider(
                            value = if (effectiveDur > 0L) (shownPos.toFloat() / effectiveDur.toFloat()).coerceIn(0f, 1f) else 0f,
                            onValueChange = { frac ->
                                scrubbing = true
                                scrubPos = (frac * effectiveDur).toLong()
                            },
                            onValueChangeFinished = {
                                onAudioSeekTo(scrubPos)
                                scrubbing = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = MaxGreen,
                                activeTrackColor = MaxGreen
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = MediaRepository.formatDuration(shownPos),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = MediaRepository.formatDuration(effectiveDur),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        // Transport controls: Shuffle, Previous, Play/Pause, Next, Repeat
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            IconButton(onClick = onToggleAudioShuffle) {
                                Icon(
                                    imageVector = Icons.Default.Shuffle,
                                    contentDescription = "Shuffle",
                                    tint = if (audioShuffleEnabled) MaxGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = onAudioPrevious) {
                                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(30.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(MaxGreen)
                                    .clickable(onClick = onToggleAudioPlayPause),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isAudioPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = Color.Black,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            IconButton(onClick = onAudioNext) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Next", modifier = Modifier.size(30.dp))
                            }
                            IconButton(onClick = onCycleAudioRepeat) {
                                Icon(
                                    imageVector = if (audioRepeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                    contentDescription = "Repeat",
                                    tint = if (audioRepeatMode != Player.REPEAT_MODE_OFF) MaxGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Quick bottom utilities: Equalizer & Add to Playlist
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            TextButton(onClick = {
                                showAudioPlayerSheet = false
                                onOpenEqualizer()
                            }) {
                                Icon(Icons.Default.Equalizer, null, tint = MaxGreen, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Equalizer", color = MaxGreen)
                            }
                            TextButton(onClick = {
                                playlistPickerUris = listOf(track.uri.toString())
                            }) {
                                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null, tint = MaxGreen, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Playlist", color = MaxGreen)
                            }
                        }
                    }
                }
            }
        }
    }

    // Quick Settings & Sort Centered Popup Dialog (responsive to every screen height, width & font scale)
    if (showSortDialog) {
        val screenHeightDp = LocalConfiguration.current.screenHeightDp
        val maxDialogHeight = (screenHeightDp * 0.86f).coerceAtLeast(360f).dp

        var tempViewMode by remember(showSortDialog) {
            mutableStateOf(
                if (settings.homeMediaViewMode == "VIDEOS") VideoViewMode.ALL_VIDEOS else VideoViewMode.FOLDERS
            )
        }
        var tempField by remember(showSortDialog) { mutableStateOf(settings.sortByField) }
        var tempAsc by remember(showSortDialog) { mutableStateOf(settings.sortAscending) }
        var tempDuration by remember(showSortDialog) { mutableStateOf(settings.showFieldDuration) }
        var tempFolderDuration by remember(showSortDialog) { mutableStateOf(settings.showFieldFolderDuration) }
        var tempExtension by remember(showSortDialog) { mutableStateOf(settings.showFieldExtension) }
        var tempPath by remember(showSortDialog) { mutableStateOf(settings.showFieldPath) }
        var tempProgress by remember(showSortDialog) { mutableStateOf(settings.showFieldProgress) }
        var tempResolution by remember(showSortDialog) { mutableStateOf(settings.showFieldResolution) }
        var tempSize by remember(showSortDialog) { mutableStateOf(settings.showFieldSize) }
        var tempThumbnail by remember(showSortDialog) { mutableStateOf(settings.showFieldThumbnail) }

        val sortOptions = listOf(
            Triple("NAME", "Title", Icons.Default.Title),
            Triple("DURATION", "Duration", Icons.Default.Schedule),
            Triple("DATE", "Date", Icons.Default.CalendarToday),
            Triple("SIZE", "Size", Icons.Default.SwapHoriz),
            Triple("LOCATION", "Location", Icons.Default.LocationOn)
        )

        Dialog(
            onDismissRequest = { showSortDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 460.dp)
                    .padding(vertical = 16.dp)
                    .heightIn(max = maxDialogHeight)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Pinned Header
                    Text(
                        text = "Quick Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp)
                    )

                    // Responsive Scrollable Content Body (never overlaps header or footer on any device)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Media view mode: Folders | Videos
                        Text(
                            text = "Media view mode",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(VideoViewMode.FOLDERS to "Folders", VideoViewMode.ALL_VIDEOS to "Videos").forEach { (mode, label) ->
                                val selected = tempViewMode == mode
                                Surface(
                                    onClick = { tempViewMode = mode },
                                    shape = RoundedCornerShape(22.dp),
                                    color = if (selected) MaxGreen.copy(alpha = 0.16f) else Color.Transparent,
                                    border = BorderStroke(1.dp, if (selected) MaxGreen else MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Default.Check, null, tint = MaxGreen, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = label,
                                            color = if (selected) MaxGreen else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            fontSize = 14.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Sort Options: Title, Duration, Date, Size, Location
                        Text(
                            text = "Sort",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            sortOptions.forEach { (key, label, icon) ->
                                val selected = tempField == key
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { tempField = key }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(if (selected) MaxGreen else MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            tint = if (selected) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        color = if (selected) MaxGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Ascending / Descending pills
                        val (ascLabel, descLabel) = when (tempField) {
                            "NAME", "LOCATION" -> "↑ A-Z" to "↓ Z-A"
                            "DURATION" -> "↑ Shortest" to "↓ Longest"
                            "SIZE" -> "↑ Smallest" to "↓ Largest"
                            else -> "↑ Oldest" to "↓ Newest"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(true to ascLabel, false to descLabel).forEach { (asc, label) ->
                                val selected = tempAsc == asc
                                Surface(
                                    onClick = { tempAsc = asc },
                                    shape = RoundedCornerShape(22.dp),
                                    color = if (selected) MaxGreen.copy(alpha = 0.16f) else Color.Transparent,
                                    border = BorderStroke(1.dp, if (selected) MaxGreen else MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) MaxGreen else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            fontSize = 14.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Responsive FlowRow for Fields (wraps gracefully across all screen widths & font sizes)
                        Text(
                            text = "Fields",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickFieldChip("Duration", tempDuration, { tempDuration = !tempDuration })
                            QuickFieldChip("Folder duration", tempFolderDuration, { tempFolderDuration = !tempFolderDuration })
                            QuickFieldChip("Extension", tempExtension, { tempExtension = !tempExtension })
                            QuickFieldChip("Path", tempPath, { tempPath = !tempPath })
                            QuickFieldChip("Played progress", tempProgress, { tempProgress = !tempProgress })
                            QuickFieldChip("Resolution", tempResolution, { tempResolution = !tempResolution })
                            QuickFieldChip("Size", tempSize, { tempSize = !tempSize })
                            QuickFieldChip("Thumbnail", tempThumbnail, { tempThumbnail = !tempThumbnail })
                        }
                    }

                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

                    // Pinned Cancel / Done footer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showSortDialog = false }) {
                            Text("Cancel", color = MaxGreen)
                        }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = {
                            val persistedMode = if (tempViewMode == VideoViewMode.ALL_VIDEOS) "VIDEOS" else "FOLDERS"
                            onUpdateSettings(
                                settings.copy(
                                    homeMediaViewMode = persistedMode,
                                    sortByField = tempField,
                                    sortAscending = tempAsc,
                                    showFieldDuration = tempDuration,
                                    showFieldFolderDuration = tempFolderDuration,
                                    showFieldExtension = tempExtension,
                                    showFieldPath = tempPath,
                                    showFieldProgress = tempProgress,
                                    showFieldResolution = tempResolution,
                                    showFieldSize = tempSize,
                                    showFieldThumbnail = tempThumbnail
                                )
                            )
                            onNavStateChange(
                                navState.copy(
                                    selectedTab = 0,
                                    videoViewMode = tempViewMode,
                                    selectedFolder = null,
                                    selectedDirectory = null
                                )
                            )
                            showSortDialog = false
                        }) {
                            Text("Done", color = MaxGreen, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

}

@Composable
private fun SearchScreen(
    activeTab: Int,
    query: String,
    onQueryChange: (String) -> Unit,
    videos: List<VideoItem>,
    audios: List<AudioItem>,
    playlists: List<UserPlaylist>,
    positions: Map<String, Long>,
    savedDurations: Map<String, Long>,
    showPlayedProgress: Boolean,
    onClose: () -> Unit,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit,
    onOpenAudio: (AudioItem) -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onAddToPlaylist: (String) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    BackHandler {
        onClose()
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val placeholderText = when (activeTab) {
        1 -> "Search Music"
        2 -> "Search Playlist"
        else -> "Search Video"
    }

    val trimmed = query.trim()

    val matchingVideos = remember(trimmed, videos) {
        if (trimmed.isEmpty()) emptyList()
        else videos.filter {
            it.title.contains(trimmed, ignoreCase = true) ||
                it.folderName.contains(trimmed, ignoreCase = true)
        }
    }

    val matchingAudios = remember(trimmed, audios) {
        if (trimmed.isEmpty()) emptyList()
        else audios.filter {
            it.title.contains(trimmed, ignoreCase = true) ||
                it.artist.contains(trimmed, ignoreCase = true) ||
                it.album.contains(trimmed, ignoreCase = true)
        }
    }

    val matchingPlaylists = remember(trimmed, playlists) {
        if (trimmed.isEmpty()) emptyList()
        else playlists.filter { it.name.contains(trimmed, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Sleek borderless top search bar matching reference UI
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(58.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholderText,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 18.sp
                        ),
                        cursorBrush = SolidColor(MaxGreen),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }

                IconButton(
                    onClick = {
                        if (query.isNotEmpty()) onQueryChange("") else onClose()
                    }
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )

        // Clean empty canvas before typing, instant results while typing
        if (trimmed.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize())
        } else {
            when (activeTab) {
                1 -> {
                    if (matchingAudios.isEmpty()) {
                        SearchEmptyState("No songs matching \"$trimmed\"")
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(matchingAudios, key = { it.uri.toString() }) { track ->
                                ListItem(
                                    headlineContent = { Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    supportingContent = { Text("${track.artist} • ${MediaRepository.formatDuration(track.durationMs)}") },
                                    leadingContent = { Icon(Icons.Default.MusicNote, null, tint = MaxGreen) },
                                    trailingContent = {
                                        IconButton(onClick = { onAddToPlaylist(track.uri.toString()) }) {
                                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Add to playlist")
                                        }
                                    },
                                    modifier = Modifier.clickable { onOpenAudio(track) }
                                )
                            }
                        }
                    }
                }
                2 -> {
                    if (matchingPlaylists.isEmpty()) {
                        SearchEmptyState("No playlists matching \"$trimmed\"")
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(matchingPlaylists, key = { it.id }) { pl ->
                                ListItem(
                                    headlineContent = { Text(pl.name) },
                                    supportingContent = { Text("${pl.itemUris.size} item(s)") },
                                    leadingContent = {
                                        Icon(
                                            if (pl.id == "favorites") Icons.Default.Favorite else Icons.AutoMirrored.Filled.QueueMusic,
                                            null,
                                            tint = MaxGreen
                                        )
                                    },
                                    modifier = Modifier.clickable { onSelectPlaylist(pl.id) }
                                )
                            }
                        }
                    }
                }
                else -> {
                    if (matchingVideos.isEmpty()) {
                        SearchEmptyState("No videos matching \"$trimmed\"")
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(matchingVideos, key = { it.uri.toString() }) { video ->
                                val uriStr = video.uri.toString()
                                val watchedMs = if (showPlayedProgress) positions[uriStr] ?: 0L else 0L
                                val effectiveDur = if (video.durationMs > 0L) video.durationMs else savedDurations[uriStr] ?: 0L
                                val progress = if (effectiveDur > 0L && watchedMs > 0L) {
                                    (watchedMs.toFloat() / effectiveDur.toFloat()).coerceIn(0f, 1f)
                                } else 0f

                                Column(modifier = Modifier.clickable { onOpenVideo(video, matchingVideos) }) {
                                    ListItem(
                                        headlineContent = { Text(video.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        supportingContent = {
                                            Text("${video.folderName} • ${MediaRepository.formatDuration(video.durationMs)} • ${MediaRepository.formatSize(video.sizeBytes)}")
                                        },
                                        leadingContent = {
                                            VideoThumbnail(
                                                uri = video.uri,
                                                durationMs = effectiveDur,
                                                progress = progress,
                                                modifier = Modifier.width(88.dp),
                                                thumbnailHeight = 50.dp
                                            )
                                        },
                                        trailingContent = {
                                            IconButton(onClick = { onAddToPlaylist(uriStr) }) {
                                                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Add to playlist")
                                            }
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
private fun SearchEmptyState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.SearchOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(48.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoTab(
    modifier: Modifier,
    libraryVideos: List<VideoItem>,
    privateVideos: List<VideoItem>,
    positions: Map<String, Long>,
    savedDurations: Map<String, Long>,
    firstSeenMap: Map<String, Long>,
    playedUris: Set<String>,
    settings: AppSettings,
    showHistory: Boolean,
    viewMode: VideoViewMode,
    selectedFolder: String?,
    selectedDirectory: String?,
    selectionMode: Boolean,
    selectedUris: Set<String>,
    selectedFolders: Set<String>,
    onToggleSelect: (String) -> Unit,
    onToggleSelectFolder: (String) -> Unit,
    onSelectFolder: (String) -> Unit,
    onSelectDirectory: (String) -> Unit,
    onChangeViewMode: (VideoViewMode) -> Unit,
    sortByField: String,
    sortAscending: Boolean,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit,
    onAddToPlaylist: (VideoItem) -> Unit,
    onUnhideFromPrivacy: (VideoItem) -> Unit
) {
    val groupedByFolder = remember(libraryVideos, sortByField, sortAscending) {
        val grouped = libraryVideos.groupBy { it.folderName }
        val sortedEntries = when (sortByField) {
            "SIZE" -> if (sortAscending) {
                grouped.entries.sortedBy { e -> e.value.sumOf { it.sizeBytes } }
            } else {
                grouped.entries.sortedByDescending { e -> e.value.sumOf { it.sizeBytes } }
            }
            else -> if (sortAscending) {
                grouped.entries.sortedBy { it.key.lowercase() }
            } else {
                grouped.entries.sortedByDescending { it.key.lowercase() }
            }
        }
        linkedMapOf<String, List<VideoItem>>().apply {
            sortedEntries.forEach { put(it.key, it.value) }
        }
    }
    val groupedByDir = remember(libraryVideos) { libraryVideos.groupBy { it.relativePath } }
    val recentVideos = remember(libraryVideos) { libraryVideos.sortedByDescending { it.dateAddedSec }.take(15) }

    when {
        viewMode == VideoViewMode.DIRECTORIES && selectedDirectory == null -> {
            LazyColumn(modifier = modifier.fillMaxSize()) {
                item {
                    Text(
                        "${groupedByDir.size} DIRECTORIES",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                items(groupedByDir.entries.toList()) { (dirPath, list) ->
                    ListItem(
                        headlineContent = { Text(dirPath, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text("${list.size} video(s)") },
                        leadingContent = { Icon(Icons.Default.FolderOpen, null, tint = MaxGreen) },
                        modifier = Modifier.clickable { onSelectDirectory(dirPath) }
                    )
                }
            }
        }

        selectedFolder != null || selectedDirectory != null || viewMode != VideoViewMode.FOLDERS -> {
            val list = when {
                selectedFolder != null -> groupedByFolder[selectedFolder].orEmpty()
                selectedDirectory != null -> groupedByDir[selectedDirectory].orEmpty()
                viewMode == VideoViewMode.ALL_VIDEOS -> libraryVideos
                viewMode == VideoViewMode.RECENT -> recentVideos
                viewMode == VideoViewMode.PRIVACY -> privateVideos
                else -> emptyList()
            }

            if (list.isEmpty()) {
                Box(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (viewMode == VideoViewMode.PRIVACY) {
                            "No private videos yet. Long-press any video to lock it."
                        } else {
                            "No videos found."
                        }
                    )
                }
            } else {
                val totalBytes = remember(list) { list.sumOf { it.sizeBytes } }
                val nowMs = System.currentTimeMillis()
                val fortyEightHoursMs = 48L * 60L * 60L * 1000L

                LazyColumn(modifier = modifier.fillMaxSize()) {
                    item {
                        Text(
                            text = "${list.size} VIDEOS   ${MediaRepository.formatSize(totalBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                    items(list, key = { it.uri.toString() }) { video ->
                        val uriStr = video.uri.toString()
                        val isSelected = uriStr in selectedUris
                        val watchedMs = if (settings.showFieldProgress) positions[uriStr] ?: 0L else 0L
                        val effectiveDur = if (video.durationMs > 0L) video.durationMs else savedDurations[uriStr] ?: 0L
                        val progress = if (effectiveDur > 0L && watchedMs > 0L) {
                            (watchedMs.toFloat() / effectiveDur.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val firstSeen = firstSeenMap[uriStr] ?: nowMs
                        val isNew = (uriStr !in playedUris) && ((nowMs - firstSeen) < fortyEightHoursMs)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                                    else Color.Transparent
                                )
                                .then(
                                    if (isSelected) Modifier.border(1.dp, MaxGreen.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                                    else Modifier
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (selectionMode) onToggleSelect(uriStr)
                                        else onOpenVideo(video, list)
                                    },
                                    onLongClick = { onToggleSelect(uriStr) }
                                )
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (settings.showFieldThumbnail) {
                                    // Real video frame thumbnail with duration overlay & resume progress bar
                                    VideoThumbnail(
                                        uri = video.uri,
                                        durationMs = if (settings.showFieldDuration) effectiveDur else 0L,
                                        progress = if (settings.showFieldProgress) progress else 0f,
                                        modifier = Modifier.width(116.dp),
                                        thumbnailHeight = 66.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                }

                                val displayTitle = if (settings.showFieldExtension) {
                                    video.title
                                } else {
                                    video.title.substringBeforeLast('.').ifBlank { video.title }
                                }
                                val metaParts = buildList {
                                    if (!settings.showFieldThumbnail && settings.showFieldDuration && video.durationMs > 0L) {
                                        add(MediaRepository.formatDuration(video.durationMs))
                                    }
                                    if (settings.showFieldSize) {
                                        add(MediaRepository.formatSize(video.sizeBytes))
                                    }
                                    if (settings.showFieldResolution && video.height > 0) {
                                        add("${video.height}p")
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = displayTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    if (settings.showFieldPath && video.relativePath.isNotBlank()) {
                                        Text(
                                            text = video.relativePath,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (isNew || metaParts.isNotEmpty()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (isNew) {
                                                Surface(
                                                    color = Color(0xFFE53935),
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = "NEW",
                                                        color = Color.White,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            if (metaParts.isNotEmpty()) {
                                                Text(
                                                    text = metaParts.joinToString(" • "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.width(8.dp))

                                if (selectionMode) {
                                    // Selected state is shown via full-row rounded card highlight (no old checkbox)
                                } else if (viewMode == VideoViewMode.PRIVACY) {
                                    IconButton(onClick = { onUnhideFromPrivacy(video) }) {
                                        Icon(Icons.Default.LockOpen, contentDescription = "Unhide", tint = MaxGreen)
                                    }
                                } else {
                                    IconButton(onClick = { onAddToPlaylist(video) }) {
                                        Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Add to playlist")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        else -> {
            val nowMs = System.currentTimeMillis()
            val fortyEightHoursMs = 48L * 60L * 60L * 1000L

            LazyColumn(modifier = modifier.fillMaxSize()) {
                item {
                    Text(
                        text = "${groupedByFolder.size} FOLDERS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                if (showHistory && recentVideos.isNotEmpty()) {
                    item {
                        ListItem(
                            headlineContent = { Text("Recent") },
                            supportingContent = { Text("${recentVideos.size} recent videos", color = MaxGreen) },
                            leadingContent = { Icon(Icons.Default.Schedule, null, modifier = Modifier.size(36.dp)) },
                            modifier = Modifier.clickable {
                                if (!selectionMode) onChangeViewMode(VideoViewMode.RECENT)
                            }
                        )
                    }
                }

                items(groupedByFolder.entries.toList(), key = { it.key }) { (folder, folderVideos) ->
                    val isFolderSelected = folder in selectedFolders
                    val hasNewVideo = folderVideos.any { v ->
                        val u = v.uri.toString()
                        val firstSeen = firstSeenMap[u] ?: nowMs
                        (u !in playedUris) && ((nowMs - firstSeen) < fortyEightHoursMs)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isFolderSelected) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                                else Color.Transparent
                            )
                            .then(
                                if (isFolderSelected) Modifier.border(1.dp, MaxGreen.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                                else Modifier
                            )
                            .combinedClickable(
                                onClick = {
                                    if (selectionMode) onToggleSelectFolder(folder)
                                    else onSelectFolder(folder)
                                },
                                onLongClick = { onToggleSelectFolder(folder) }
                            )
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folder,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val folderMeta = buildList {
                                add("${folderVideos.size} video${if (folderVideos.size == 1) "" else "s"}")
                                if (settings.showFieldFolderDuration) {
                                    val totalDur = folderVideos.sumOf { it.durationMs }
                                    if (totalDur > 0L) add(MediaRepository.formatDuration(totalDur))
                                }
                                if (settings.showFieldSize) {
                                    add(MediaRepository.formatSize(folderVideos.sumOf { it.sizeBytes }))
                                }
                            }.joinToString(" • ")
                            Text(
                                text = folderMeta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (hasNewVideo) {
                            Surface(
                                color = Color(0xFFE53935),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = "NEW",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }

                    }
                }


            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MusicTab(
    modifier: Modifier,
    audios: List<AudioItem>,
    subTab: Int,
    selectedGroup: Pair<Int, String>?,
    playingAudioUri: String?,
    isAudioPlaying: Boolean,
    selectionMode: Boolean,
    selectedAudioUris: Set<String>,
    selectedMusicGroups: Set<String>,
    onSubTabChange: (Int) -> Unit,
    onSelectGroup: (Pair<Int, String>) -> Unit,
    onToggleSelectAudio: (String) -> Unit,
    onToggleSelectMusicGroup: (String) -> Unit,
    onOpenAudio: (AudioItem, List<AudioItem>) -> Unit,
    onAddAudioToPlaylist: (AudioItem) -> Unit
) {
    val tabs = listOf("SONGS", "FOLDERS", "ALBUMS", "ARTISTS")
    Column(modifier = modifier.fillMaxSize()) {
        if (selectedGroup == null) {
            TabRow(selectedTabIndex = subTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(selected = subTab == idx, onClick = { onSubTabChange(idx) }, text = { Text(title, maxLines = 1) })
                }
            }
        }

        if (audios.isEmpty()) {
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                Text("No song found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (selectedGroup != null || subTab == 0) {
            val activeSongs = remember(audios, selectedGroup) {
                if (selectedGroup == null) {
                    audios
                } else {
                    audios.filter { a ->
                        when (selectedGroup.first) {
                            1 -> a.folderName == selectedGroup.second
                            2 -> a.album == selectedGroup.second
                            else -> a.artist == selectedGroup.second
                        }
                    }
                }
            }
            val totalSize = remember(activeSongs) { activeSongs.sumOf { it.sizeBytes } }

            if (activeSongs.isEmpty()) {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                    Text("No songs in this list.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        val sizePart = if (totalSize > 0L) "   ${MediaRepository.formatSize(totalSize)}" else ""
                        Text(
                            text = "${activeSongs.size} SONGS$sizePart",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                    items(activeSongs, key = { it.uri.toString() }) { track ->
                        val uriStr = track.uri.toString()
                        val isSelected = uriStr in selectedAudioUris
                        val isNowPlaying = uriStr == playingAudioUri

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        isSelected -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                                        isNowPlaying -> MaxGreen.copy(alpha = 0.10f)
                                        else -> Color.Transparent
                                    }
                                )
                                .then(
                                    if (isSelected) Modifier.border(1.dp, MaxGreen.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                                    else Modifier
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (selectionMode) onToggleSelectAudio(uriStr)
                                        else onOpenAudio(track, activeSongs)
                                    },
                                    onLongClick = { onToggleSelectAudio(uriStr) }
                                )
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isNowPlaying) MaxGreen.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isNowPlaying && isAudioPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = MaxGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isNowPlaying) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isNowPlaying) MaxGreen else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val durPart = if (track.durationMs > 0L) " • ${MediaRepository.formatDuration(track.durationMs)}" else ""
                                Text(
                                    text = "${track.artist}$durPart",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!selectionMode) {
                                IconButton(onClick = { onAddAudioToPlaylist(track) }) {
                                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Add to playlist")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val grouped = remember(audios, subTab) {
                when (subTab) {
                    1 -> audios.groupBy { it.folderName }
                    2 -> audios.groupBy { it.album }
                    else -> audios.groupBy { it.artist }
                }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
            }
            val groupIcon = when (subTab) {
                1 -> Icons.Default.Folder
                2 -> Icons.Default.Album
                else -> Icons.Default.Person
            }

            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    val label = when (subTab) {
                        1 -> "FOLDERS"
                        2 -> "ALBUMS"
                        else -> "ARTISTS"
                    }
                    Text(
                        text = "${grouped.size} $label",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
                items(grouped.entries.toList(), key = { it.key }) { (groupName, list) ->
                    val isSelected = groupName in selectedMusicGroups
                    val totalDur = list.sumOf { it.durationMs }
                    val durText = if (totalDur > 0L) " • ${MediaRepository.formatDuration(totalDur)}" else ""

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                                else Color.Transparent
                            )
                            .then(
                                if (isSelected) Modifier.border(1.dp, MaxGreen.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                                else Modifier
                            )
                            .combinedClickable(
                                onClick = {
                                    if (selectionMode) onToggleSelectMusicGroup(groupName)
                                    else onSelectGroup(Pair(subTab, groupName))
                                },
                                onLongClick = { onToggleSelectMusicGroup(groupName) }
                            )
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = groupIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = groupName,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${list.size} song${if (list.size == 1) "" else "s"}$durText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
    audios: List<AudioItem>,
    onSelectPlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit,
    onOpenAudio: (AudioItem, List<AudioItem>) -> Unit
) {
    val activePlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }
    if (activePlaylist != null) {
        val videoMap = remember(videos) { videos.associateBy { it.uri.toString() } }
        val audioMap = remember(audios) { audios.associateBy { it.uri.toString() } }
        val playlistVideos = activePlaylist.itemUris.mapNotNull { videoMap[it] }
        val playlistAudios = activePlaylist.itemUris.mapNotNull { audioMap[it] }

        if (playlistVideos.isEmpty() && playlistAudios.isEmpty()) {
            Box(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), contentAlignment = Alignment.Center) {
                Text("No items in ${activePlaylist.name} yet. Tap the playlist icon on any video or song to add it.")
            }
        } else {
            LazyColumn(modifier.fillMaxSize()) {
                items(playlistVideos, key = { "v_${it.uri}" }) { video ->
                    ListItem(
                        headlineContent = { Text(video.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text("Video • ${MediaRepository.formatDuration(video.durationMs)}") },
                        leadingContent = { Icon(Icons.Default.PlayCircleOutline, null, tint = MaxGreen) },
                        modifier = Modifier.clickable { onOpenVideo(video, playlistVideos) }
                    )
                }
                items(playlistAudios, key = { "a_${it.uri}" }) { track ->
                    ListItem(
                        headlineContent = { Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text("Music • ${track.artist}") },
                        leadingContent = { Icon(Icons.Default.MusicNote, null, tint = MaxGreen) },
                        modifier = Modifier.clickable { onOpenAudio(track, playlistAudios) }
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
                            if (pl.id == "favorites") Icons.Default.Favorite else Icons.AutoMirrored.Filled.QueueMusic,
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


private object ThumbnailCache {
    private val cache = LruCache<String, Bitmap>(160)
    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bitmap: Bitmap) { cache.put(key, bitmap) }
    fun clear() { cache.evictAll() }
}

@OptIn(ExperimentalCoroutinesApi::class)
private val ThumbnailDispatcher = Dispatchers.IO.limitedParallelism(3)

@Composable
private fun VideoThumbnail(
    uri: Uri,
    durationMs: Long,
    progress: Float,
    modifier: Modifier = Modifier,
    thumbnailHeight: androidx.compose.ui.unit.Dp = 66.dp
) {
    val context = LocalContext.current
    val key = uri.toString()
    var bitmap by remember(key) { mutableStateOf(ThumbnailCache.get(key)) }

    LaunchedEffect(key, durationMs) {
        val cached = ThumbnailCache.get(key)
        if (cached != null) {
            bitmap = cached
        } else {
            val loaded = withContext(ThumbnailDispatcher) {
                loadVideoFrame(context, uri, durationMs)
            }
            if (loaded != null) {
                ThumbnailCache.put(key, loaded)
                bitmap = loaded
            }
        }
    }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(thumbnailHeight)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1E1E1E))
        ) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Movie,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier
                        .size(28.dp)
                        .align(Alignment.Center)
                )
            }

            if (durationMs > 0L) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = MediaRepository.formatDuration(durationMs),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Played progress bar placed cleanly directly underneath the thumbnail
        if (progress > 0f) {
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaxGreen)
                )
            }
        }
    }
}

/**
 * Checks whether a decoded video frame is pitch-black or a blank fade-in frame
 * by sampling pixels across the central 80% region (ignoring letterbox bars).
 */
private fun isMostlyBlackFrame(bitmap: Bitmap): Boolean {
    val w = bitmap.width
    val h = bitmap.height
    if (w < 8 || h < 8) return true

    val startX = (w * 0.1f).toInt()
    val endX = (w * 0.9f).toInt().coerceAtLeast(startX + 1)
    val startY = (h * 0.1f).toInt()
    val endY = (h * 0.9f).toInt().coerceAtLeast(startY + 1)

    val cols = 10
    val rows = 8
    val stepX = ((endX - startX) / cols).coerceAtLeast(1)
    val stepY = ((endY - startY) / rows).coerceAtLeast(1)

    var totalSamples = 0
    var brightPixels = 0
    var lumaSum = 0.0

    var y = startY
    while (y < endY) {
        var x = startX
        while (x < endX) {
            val px = bitmap.getPixel(x, y)
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            val luma = 0.299 * r + 0.587 * g + 0.114 * b
            lumaSum += luma
            if (luma > 28.0) brightPixels++
            totalSamples++
            x += stepX
        }
        y += stepY
    }

    if (totalSamples == 0) return true
    val avgLuma = lumaSum / totalSamples
    val brightRatio = brightPixels.toDouble() / totalSamples
    return avgLuma < 18.0 || brightRatio < 0.12
}

private fun scaleThumbnailBitmap(src: Bitmap, maxWidth: Int = 320): Bitmap {
    if (src.width <= maxWidth || src.width <= 0 || src.height <= 0) return src
    val targetH = ((src.height.toFloat() / src.width.toFloat()) * maxWidth).toInt().coerceAtLeast(1)
    return runCatching {
        val scaled = Bitmap.createScaledBitmap(src, maxWidth, targetH, true)
        if (scaled !== src) src.recycle()
        scaled
    }.getOrDefault(src)
}

private fun loadVideoFrame(context: Context, uri: Uri, durationMs: Long): Bitmap? {
    var fallbackDarkFrame: Bitmap? = null

    // 1. Probe smart mid-video keyframes via MediaMetadataRetriever so black intros/logos are skipped
    val retriever = MediaMetadataRetriever()
    try {
        if (uri.scheme == "file" && uri.path != null) {
            retriever.setDataSource(uri.path)
        } else {
            retriever.setDataSource(context, uri)
        }

        val effectiveDurationMs = if (durationMs > 0L) {
            durationMs
        } else {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        }

        val candidateUsList = when {
            effectiveDurationMs >= 120_000L -> listOf(
                (effectiveDurationMs * 120L), // 12%
                (effectiveDurationMs * 250L), // 25%
                (effectiveDurationMs * 450L), // 45%
                (effectiveDurationMs * 650L)  // 65%
            )
            effectiveDurationMs >= 10_000L -> listOf(
                (effectiveDurationMs * 200L), // 20%
                (effectiveDurationMs * 450L), // 45%
                (effectiveDurationMs * 700L)  // 70%
            )
            effectiveDurationMs > 0L -> listOf(
                (effectiveDurationMs * 350L),
                (effectiveDurationMs * 600L)
            )
            else -> listOf(15_000_000L, 45_000_000L, 120_000_000L, 3_000_000L)
        }

        for (timeUs in candidateUsList) {
            val rawFrame = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        320,
                        180
                    )
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?.let { scaleThumbnailBitmap(it, 320) }
                }
            }.getOrNull() ?: continue

            if (!isMostlyBlackFrame(rawFrame)) {
                fallbackDarkFrame?.recycle()
                return rawFrame
            } else if (fallbackDarkFrame == null) {
                fallbackDarkFrame = rawFrame
            } else {
                rawFrame.recycle()
            }
        }
    } catch (_: Throwable) {
        // Fall through to OS thumbnail fallback below
    } finally {
        runCatching { retriever.release() }
    }

    // 2. Fallback to Android OS MediaStore thumbnail if retriever failed or returned only dark frames
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.scheme == "content") {
        val osThumb = runCatching {
            context.contentResolver.loadThumbnail(uri, Size(320, 180), null)
        }.getOrNull()
        if (osThumb != null && !isMostlyBlackFrame(osThumb)) {
            fallbackDarkFrame?.recycle()
            return osThumb
        }
        if (fallbackDarkFrame == null && osThumb != null) {
            return osThumb
        }
    }

    return fallbackDarkFrame
}


@Composable
private fun PropertyRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaxGreen
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}


@Composable
private fun QuickFieldChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaxGreen.copy(alpha = 0.16f) else Color.Transparent,
        border = BorderStroke(1.dp, if (selected) MaxGreen else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) MaxGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                fontSize = 13.sp,
                color = if (selected) MaxGreen else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}


@Composable
private fun FloatingDockTabButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(56.dp)
            .height(42.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (selected) MaxGreen.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) MaxGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun FloatingDockActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaxGreen.copy(alpha = 0.18f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaxGreen.copy(alpha = 0.42f)),
        shadowElevation = 4.dp,
        modifier = Modifier.size(52.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaxGreen,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
