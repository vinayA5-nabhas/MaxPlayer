package com.maxplayer.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.maxplayer.app.data.*
import com.maxplayer.app.ui.screens.HomeScreen
import com.maxplayer.app.ui.screens.PlayerScreen
import com.maxplayer.app.ui.screens.SettingsScreen
import com.maxplayer.app.ui.theme.MaxPlayerTheme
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

    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefsManager = PreferencesManager(applicationContext)
        val externalUri: Uri? = intent?.data

        setContent {
            var settings by remember { mutableStateOf(prefsManager.loadSettings()) }
            var playlists by remember { mutableStateOf(prefsManager.loadPlaylists()) }
            var positions by remember { mutableStateOf(prefsManager.getAllPositions()) }
            var showSettings by remember { mutableStateOf(false) }

            autoPipEnabled = settings.autoPip

            MaxPlayerTheme(themeMode = settings.themeMode) {
                val scope = rememberCoroutineScope()
                val permissions = remember {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO)
                    } else {
                        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                    }
                }

                var hasPermission by remember {
                    mutableStateOf(
                        permissions.all {
                            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
                        }
                    )
                }

                var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
                var audios by remember { mutableStateOf<List<AudioItem>>(emptyList()) }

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

                fun scanMedia() {
                    scope.launch {
                        videos = MediaRepository.loadVideos(this@MainActivity)
                        audios = MediaRepository.loadAudio(this@MainActivity)
                        positions = prefsManager.getAllPositions()
                    }
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { result ->
                    hasPermission = result.values.any { it }
                    if (hasPermission) scanMedia()
                }

                LaunchedEffect(hasPermission) {
                    if (hasPermission) scanMedia()
                }

                val currentQueue = activeQueue
                isVideoActive = currentQueue != null

                when {
                    currentQueue != null -> {
                        val firstUri = currentQueue.first.getOrNull(currentQueue.second)?.first?.toString().orEmpty()
                        PlayerScreen(
                            queue = currentQueue.first,
                            initialIndex = currentQueue.second,
                            settings = settings,
                            savedResumeMs = prefsManager.getPlaybackPosition(firstUri),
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
                            onRescanMedia = { scanMedia() },
                            onBack = { showSettings = false }
                        )
                    }
                    else -> {
                        HomeScreen(
                            videos = videos,
                            audios = audios,
                            playlists = playlists,
                            positions = positions,
                            settings = settings,
                            hasPermission = hasPermission,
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
                            onRequestPermission = { permissionLauncher.launch(permissions) },
                            onRefresh = { scanMedia() },
                            onOpenVideo = { video, list ->
                                musicPlayer.pause()
                                val queuePairs = list.map { Pair(it.uri, it.title) }
                                val idx = list.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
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
                            }
                        )
                    }
                }
            }
        }
    }
}
