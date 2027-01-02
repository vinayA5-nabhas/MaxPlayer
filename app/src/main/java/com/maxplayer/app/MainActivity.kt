package com.maxplayer.app

import android.Manifest
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.util.Rational
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.maxplayer.app.data.*
import com.maxplayer.app.player.AudioPlaybackService
import com.maxplayer.app.ui.screens.EqualizerPanel
import com.maxplayer.app.ui.screens.HomeScreen
import com.maxplayer.app.ui.screens.PlayerScreen
import com.maxplayer.app.ui.screens.SettingsScreen
import com.maxplayer.app.ui.screens.SplashScreen
import com.maxplayer.app.ui.components.loadAudioArtworkBytes
import com.maxplayer.app.ui.theme.MaxGreen
import com.maxplayer.app.ui.theme.MaxPlayerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_PIP_PLAY_PAUSE = "com.maxplayer.app.ACTION_PIP_PLAY_PAUSE"
        const val ACTION_PIP_REWIND = "com.maxplayer.app.ACTION_PIP_REWIND"
        const val ACTION_PIP_FORWARD = "com.maxplayer.app.ACTION_PIP_FORWARD"
        const val EXTRA_SHOW_UPDATE_DIALOG = "com.maxplayer.app.EXTRA_SHOW_UPDATE_DIALOG"
    }

    private val pipState = mutableStateOf(false)
    private val openUpdateSignal = mutableIntStateOf(0)
    private var isVideoActive = false
    private var isVideoPlaying = false
    private var autoPipEnabled = true
    private var backgroundPlayEnabled = false

    // Live command callbacks wired to the currently active PlayerScreen
    var onPipPlayPause: (() -> Unit)? = null
    var onPipRewind: (() -> Unit)? = null
    var onPipForward: (() -> Unit)? = null
    var onPipDismissed: (() -> Unit)? = null

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PIP_PLAY_PAUSE -> onPipPlayPause?.invoke()
                ACTION_PIP_REWIND -> onPipRewind?.invoke()
                ACTION_PIP_FORWARD -> onPipForward?.invoke()
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun buildPipParams(playing: Boolean, autoEnter: Boolean): PictureInPictureParams {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val rewindIntent = PendingIntent.getBroadcast(
            this,
            101,
            Intent(ACTION_PIP_REWIND).setPackage(packageName),
            flags
        )
        val playPauseIntent = PendingIntent.getBroadcast(
            this,
            102,
            Intent(ACTION_PIP_PLAY_PAUSE).setPackage(packageName),
            flags
        )
        val forwardIntent = PendingIntent.getBroadcast(
            this,
            103,
            Intent(ACTION_PIP_FORWARD).setPackage(packageName),
            flags
        )

        val rewindAction = RemoteAction(
            Icon.createWithResource(this, R.drawable.ic_pip_replay_10),
            "Rewind",
            "Rewind",
            rewindIntent
        )
        val playPauseAction = RemoteAction(
            Icon.createWithResource(this, if (playing) R.drawable.ic_pip_pause else R.drawable.ic_pip_play),
            if (playing) "Pause" else "Play",
            if (playing) "Pause" else "Play",
            playPauseIntent
        )
        val forwardAction = RemoteAction(
            Icon.createWithResource(this, R.drawable.ic_pip_forward_10),
            "Forward",
            "Forward",
            forwardIntent
        )

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .setActions(listOf(rewindAction, playPauseAction, forwardAction))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    fun updatePipParams(active: Boolean, playing: Boolean, autoEnter: Boolean) {
        isVideoActive = active
        isVideoPlaying = playing
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                setPictureInPictureParams(buildPipParams(playing = playing, autoEnter = active && autoEnter))
            }
        }
    }

    fun enterVideoPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                enterPictureInPictureMode(
                    buildPipParams(playing = isVideoPlaying, autoEnter = autoPipEnabled && !backgroundPlayEnabled)
                )
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipState.value = isInPictureInPictureMode
        // When user clicks 'X' or drags PiP down to close, lifecycle is CREATED (not STARTED/RESUMED) -> pause video!
        if (!isInPictureInPictureMode && lifecycle.currentState == Lifecycle.State.CREATED) {
            onPipDismissed?.invoke()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isVideoActive && autoPipEnabled && !backgroundPlayEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterVideoPipMode()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_SHOW_UPDATE_DIALOG, false)) {
            openUpdateSignal.intValue += 1
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipActionReceiver) }
        super.onDestroy()
    }

    private fun hasAllFilesAccess(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
    }

    private fun hasStandardMediaPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun hasStorageAccess(): Boolean {
        return hasAllFilesAccess() || hasStandardMediaPermissions()
    }

    private fun missingRuntimePermissions(): Array<String> {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.READ_MEDIA_VIDEO)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.READ_MEDIA_AUDIO)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        return needed.toTypedArray()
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
                runCatching {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            }
        }
    }

    private fun openAppNotificationSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
            startActivity(intent)
        }.onFailure {
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                )
            }
        }
    }

    private fun AudioItem.toMediaItem(artworkBytes: ByteArray? = null): MediaItem {
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
        if (artworkBytes != null && artworkBytes.isNotEmpty()) {
            metaBuilder.setArtworkData(artworkBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        } else if (albumId > 0L) {
            val artUri = ContentUris.withAppendedId(
                Uri.parse("content://media/external/audio/albumart"),
                albumId
            )
            metaBuilder.setArtworkUri(artUri)
        }
        return MediaItem.Builder()
            .setMediaId(uri.toString())
            .setUri(uri)
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_PLAY_PAUSE)
            addAction(ACTION_PIP_REWIND)
            addAction(ACTION_PIP_FORWARD)
        }
        ContextCompat.registerReceiver(this, pipActionReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        val prefsManager = PreferencesManager(applicationContext)
        val externalUri: Uri? = intent?.data
        val isExternalAudio = intent?.type?.startsWith("audio/") == true

        setContent {
            var settings by remember { mutableStateOf(prefsManager.loadSettings()) }
            var playlists by remember { mutableStateOf(prefsManager.loadPlaylists()) }
            var positions by remember { mutableStateOf(prefsManager.getAllPositions()) }
            var savedDurations by remember { mutableStateOf(prefsManager.getAllDurations()) }
            var firstSeenMap by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
            var playedUris by remember { mutableStateOf(prefsManager.getPlayedUris()) }
            var homeNavState by remember {
                mutableStateOf(
                    HomeNavState(
                        selectedTab = if (isExternalAudio) 1 else 0,
                        videoViewMode = if (settings.homeMediaViewMode == "VIDEOS") VideoViewMode.ALL_VIDEOS else VideoViewMode.FOLDERS
                    )
                )
            }
            var showSettings by remember { mutableStateOf(false) }
            var showFullEqualizer by remember { mutableStateOf(false) }
            var pendingOpenPrivacy by remember { mutableStateOf(false) }
            var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
            var showUpdateDialog by remember { mutableStateOf(false) }
            val launchedFromUpdateNotif = remember { intent?.getBooleanExtra(EXTRA_SHOW_UPDATE_DIALOG, false) == true }

            autoPipEnabled = settings.autoPip

            MaxPlayerTheme(themeMode = settings.themeMode) {
                val scope = rememberCoroutineScope()
                val lifecycleOwner = LocalLifecycleOwner.current

                var hasPermission by remember { mutableStateOf(hasStorageAccess()) }
                var hasRequestedInitialRuntimePerms by remember { mutableStateOf(false) }
                var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
                var audios by remember { mutableStateOf<List<AudioItem>>(emptyList()) }
                var isRefreshing by remember { mutableStateOf(false) }
                var isBackgroundScanning by remember { mutableStateOf(false) }
                var showSplash by remember { mutableStateOf(externalUri == null) }
                var activeScanJob by remember { mutableStateOf<Job?>(null) }

                var activeQueue by remember {
                    mutableStateOf<Pair<List<PlayerQueueItem>, Int>?>(
                        if (externalUri != null && !isExternalAudio) {
                            Pair(listOf(PlayerQueueItem(externalUri, externalUri.lastPathSegment ?: "Video", 0L)), 0)
                        } else null
                    )
                }

                // Media3 MediaController bound to AudioPlaybackService (background playback + MediaStyle notification)
                var musicController by remember { mutableStateOf<MediaController?>(null) }
                var pendingAudioQueue by remember {
                    mutableStateOf<Pair<List<AudioItem>, Int>?>(
                        if (externalUri != null && isExternalAudio) {
                            val extTrack = AudioItem(
                                id = -1L,
                                uri = externalUri,
                                title = externalUri.lastPathSegment?.substringBeforeLast('.') ?: "Audio",
                                artist = "Unknown Artist",
                                album = "External",
                                folderName = "External",
                                durationMs = 0L
                            )
                            Pair(listOf(extTrack), 0)
                        } else null
                    )
                }
                var playingAudio by remember { mutableStateOf<AudioItem?>(null) }
                var isAudioPlaying by remember { mutableStateOf(false) }
                var audioPositionMs by remember { mutableLongStateOf(0L) }
                var audioDurationMs by remember { mutableLongStateOf(0L) }
                var audioShuffleEnabled by remember { mutableStateOf(false) }
                var audioRepeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
                val latestAudios by rememberUpdatedState(audios)

                fun resolveAudioFromMediaItem(mediaItem: MediaItem?): AudioItem? {
                    if (mediaItem == null) return null
                    val idStr = mediaItem.mediaId.ifBlank { mediaItem.localConfiguration?.uri?.toString().orEmpty() }
                    latestAudios.firstOrNull { it.uri.toString() == idStr }?.let { return it }
                    val uri = mediaItem.localConfiguration?.uri ?: runCatching { Uri.parse(idStr) }.getOrNull() ?: return null
                    val meta = mediaItem.mediaMetadata
                    return AudioItem(
                        id = -1L,
                        uri = uri,
                        title = meta.title?.toString()?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment ?: "Audio",
                        artist = meta.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
                        album = meta.albumTitle?.toString()?.takeIf { it.isNotBlank() } ?: "Music",
                        folderName = "Music",
                        durationMs = 0L
                    )
                }

                fun startAudioQueueOnController(controller: MediaController, queue: List<AudioItem>, startIndex: Int) {
                    if (queue.isEmpty()) return
                    val safeIdx = startIndex.coerceIn(0, queue.lastIndex)
                    val targetTrack = queue[safeIdx]
                    playingAudio = targetTrack
                    audioPositionMs = 0L
                    audioDurationMs = targetTrack.durationMs
                    scope.launch {
                        val artBytes = withContext(Dispatchers.IO) {
                            loadAudioArtworkBytes(applicationContext, targetTrack.uri, targetTrack.albumId)
                        }
                        val items = queue.mapIndexed { idx, track ->
                            track.toMediaItem(artworkBytes = if (idx == safeIdx) artBytes else null)
                        }
                        controller.setMediaItems(items, safeIdx, 0L)
                        controller.prepare()
                        controller.play()
                        AudioPlaybackService.updateAudioEffects(settings)
                    }
                }

                DisposableEffect(Unit) {
                    val token = SessionToken(applicationContext, ComponentName(applicationContext, AudioPlaybackService::class.java))
                    val future = MediaController.Builder(applicationContext, token).buildAsync()
                    val listener = object : Player.Listener {
                        override fun onIsPlayingChanged(playing: Boolean) {
                            isAudioPlaying = playing
                        }

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            playingAudio = resolveAudioFromMediaItem(mediaItem)
                            audioPositionMs = musicController?.currentPosition?.coerceAtLeast(0L) ?: 0L
                            val dur = musicController?.duration?.coerceAtLeast(0L) ?: 0L
                            if (dur > 0L) audioDurationMs = dur
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            val ctrl = musicController ?: return
                            if (ctrl.mediaItemCount == 0) {
                                playingAudio = null
                                isAudioPlaying = false
                            } else {
                                val dur = ctrl.duration.coerceAtLeast(0L)
                                if (dur > 0L) audioDurationMs = dur
                            }
                        }

                        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                            audioShuffleEnabled = shuffleModeEnabled
                        }

                        override fun onRepeatModeChanged(repeatMode: Int) {
                            audioRepeatMode = repeatMode
                        }
                    }

                    future.addListener(
                        {
                            val ctrl = runCatching { future.get() }.getOrNull() ?: return@addListener
                            musicController = ctrl
                            ctrl.addListener(listener)
                            isAudioPlaying = ctrl.isPlaying
                            audioShuffleEnabled = ctrl.shuffleModeEnabled
                            audioRepeatMode = ctrl.repeatMode
                            if (ctrl.mediaItemCount > 0) {
                                playingAudio = resolveAudioFromMediaItem(ctrl.currentMediaItem)
                                audioPositionMs = ctrl.currentPosition.coerceAtLeast(0L)
                                audioDurationMs = ctrl.duration.coerceAtLeast(0L)
                            }
                            pendingAudioQueue?.let { (q, idx) ->
                                pendingAudioQueue = null
                                startAudioQueueOnController(ctrl, q, idx)
                            }
                        },
                        ContextCompat.getMainExecutor(applicationContext)
                    )

                    onDispose {
                        musicController?.removeListener(listener)
                        MediaController.releaseFuture(future)
                        musicController = null
                    }
                }

                // Poll audio playback progress smoothly for mini-player & Now Playing sheet
                LaunchedEffect(musicController, playingAudio, isAudioPlaying) {
                    while (playingAudio != null) {
                        val ctrl = musicController
                        if (ctrl != null) {
                            audioPositionMs = ctrl.currentPosition.coerceAtLeast(0L)
                            val dur = ctrl.duration.coerceAtLeast(0L)
                            if (dur > 0L) audioDurationMs = dur
                            else if ((playingAudio?.durationMs ?: 0L) > 0L) audioDurationMs = playingAudio!!.durationMs
                        }
                        delay(if (isAudioPlaying) 400L else 1000L)
                    }
                }

                // Keep AudioPlaybackService effects synced live whenever Equalizer / Volume Boost changes
                LaunchedEffect(
                    settings.eqEnabled,
                    settings.eqBandLevelsMb,
                    settings.eqReverbPreset,
                    settings.eqBassBoost,
                    settings.eqVirtualizer,
                    settings.volumeBoostEnabled,
                    playingAudio
                ) {
                    AudioPlaybackService.updateAudioEffects(settings)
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
                            savedDurations = prefsManager.getAllDurations()
                            firstSeenMap = prefsManager.recordAndGetFirstSeenMap(scannedVideos.map { it.uri.toString() })
                            playedUris = prefsManager.getPlayedUris()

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

                // Runtime permissions launcher (Photos & Videos, Music & Audio, Notifications)
                val runtimePermissionsLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    val grantedNow = hasStorageAccess()
                    hasPermission = grantedNow
                    if (grantedNow) {
                        scanMediaInBackground(showPullSpinner = false)
                    }
                }

                fun requestRuntimePermissions() {
                    val missing = missingRuntimePermissions()
                    if (missing.isNotEmpty()) {
                        runtimePermissionsLauncher.launch(missing)
                    } else {
                        openAppNotificationSettings()
                    }
                }

                // Prompt runtime Notifications + Photos & Videos + Music & Audio permissions cleanly after splash
                LaunchedEffect(showSplash) {
                    if (!showSplash && !hasRequestedInitialRuntimePerms) {
                        hasRequestedInitialRuntimePerms = true
                        val missing = missingRuntimePermissions()
                        if (missing.isNotEmpty()) {
                            runtimePermissionsLauncher.launch(missing)
                        }
                    }
                }

                // Automatic GitHub release check: notifies user once per new version + shows in-app update dialog
                LaunchedEffect(showSplash) {
                    if (!showSplash && availableUpdate == null) {
                        delay(1200L)
                        val found = UpdateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
                        if (found != null) {
                            availableUpdate = found
                            if (prefsManager.getLastNotifiedUpdateTag() != found.tagName) {
                                UpdateChecker.postUpdateNotification(this@MainActivity, found)
                                prefsManager.setLastNotifiedUpdateTag(found.tagName)
                            }
                            if (launchedFromUpdateNotif || prefsManager.getSkippedUpdateTag() != found.tagName) {
                                showUpdateDialog = true
                            }
                        }
                    }
                }

                // Re-open update dialog if user taps the update notification while app is already open
                LaunchedEffect(openUpdateSignal.intValue) {
                    if (openUpdateSignal.intValue > 0) {
                        val existing = availableUpdate ?: UpdateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
                        if (existing != null) {
                            availableUpdate = existing
                            showUpdateDialog = true
                        }
                    }
                }

                fun checkForUpdatesManually() {
                    Toast.makeText(this@MainActivity, "Checking GitHub for updates...", Toast.LENGTH_SHORT).show()
                    scope.launch {
                        val found = UpdateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
                        if (found != null) {
                            availableUpdate = found
                            showUpdateDialog = true
                            UpdateChecker.postUpdateNotification(this@MainActivity, found)
                            prefsManager.setLastNotifiedUpdateTag(found.tagName)
                        } else {
                            Toast.makeText(
                                this@MainActivity,
                                "You're on the latest version (v${BuildConfig.VERSION_NAME})",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }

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
                LaunchedEffect(currentQueue) {
                    if (currentQueue == null) {
                        updatePipParams(active = false, playing = false, autoEnter = false)
                    }
                }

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
                                savedDurations = prefsManager.getAllDurations()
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
                                savedDurations = prefsManager.getAllDurations()
                            }
                        )
                    }
                    showFullEqualizer -> {
                        EqualizerPanel(
                            settings = settings,
                            isSidePanel = false,
                            onUpdateSettings = { updated ->
                                settings = updated
                                prefsManager.saveSettings(updated)
                            },
                            onClose = { showFullEqualizer = false }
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
                            onRequestRuntimePermissions = { requestRuntimePermissions() },
                            onCheckForUpdates = { checkForUpdatesManually() },
                            onOpenEqualizer = { showFullEqualizer = true },
                            onOpenPrivacy = {
                                showSettings = false
                                homeNavState = homeNavState.copy(
                                    selectedTab = 0,
                                    selectedFolder = null,
                                    selectedDirectory = null
                                )
                                pendingOpenPrivacy = true
                            },
                            onOpenNetworkStream = { url ->
                                showSettings = false
                                musicController?.pause()
                                activeQueue = Pair(listOf(PlayerQueueItem(Uri.parse(url), url, 0L)), 0)
                            },
                            onBack = { showSettings = false }
                        )
                    }
                    else -> {
                        HomeScreen(
                            videos = videos,
                            audios = audios,
                            playlists = playlists,
                            positions = positions,
                            savedDurations = savedDurations,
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
                            audioPositionMs = audioPositionMs,
                            audioDurationMs = audioDurationMs,
                            audioShuffleEnabled = audioShuffleEnabled,
                            audioRepeatMode = audioRepeatMode,
                            onHashPin = { pin -> prefsManager.hashPin(pin) },
                            onUpdateSettings = { updated ->
                                settings = updated
                                prefsManager.saveSettings(updated)
                            },
                            onToggleAudioPlayPause = {
                                val ctrl = musicController
                                if (ctrl != null) {
                                    if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
                                }
                            },
                            onAudioNext = {
                                musicController?.let { ctrl ->
                                    if (ctrl.hasNextMediaItem()) ctrl.seekToNextMediaItem()
                                }
                            },
                            onAudioPrevious = {
                                musicController?.let { ctrl ->
                                    if (ctrl.currentPosition > 3000L) ctrl.seekTo(0L)
                                    else if (ctrl.hasPreviousMediaItem()) ctrl.seekToPreviousMediaItem()
                                }
                            },
                            onAudioSeekTo = { posMs ->
                                musicController?.seekTo(posMs)
                                audioPositionMs = posMs
                            },
                            onToggleAudioShuffle = {
                                musicController?.let { ctrl ->
                                    ctrl.shuffleModeEnabled = !ctrl.shuffleModeEnabled
                                }
                            },
                            onCycleAudioRepeat = {
                                musicController?.let { ctrl ->
                                    ctrl.repeatMode = when (ctrl.repeatMode) {
                                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                        else -> Player.REPEAT_MODE_OFF
                                    }
                                }
                            },
                            onCloseAudioPlayer = {
                                musicController?.stop()
                                musicController?.clearMediaItems()
                                playingAudio = null
                                isAudioPlaying = false
                                audioPositionMs = 0L
                                audioDurationMs = 0L
                            },
                            onOpenEqualizer = { showFullEqualizer = true },
                            onRequestPermission = { requestRuntimePermissions() },
                            onRequestAllFilesAccess = { openAllFilesAccessSettings() },
                            onRefresh = { scanMediaInBackground(showPullSpinner = true) },
                            onOpenVideo = { video, list ->
                                musicController?.pause()
                                prefsManager.markVideoPlayed(video.uri.toString())
                                playedUris = prefsManager.getPlayedUris()
                                val queueItems = list.map { PlayerQueueItem(it.uri, it.title, it.durationMs, it.filePath) }
                                val idx = list.indexOfFirst { it.uri == video.uri }.coerceAtLeast(0)
                                activeQueue = Pair(queueItems, idx)
                            },
                            onOpenAudio = { track, queue ->
                                // Ensure Notifications permission is prompted on Android 13+ so playback notification appears
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    runtimePermissionsLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                }
                                val effectiveQueue = queue.ifEmpty { listOf(track) }
                                val idx = effectiveQueue.indexOfFirst { it.uri == track.uri }.coerceAtLeast(0)
                                val ctrl = musicController
                                if (ctrl != null) {
                                    startAudioQueueOnController(ctrl, effectiveQueue, idx)
                                } else {
                                    pendingAudioQueue = Pair(effectiveQueue, idx)
                                    playingAudio = track
                                }
                            },
                            onOpenNetworkStream = { url ->
                                musicController?.pause()
                                activeQueue = Pair(listOf(PlayerQueueItem(Uri.parse(url), url, 0L)), 0)
                            },
                            openPrivacyRequest = pendingOpenPrivacy,
                            onPrivacyRequestHandled = { pendingOpenPrivacy = false },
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
                            onDeleteVideos = { targets ->
                                scope.launch {
                                    val deleted = MediaRepository.deleteVideos(
                                        context = this@MainActivity,
                                        targets = targets
                                    )
                                    if (deleted.isNotEmpty()) {
                                        val remainingVideos = videos.filterNot { it.uri.toString() in deleted }
                                        videos = remainingVideos
                                        if (settings.privateUris.any { it in deleted }) {
                                            val updatedSettings = settings.copy(privateUris = settings.privateUris - deleted)
                                            settings = updatedSettings
                                            prefsManager.saveSettings(updatedSettings)
                                        }
                                        playlists = prefsManager.removeItemsFromAllPlaylists(deleted)
                                        MediaRepository.saveCachedLibrary(this@MainActivity, remainingVideos, audios)
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Deleted ${deleted.size} video${if (deleted.size == 1) "" else "s"}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        scanMediaInBackground(showPullSpinner = false)
                                    } else {
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Could not delete selected file(s). Allow All Files Access in Settings.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            onDeleteAudios = { targets ->
                                scope.launch {
                                    val deleted = MediaRepository.deleteAudios(
                                        context = this@MainActivity,
                                        targets = targets
                                    )
                                    if (deleted.isNotEmpty()) {
                                        if (playingAudio?.uri?.toString() in deleted) {
                                            musicController?.stop()
                                            musicController?.clearMediaItems()
                                            playingAudio = null
                                            isAudioPlaying = false
                                        }
                                        val remainingAudios = audios.filterNot { it.uri.toString() in deleted }
                                        audios = remainingAudios
                                        playlists = prefsManager.removeItemsFromAllPlaylists(deleted)
                                        MediaRepository.saveCachedLibrary(this@MainActivity, videos, remainingAudios)
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Deleted ${deleted.size} audio file${if (deleted.size == 1) "" else "s"}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        scanMediaInBackground(showPullSpinner = false)
                                    } else {
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Could not delete selected audio file(s). Allow All Files Access in Settings.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            onRenameVideo = { video, newName ->
                                scope.launch {
                                    val ok = MediaRepository.renameVideo(this@MainActivity, video, newName)
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (ok) "Renamed successfully" else "Could not rename file",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    if (ok) scanMediaInBackground(showPullSpinner = false)
                                }
                            },
                            onRenameAudio = { audio, newName ->
                                scope.launch {
                                    val ok = MediaRepository.renameAudio(this@MainActivity, audio, newName)
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (ok) "Renamed successfully" else "Could not rename audio file",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    if (ok) scanMediaInBackground(showPullSpinner = false)
                                }
                            },
                            onCopyVideos = { targets, destDir ->
                                scope.launch {
                                    val count = MediaRepository.copyVideos(this@MainActivity, targets, destDir)
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (count > 0) "Copied $count video${if (count == 1) "" else "s"} to ${destDir.name}"
                                        else "Could not copy selected file(s)",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    if (count > 0) scanMediaInBackground(showPullSpinner = false)
                                }
                            },
                            onMoveVideos = { targets, destDir ->
                                scope.launch {
                                    val count = MediaRepository.moveVideos(this@MainActivity, targets, destDir)
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (count > 0) "Moved $count video${if (count == 1) "" else "s"} to ${destDir.name}"
                                        else "Could not move selected file(s)",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    if (count > 0) scanMediaInBackground(showPullSpinner = false)
                                }
                            },
                            onExitApp = { finish() }
                        )
                    }
                }

                // In-App GitHub Update Available Dialog
                val updateInfo = availableUpdate
                if (showUpdateDialog && updateInfo != null && activeQueue == null) {
                    AlertDialog(
                        onDismissRequest = { showUpdateDialog = false },
                        title = {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Update Available",
                                    fontWeight = FontWeight.SemiBold
                                )
                                Surface(
                                    color = MaxGreen.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "v${BuildConfig.VERSION_NAME}  →  ${updateInfo.tagName}",
                                        color = MaxGreen,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        },
                        text = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = updateInfo.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showUpdateDialog = false
                                    val started = UpdateChecker.downloadUpdateApk(this@MainActivity, updateInfo)
                                    if (started) {
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Downloading ${updateInfo.apkFileName ?: "Max Player update"} to Downloads...",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaxGreen, contentColor = Color.Black)
                            ) {
                                Text("Download", fontWeight = FontWeight.SemiBold)
                            }
                        },
                        dismissButton = {
                            Row {
                                TextButton(onClick = {
                                    prefsManager.setSkippedUpdateTag(updateInfo.tagName)
                                    showUpdateDialog = false
                                }) { Text("Skip") }
                                TextButton(onClick = { showUpdateDialog = false }) { Text("Later") }
                            }
                        }
                    )
                }
            }
        }
    }
}
