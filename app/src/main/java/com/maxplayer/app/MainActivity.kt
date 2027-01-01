package com.maxplayer.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.maxplayer.app.data.*
import com.maxplayer.app.ui.screens.HomeScreen
import com.maxplayer.app.ui.screens.PlayerScreen
import com.maxplayer.app.ui.screens.SettingsScreen
import com.maxplayer.app.ui.screens.SplashScreen
import com.maxplayer.app.ui.theme.MaxPlayerTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val pipState = mutableStateOf(false)
    private var isVideoActive = false
    private var autoPipEnabled = true
    private var backgroundPlayEnabled = false

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipState.value = isInPictureInPictureMode
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isVideoActive && autoPipEnabled && !backgroundPlayEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                enterPictureInPictureMode(
                    PictureInPictureParams.Builder()
                        .setAspectRatio(Rational(16, 9))
                        .build()
                )
            }
        }
    }

    private fun hasStorageAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun openAllFilesAccessSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appSpecificIntent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:$packageName")
            )
            runCatching {
                startActivity(appSpecificIntent)
            }.onFailure {
                // Fallback for OEMs that don't handle the package-scoped intent
                runCatching {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefsManager = PreferencesManager(applicationContext)
        val externalUri: Uri? = intent?.data

        setContent {
            var settings by remember { mutableStateOf(prefsManager.loadSettings()) }
            var playlists by remember { mutableStateOf(prefsManager.loadPlaylists()) }
            var positions by remember { mutableStateOf(prefsManager.getAllPositions()) }
            var firstSeenMap by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
            var playedUris by remember { mutableStateOf(prefsManager.getPlayedUris()) }
            var homeNavState by remember { mutableStateOf(HomeNavState()) }
            var showSettings by remember { mutableStateOf(false) }

            autoPipEnabled = settings.autoPip

            MaxPlayerTheme(themeMode = settings.themeMode) {
                val scope = rememberCoroutineScope()
                val lifecycleOwner = LocalLifecycleOwner.current

                var hasPermission by remember { mutableStateOf(hasStorageAccess()) }
                var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
                var audios by remember { mutableStateOf<List<AudioItem>>(emptyList()) }
                var isRefreshing by remember { mutableStateOf(false) }
                var isBackgroundScanning by remember { mutableStateOf(false) }
                var showSplash by remember { mutableStateOf(externalUri == null) }
                var activeScanJob by remember { mutableStateOf<Job?>(null) }

                var activeQueue by remember {
                    mutableStateOf<Pair<List<Pair<Uri, String>>, Int>?>(
                        externalUri?.let { Pair(listOf(Pair(it, it.lastPathSegment ?: "Video")), 0) }
                    )
                }

                val musicPlayer = remember { ExoPlayer.Builder(applicationContext).build() }
                var playingAudio by remember { mutableStateOf<AudioItem?>(null) }
                var isAudioPlaying by remember { mutableStateOf(false) }

                DisposableEffect(musicPlayer) {
                    val listener = object : Player.Listener {
                        override fun onIsPlayingChanged(playing: Boolean) {
                            isAudioPlaying = playing
                        }
                    }
                    musicPlayer.addListener(listener)
                    onDispose {
                        musicPlayer.removeListener(listener)
                        musicPlayer.release()
                    }
                }

                // Non-blocking background deep media scan (cancels any stale overlapping scan)
                fun scanMediaInBackground(showPullSpinner: Boolean = false) {
                    activeScanJob?.cancel()
                    activeScanJob = scope.launch {
                        val startTime = System.currentTimeMillis()
                        if (showPullSpinner) isRefreshing = true
                        isBackgroundScanning = true
                        try {
                            val videosDeferred = async { MediaRepository.loadVideos(this@MainActivity) }
                            val audiosDeferred = async { MediaRepository.loadAudio(this@MainActivity) }
                            val scannedVideos = videosDeferred.await()
                            val scannedAudios = audiosDeferred.await()

                            videos = scannedVideos
                            audios = scannedAudios
                            positions = prefsManager.getAllPositions()
                            firstSeenMap = prefsManager.recordAndGetFirstSeenMap(scannedVideos.map { it.uri.toString() })
                            playedUris = prefsManager.getPlayedUris()

                            // Persist cache silently so next startup is instant
                            MediaRepository.saveCachedLibrary(this@MainActivity, scannedVideos, scannedAudios)
                        } finally {
                            if (showPullSpinner) {
                                val elapsed = System.currentTimeMillis() - startTime
                                if (elapsed < 350L) delay(350L - elapsed)
                                isRefreshing = false
                            }
                            isBackgroundScanning = false
                        }
                    }
                }

                // Initial splash sequence: load cached / fast index during splash animation, then kick off background deep scan
                LaunchedEffect(Unit) {
                    if (showSplash) {
                        val splashStart = System.currentTimeMillis()
                        if (hasPermission) {
                            val cached = MediaRepository.loadCachedLibrary(this@MainActivity)
                            if (cached != null && (cached.first.isNotEmpty() || cached.second.isNotEmpty())) {
                                videos = cached.first
                                audios = cached.second
                                firstSeenMap = prefsManager.recordAndGetFirstSeenMap(cached.first.map { it.uri.toString() })
                            } else {
                                val fastVideos = MediaRepository.loadVideosFast(this@MainActivity)
                                if (fastVideos.isNotEmpty()) {
                                    videos = fastVideos
                                    firstSeenMap = prefsManager.recordAndGetFirstSeenMap(fastVideos.map { it.uri.toString() })
                                }
                            }
                            // Start full deep storage scan quietly in the background
                            scanMediaInBackground(showPullSpinner = false)
                        }
                        val elapsed = System.currentTimeMillis() - splashStart
                        val minSplashMs = 850L
                        if (elapsed < minSplashMs) delay(minSplashMs - elapsed)
                        showSplash = false
                    } else if (hasPermission) {
                        scanMediaInBackground(showPullSpinner = false)
                    }
                }

                val legacyPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasPermission = granted
                    if (granted) scanMediaInBackground(showPullSpinner = false)
                }

                fun requestStorageAccess() {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        openAllFilesAccessSettings()
                    } else {
                        legacyPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                    }
                }

                // Silently refresh in background when returning from Settings or another app
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            val grantedNow = hasStorageAccess()
                            hasPermission = grantedNow
                            if (grantedNow && !showSplash) {
                                scanMediaInBackground(showPullSpinner = false)
                            }
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                val currentQueue = activeQueue
                isVideoActive = currentQueue != null

                when {
                    showSplash && currentQueue == null -> {
                        SplashScreen()
                    }
                    currentQueue != null -> {
                        PlayerScreen(
                            queue = currentQueue.first,
                            initialIndex = currentQueue.second,
                            settings = settings,
                            getSavedPosition = { uriStr -> prefsManager.getPlaybackPosition(uriStr) },
                            onVideoPlayed = { uriStr ->
                                prefsManager.markVideoPlayed(uriStr)
                                playedUris = prefsManager.getPlayedUris()
                            },
                            isInPipMode = pipState.value,
                            onSavePosition = { uriStr, pos, dur ->
                                prefsManager.savePlaybackPosition(uriStr, pos, dur)
                                positions = prefsManager.getAllPositions()
                            },
                            onUpdateSettings = { updated ->
                                settings = updated
                                prefsManager.saveSettings(updated)
                            },
                            onBackgroundPlayChanged = { enabled ->
                                backgroundPlayEnabled = enabled
                            },
                            onClose = {
                                activeQueue = null
                                positions = prefsManager.getAllPositions()
                            }
                        )
                    }
                    showSettings -> {
                        SettingsScreen(
                            settings = settings,
                            allFolders = videos.map { it.folderName }.distinct().sorted(),
                            onUpdateSettings = { updated ->
                                settings = updated
                                prefsManager.saveSettings(updated)
                            },
                            onRescanMedia = { scanMediaInBackground(showPullSpinner = false) },
                            onOpenAllFilesSettings = { openAllFilesAccessSettings() },
                            onBack = { showSettings = false }
                        )
                    }
                    else -> {
                        HomeScreen(
                            videos = videos,
                            audios = audios,
                            playlists = playlists,
                            positions = positions,
                            firstSeenMap = firstSeenMap,
                            playedUris = playedUris,
                            navState = homeNavState,
                            onNavStateChange = { homeNavState = it },
                            settings = settings,
                            hasPermission = hasPermission,
                            isRefreshing = isRefreshing,
                            isBackgroundScanning = isBackgroundScanning,
                            playingAudio = playingAudio,
                            isAudioPlaying = isAudioPlaying,
                            musicAudioSessionId = musicPlayer.audioSessionId,
                            onHashPin = { pin -> prefsManager.hashPin(pin) },
                            onUpdateSettings = { updated ->
                                settings = updated
                                prefsManager.saveSettings(updated)
                            },
                            onToggleAudioPlayPause = {
                                if (musicPlayer.isPlaying) musicPlayer.pause() else musicPlayer.play()
                            },
                            onCloseAudioPlayer = {
                                musicPlayer.stop()
                                playingAudio = null
                            },
                            onRequestPermission = { requestStorageAccess() },
                            onRefresh = { scanMediaInBackground(showPullSpinner = true) },
                            onOpenVideo = { video, list ->
                                musicPlayer.pause()
                                prefsManager.markVideoPlayed(video.uri.toString())
                                playedUris = prefsManager.getPlayedUris()
                                val queuePairs = list.map { Pair(it.uri, it.title) }
                                val idx = list.indexOfFirst { it.uri == video.uri }.coerceAtLeast(0)
                                activeQueue = Pair(queuePairs, idx)
                            },
                            onOpenAudio = { track ->
                                playingAudio = track
                                musicPlayer.setMediaItem(MediaItem.fromUri(track.uri))
                                musicPlayer.prepare()
                                musicPlayer.play()
                            },
                            onOpenNetworkStream = { url ->
                                musicPlayer.pause()
                                activeQueue = Pair(listOf(Pair(Uri.parse(url), url)), 0)
                            },
                            onOpenSettings = { showSettings = true },
                            onCreatePlaylist = { name ->
                                playlists = prefsManager.createPlaylist(name)
                            },
                            onTogglePlaylistItem = { plId, uriStr ->
                                playlists = prefsManager.toggleItemInPlaylist(plId, uriStr)
                            },
                            onAddItemsToPlaylist = { plId, uris ->
                                playlists = prefsManager.addItemsToPlaylist(plId, uris)
                            },
                            onDeletePlaylist = { plId ->
                                playlists = prefsManager.deletePlaylist(plId)
                            },
                            onExitApp = { finish() }
                        )
                    }
                }
            }
        }
    }
}
