package com.maxplayer.app.ui.screens

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.util.TypedValue
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.*
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import com.maxplayer.app.data.*
import com.maxplayer.app.MainActivity
import com.maxplayer.app.R
import com.maxplayer.app.player.AudioEffectController
import com.maxplayer.app.player.SyncRenderersFactory
import com.maxplayer.app.ui.theme.MaxGreen
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class GestureHudKind {
    NONE,
    BRIGHTNESS,
    VOLUME,
    SEEK,
    PLAY_PAUSE
}

private data class GestureHudState(
    val kind: GestureHudKind = GestureHudKind.NONE,
    val label: String = "",
    val progress: Float = 0f
)

@kotlin.OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    queue: List<PlayerQueueItem>,
    initialIndex: Int,
    settings: AppSettings,
    getSavedPosition: (String) -> Long,
    onVideoPlayed: (String) -> Unit,
    isInPipMode: Boolean,
    onSavePosition: (String, Long, Long) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onBackgroundPlayChanged: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val mainActivity = activity as? MainActivity
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioEffectController = remember { AudioEffectController() }
    val haptic = LocalHapticFeedback.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var mutableQueue by remember(queue) { mutableStateOf(queue) }
    var currentIndex by remember(queue) { mutableIntStateOf(initialIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))) }
    val currentEntry = mutableQueue.getOrElse(currentIndex) { mutableQueue.first() }
    val mediaUri = currentEntry.uri
    val title = currentEntry.title
    var resolvedUri by remember(mediaUri) { mutableStateOf(mediaUri) }
    var triedAlternateUri by remember(mediaUri) { mutableStateOf(false) }
    var disableMkvCuesSeek by remember(mediaUri) { mutableStateOf(false) }
    var retryNonce by remember(mediaUri) { mutableIntStateOf(0) }
    var playbackFailure by remember(mediaUri) { mutableStateOf<PlaybackErrorDiagnosis?>(null) }

    var decoderMode by remember { mutableStateOf(settings.defaultDecoder) }
    var audioDelayMs by remember { mutableLongStateOf(0L) }
    val audioOffsetUs = remember { AtomicLong(0L) }
    val useSyncEngine = audioDelayMs != 0L
    var externalSubtitleUri by remember(mediaUri) { mutableStateOf<Uri?>(null) }

    var isPlaying by remember { mutableStateOf(true) }
    var isPlayWhenReady by remember(mediaUri) { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var toolsExpanded by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var isNightMode by remember { mutableStateOf(false) }
    var isBackgroundPlay by remember {
        mutableStateOf(if (settings.rememberBackgroundPlay) settings.savedBackgroundPlay else false)
    }
    var playbackSpeed by remember { mutableFloatStateOf(if (settings.rememberSpeed) settings.savedSpeed else 1.0f) }
    var isBoostedSpeed by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(if (settings.rememberRatio) settings.savedResizeMode else AspectRatioFrameLayout.RESIZE_MODE_FIT) }

    var positionMs by remember { mutableLongStateOf(0L) }
    var bufferedMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var scrubStartMs by remember { mutableLongStateOf(0L) }

    val savedPosForCurrent = remember(mediaUri) { getSavedPosition(mediaUri.toString()) }
    var seekOnRebuildMs by remember(mediaUri) {
        mutableLongStateOf(
            if (settings.resumeMode == ResumeMode.AUTO_RESUME && savedPosForCurrent > 2000L) savedPosForCurrent else 0L
        )
    }
    var showResumePrompt by remember(mediaUri) {
        mutableStateOf(settings.resumeMode == ResumeMode.ASK && savedPosForCurrent > 3000L)
    }
    var pendingResumeMs by remember(mediaUri) { mutableLongStateOf(savedPosForCurrent) }
    var rememberResumeChoice by remember(mediaUri) { mutableStateOf(false) }
    var orientationMode by remember { mutableStateOf(settings.orientationMode) }
    var showOrientationDialog by remember { mutableStateOf(false) }

    // Mark each played video (including queue next/previous) so its NEW badge disappears immediately
    LaunchedEffect(mediaUri) {
        onVideoPlayed(mediaUri.toString())
    }

    // Sleep Timer
    var sleepTimerEndMs by remember { mutableStateOf<Long?>(null) }

    // Dialog & HUD states
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var gestureHud by remember { mutableStateOf(GestureHudState()) }
    var seekPulseSide by remember { mutableIntStateOf(0) } // -1=left, 0=none, 1=right
    var seekAccumulatedSec by remember { mutableIntStateOf(0) }
    var lastLeftSeekSec by remember { mutableIntStateOf(0) }
    var lastRightSeekSec by remember { mutableIntStateOf(0) }
    var seekPulseCounter by remember { mutableIntStateOf(0) }
    val gestureScope = rememberCoroutineScope()
    val density = LocalDensity.current
    var activeTrackDialog by remember { mutableStateOf<Int?>(null) }
    var showAudioSyncDialog by remember { mutableStateOf(false) }
    var showEqualizerDialog by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showAspectDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showMediaInfoDialog by remember { mutableStateOf(false) }
    var currentClock by remember { mutableStateOf("") }
    var batteryPct by remember { mutableIntStateOf(100) }
    var brightness by remember {
        mutableFloatStateOf(
            if (settings.rememberBrightness && settings.savedBrightness in 0.05f..1f) settings.savedBrightness else 0.5f
        )
    }

    // External subtitle file picker (.srt, .ass, .vtt)
    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            seekOnRebuildMs = positionMs
            externalSubtitleUri = uri
            statusBanner = "External subtitle loaded"
        }
    }

    // Pressing system Back inside the player closes any open dialog first, or returns to the Home screen (never quits the app)
    BackHandler {
        when {
            showOverflowMenu -> showOverflowMenu = false
            showQueueDialog -> showQueueDialog = false
            showAspectDialog -> showAspectDialog = false
            showOrientationDialog -> showOrientationDialog = false
            showSleepDialog -> showSleepDialog = false
            showMediaInfoDialog -> showMediaInfoDialog = false
            showAudioSyncDialog -> showAudioSyncDialog = false
            showEqualizerDialog -> showEqualizerDialog = false
            activeTrackDialog != null -> activeTrackDialog = null
            isLocked -> statusBanner = "Screen is locked — tap the lock icon to unlock"
            else -> onClose()
        }
    }

    // Apply orientation preference reactively & persist across sessions
    LaunchedEffect(orientationMode) {
        activity?.requestedOrientation = when (orientationMode) {
            OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            OrientationMode.LOCKED_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            OrientationMode.LOCKED_PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    // Apply initial background play & remembered brightness
    LaunchedEffect(Unit) {
        onBackgroundPlayChanged(isBackgroundPlay)
        if (settings.rememberBrightness && settings.savedBrightness in 0.05f..1f) {
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = settings.savedBrightness
                win.attributes = lp
            }
        }
    }

    // Immersive full-screen mode with cutout support & clean restore
    DisposableEffect(Unit) {
        val window = activity?.window
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val lp = window.attributes
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                window.attributes = lp
            }
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            audioEffectController.release()
            mainActivity?.onPipPlayPause = null
            mainActivity?.onPipRewind = null
            mainActivity?.onPipForward = null
            mainActivity?.onPipDismissed = null
            mainActivity?.updatePipParams(active = false, playing = false, autoEnter = false)
            onBackgroundPlayChanged(false)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { win ->
                win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = win.attributes
                lp.screenBrightness = -1f
                win.attributes = lp
                WindowCompat.setDecorFitsSystemWindows(win, true)
                WindowCompat.getInsetsController(win, win.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Build ExoPlayer with NextLib FFmpeg/libass OR SyncRenderersFactory when audio delay is active
    val exoPlayer = remember(resolvedUri, decoderMode, useSyncEngine, externalSubtitleUri, disableMkvCuesSeek, retryNonce) {
        val renderersFactory = if (useSyncEngine) {
            SyncRenderersFactory(context, audioOffsetUs).apply {
                setEnableDecoderFallback(true)
                setAllowedVideoJoiningTimeMs(5000L)
                setExtensionRendererMode(
                    when (decoderMode) {
                        DecoderMode.AUTO -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                        DecoderMode.HW -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
                        DecoderMode.SW -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                    }
                )
            }
        } else {
            NextRenderersFactory(context).apply {
                setEnableDecoderFallback(true)
                setAllowedVideoJoiningTimeMs(5000L)
                setExtensionRendererMode(
                    when (decoderMode) {
                        DecoderMode.AUTO -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                        DecoderMode.HW -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
                        DecoderMode.SW -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                    }
                )
            }
        }

        val extractorsFactory = DefaultExtractorsFactory().apply {
            setConstantBitrateSeekingEnabled(true)
            if (disableMkvCuesSeek) {
                setMatroskaExtractorFlags(MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES)
            }
        }

        val mediaItemBuilder = MediaItem.Builder().setUri(resolvedUri)
        externalSubtitleUri?.let { subUri ->
            val pathLower = subUri.toString().lowercase()
            val mime = when {
                pathLower.endsWith(".vtt") -> MimeTypes.TEXT_VTT
                pathLower.endsWith(".ass") || pathLower.endsWith(".ssa") -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(mime)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .setLabel("External Subtitle")
                .build()
            mediaItemBuilder.setSubtitleConfigurations(listOf(subConfig))
        }

        ExoPlayer.Builder(context)
            .setRenderersFactory(renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(context, extractorsFactory))
            .build().apply {
                val trackParams = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !settings.subtitlesEnabled && externalSubtitleUri == null)
                    .setSelectUndeterminedTextLanguage(true)
                    .apply {
                        val audioCodes = LanguageCatalog.expandMediaLanguageCodes(settings.effectiveAudioLang())
                        if (audioCodes.isNotEmpty()) {
                            setPreferredAudioLanguages(*audioCodes)
                        }
                        val subCodes = LanguageCatalog.expandMediaLanguageCodes(settings.effectiveSubtitleLang())
                        if (subCodes.isNotEmpty() && externalSubtitleUri == null) {
                            setPreferredTextLanguages(*subCodes)
                        }
                    }
                    .build()
                trackSelectionParameters = trackParams
                setMediaItem(mediaItemBuilder.build())
                setPlaybackSpeed(playbackSpeed)
                volume = if (isMuted) 0f else 1f
                if (seekOnRebuildMs > 0L) seekTo(seekOnRebuildMs)
                playWhenReady = !showResumePrompt
                isPlayWhenReady = !showResumePrompt
                prepare()
            }
    }

    // Subtitle cues rendered in an independent viewport-bound SubtitleView (never clipped by aspect ratio / zoom)
    var currentCues by remember(exoPlayer) { mutableStateOf<List<Cue>>(emptyList()) }

    val latestSettings by rememberUpdatedState(settings)

    // Listeners: cues forwarding, error auto-recovery, severe frame-drop auto-fallback to SW FFmpeg, auto-play next
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onCues(cueGroup: CueGroup) {
                currentCues = cueGroup.cues
            }

            override fun onTracksChanged(tracks: Tracks) {
                val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                if (audioGroups.isNotEmpty() && audioGroups.none { it.isSelected }) {
                    val fallbackGroup = audioGroups.firstOrNull { it.isSupported } ?: audioGroups.first()
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                        .setOverrideForType(TrackSelectionOverride(fallbackGroup.mediaTrackGroup, 0))
                        .build()
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                isPlayWhenReady = playWhenReady
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioEffectController.apply(audioSessionId, latestSettings)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    playbackFailure = null
                    if (disableMkvCuesSeek) {
                        statusBanner = "Playing partial file — seeking may be limited"
                    }
                } else if (playbackState == Player.STATE_ENDED && playbackFailure == null && settings.autoPlayNext && currentIndex < mutableQueue.lastIndex) {
                    seekOnRebuildMs = 0L
                    currentIndex += 1
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val errorChainMsgs = generateSequence<Throwable>(error) { it.cause }
                    .mapNotNull { it.message }
                    .joinToString(" | ")
                val isVarintOrMkvCueFailure = errorChainMsgs.contains("varint", ignoreCase = true) ||
                    errorChainMsgs.contains("ebml", ignoreCase = true) ||
                    errorChainMsgs.contains("matroska", ignoreCase = true) ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED

                val isIoError = error.errorCode in 2000..2008
                val isParsingError = error.errorCode in 3001..3004
                val isDecoderOrAudioError = error.errorCode in 4001..4005 || error.errorCode in 5001..5002

                // 1. Partial/sequential MKV recovery: skip seeking to missing end-of-file Cues index
                if (isVarintOrMkvCueFailure && !disableMkvCuesSeek) {
                    seekOnRebuildMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    disableMkvCuesSeek = true
                    statusBanner = "Trying partial-file playback mode..."
                    return
                }

                // 2. Local I/O URI failover (file:// <-> content://)
                if (isIoError && !triedAlternateUri) {
                    triedAlternateUri = true
                    val altUri = MediaRepository.resolveAlternateVideoUri(context, resolvedUri, currentEntry.filePath)
                    if (altUri != null && altUri != resolvedUri) {
                        seekOnRebuildMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                        resolvedUri = altUri
                        return
                    }
                }

                // 3. Hardware decoder failure -> switch to SW (FFmpeg). Never waste SW switch on container/I/O failures!
                if (!isIoError && !isParsingError && (isDecoderOrAudioError || decoderMode != DecoderMode.SW) && decoderMode != DecoderMode.SW) {
                    seekOnRebuildMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    statusBanner = "Hardware decoder failed — switched to SW (FFmpeg)"
                    decoderMode = DecoderMode.SW
                    return
                }

                // 4. Unrecoverable failure -> show clean, actionable Error Card (keep controls & Back visible)
                isPlaying = false
                isPlayWhenReady = false
                controlsVisible = true
                statusBanner = null
                playbackFailure = MediaRepository.diagnosePlaybackFailure(
                    context = context,
                    uri = resolvedUri,
                    knownFilePath = currentEntry.filePath,
                    errorCode = error.errorCode,
                    errorCodeName = error.errorCodeName,
                    error = error,
                    triedPartialMkvMode = disableMkvCuesSeek
                )
            }
        }

        val analyticsListener = object : AnalyticsListener {
            override fun onDroppedVideoFrames(
                eventTime: AnalyticsListener.EventTime,
                droppedFrames: Int,
                elapsedMs: Long
            ) {
                if (droppedFrames >= 35 && decoderMode != DecoderMode.SW && !useSyncEngine) {
                    seekOnRebuildMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    statusBanner = "Heavy HW frame drops detected — switching to SW (FFmpeg)"
                    decoderMode = DecoderMode.SW
                }
            }
        }

        exoPlayer.addListener(listener)
        exoPlayer.addAnalyticsListener(analyticsListener)

        onDispose {
            onSavePosition(mediaUri.toString(), exoPlayer.currentPosition.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L))
            exoPlayer.removeListener(listener)
            exoPlayer.removeAnalyticsListener(analyticsListener)
            exoPlayer.release()
        }
    }

    // Poll seekbar, Sleep Timer, and status bar clock/battery
    LaunchedEffect(exoPlayer, sleepTimerEndMs) {
        val clockFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        while (true) {
            if (!isScrubbing) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            bufferedMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            currentClock = clockFormat.format(Date())
            batteryPct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)


            val endAt = sleepTimerEndMs
            if (endAt != null && System.currentTimeMillis() >= endAt) {
                exoPlayer.pause()
                sleepTimerEndMs = null
                statusBanner = "Sleep timer paused playback"
            }

            // Periodically persist watch progress so thumbnail progress bars are always up to date
            if (isPlaying && durationMs > 0L && positionMs > 1000L && (positionMs / 5000L) != ((positionMs - 350L) / 5000L)) {
                onSavePosition(mediaUri.toString(), positionMs, durationMs)
            }
            delay(350)
        }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            val isErrorMsg = msg.startsWith("Playback error") ||
                msg.startsWith("Cannot ") ||
                msg.startsWith("Permission ") ||
                msg.startsWith("Storage ") ||
                msg.startsWith("Video file ") ||
                msg.startsWith("File is ")
            delay(if (isErrorMsg) 5500L else 2800L)
            statusBanner = null
        }
    }

    LaunchedEffect(gestureHud) {
        if (gestureHud.kind != GestureHudKind.NONE) {
            delay(1000)
            gestureHud = GestureHudState()
        }
    }

    LaunchedEffect(seekPulseCounter) {
        if (seekPulseCounter > 0) {
            delay(850L)
            seekPulseSide = 0
            seekAccumulatedSec = 0
        }
    }

    // Auto-hide the lock button after 3 seconds while locked; single tap brings it back
    LaunchedEffect(isLocked, controlsVisible) {
        if (isLocked && controlsVisible) {
            delay(3000L)
            controlsVisible = false
        }
    }

    // Apply Equalizer, Reverb, Bass Boost, Virtualizer & Volume Boost live whenever settings or playback state change
    LaunchedEffect(
        exoPlayer,
        isPlaying,
        settings.eqEnabled,
        settings.eqBandLevelsMb,
        settings.eqReverbPreset,
        settings.eqBassBoost,
        settings.eqVirtualizer,
        settings.volumeBoostEnabled
    ) {
        audioEffectController.apply(exoPlayer.audioSessionId, settings)
    }

    // Track whether we were in PiP so closing PiP with X ALWAYS pauses playback immediately
    var wasInPipMode by remember { mutableStateOf(false) }
    LaunchedEffect(isInPipMode) {
        if (isInPipMode) {
            wasInPipMode = true
        }
    }

    // Keep Android PiP RemoteAction Play/Pause button synced live with playback state
    LaunchedEffect(isPlayWhenReady, settings.autoPip, isBackgroundPlay) {
        mainActivity?.updatePipParams(
            active = true,
            playing = isPlayWhenReady,
            autoEnter = settings.autoPip && !isBackgroundPlay
        )
    }

    // Wire PiP Play/Pause, Rewind, Forward, and X-dismiss callbacks to active exoPlayer
    DisposableEffect(exoPlayer, settings.seekIntervalSec) {
        mainActivity?.onPipPlayPause = {
            if (exoPlayer.playWhenReady) {
                exoPlayer.pause()
                isPlayWhenReady = false
            } else {
                exoPlayer.play()
                isPlayWhenReady = true
            }
        }
        mainActivity?.onPipRewind = {
            exoPlayer.seekTo((exoPlayer.currentPosition - settings.seekIntervalSec * 1000L).coerceAtLeast(0L))
        }
        mainActivity?.onPipForward = {
            exoPlayer.seekTo(exoPlayer.currentPosition + settings.seekIntervalSec * 1000L)
        }
        mainActivity?.onPipDismissed = {
            exoPlayer.pause()
            isPlayWhenReady = false
            onSavePosition(mediaUri.toString(), exoPlayer.currentPosition.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L))
        }
        onDispose { }
    }

    // Pause video cleanly on ON_STOP when PiP is closed (X) or app is backgrounded without BG Play
    DisposableEffect(lifecycleOwner, exoPlayer, isBackgroundPlay) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (!isInPipMode && (!isBackgroundPlay || wasInPipMode)) {
                    exoPlayer.pause()
                    isPlayWhenReady = false
                    onSavePosition(mediaUri.toString(), exoPlayer.currentPosition.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L))
                }
            } else if (event == Lifecycle.Event.ON_RESUME) {
                if (!isInPipMode) {
                    wasInPipMode = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && mainActivity != null) {
            mainActivity.updatePipParams(
                active = true,
                playing = isPlayWhenReady,
                autoEnter = settings.autoPip && !isBackgroundPlay
            )
            mainActivity.enterVideoPipMode()
        } else {
            statusBanner = "PiP requires Android 8.0+"
        }
    }

    fun takeScreenshot() {
        val win = activity?.window ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val view = win.decorView
            val bmp = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            PixelCopy.request(win, bmp, { result ->
                if (result == PixelCopy.SUCCESS) {
                    runCatching {
                        val values = ContentValues().apply {
                            put(MediaStore.Images.Media.DISPLAY_NAME, "MaxPlayer_${System.currentTimeMillis()}.png")
                            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MaxPlayer")
                            }
                        }
                        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        if (uri != null) {
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                            }
                            Toast.makeText(context, "Screenshot saved to Pictures/MaxPlayer", Toast.LENGTH_SHORT).show()
                        }
                    }.onFailure {
                        Toast.makeText(context, "Could not save screenshot", Toast.LENGTH_SHORT).show()
                    }
                }
            }, Handler(Looper.getMainLooper()))
        } else {
            statusBanner = "Screenshot requires Android 8.0+"
        }
    }

    fun cycleSpeed() {
        playbackSpeed = when (playbackSpeed) {
            1.0f -> 1.25f
            1.25f -> 1.5f
            1.5f -> 1.75f
            1.75f -> 2.0f
            2.0f -> 0.5f
            0.5f -> 0.75f
            else -> 1.0f
        }
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        if (settings.rememberSpeed) {
            onUpdateSettings(settings.copy(savedSpeed = playbackSpeed))
        }
    }

    fun applyOrientationMode(mode: OrientationMode) {
        orientationMode = mode
        onUpdateSettings(settings.copy(orientationMode = mode))
        statusBanner = when (mode) {
            OrientationMode.LOCKED_LANDSCAPE -> "Landscape Locked"
            OrientationMode.LOCKED_PORTRAIT -> "Portrait Locked"
            OrientationMode.LANDSCAPE -> "Landscape (Auto)"
            OrientationMode.PORTRAIT -> "Portrait (Auto)"
            OrientationMode.AUTO -> "Auto Rotation"
        }
    }

    fun cycleOrientation() {
        val next = when (orientationMode) {
            OrientationMode.AUTO -> OrientationMode.LOCKED_LANDSCAPE
            OrientationMode.LOCKED_LANDSCAPE -> OrientationMode.LOCKED_PORTRAIT
            OrientationMode.LOCKED_PORTRAIT -> OrientationMode.AUTO
            OrientationMode.LANDSCAPE -> OrientationMode.LOCKED_LANDSCAPE
            OrientationMode.PORTRAIT -> OrientationMode.LOCKED_PORTRAIT
        }
        applyOrientationMode(next)
    }

    fun orientationIcon(mode: OrientationMode): ImageVector = when (mode) {
        OrientationMode.LOCKED_LANDSCAPE -> Icons.Default.ScreenLockLandscape
        OrientationMode.LOCKED_PORTRAIT -> Icons.Default.ScreenLockPortrait
        OrientationMode.LANDSCAPE -> Icons.Default.StayCurrentLandscape
        OrientationMode.PORTRAIT -> Icons.Default.StayCurrentPortrait
        OrientationMode.AUTO -> Icons.Default.ScreenRotation
    }

    fun orientationShortLabel(mode: OrientationMode): String = when (mode) {
        OrientationMode.LOCKED_LANDSCAPE -> "Landscape"
        OrientationMode.LOCKED_PORTRAIT -> "Portrait"
        OrientationMode.LANDSCAPE -> "Landscape"
        OrientationMode.PORTRAIT -> "Portrait"
        OrientationMode.AUTO -> "Auto"
    }

    fun formatSpeedLabel(spd: Float): String {
        return if (spd == spd.toInt().toFloat()) "${spd.toInt()}X" else "${spd}X"
    }

    // Always reference the latest player & state inside pointerInput (even after episode/decoder changes)
    val latestPlayer by rememberUpdatedState(exoPlayer)
    val latestLocked by rememberUpdatedState(isLocked)
    val latestPlaybackSpeed by rememberUpdatedState(playbackSpeed)
    val latestOnUpdateSettings by rememberUpdatedState(onUpdateSettings)

    fun performRelativeSeek(forward: Boolean) {
        val stepSec = latestSettings.seekIntervalSec
        val side = if (forward) 1 else -1
        val newTotalSec = if (seekPulseSide == side) seekAccumulatedSec + stepSec else stepSec

        seekPulseSide = side
        seekAccumulatedSec = newTotalSec
        if (forward) lastRightSeekSec = newTotalSec else lastLeftSeekSec = newTotalSec
        seekPulseCounter += 1

        val deltaMs = stepSec * 1000L
        val curPos = latestPlayer.currentPosition.coerceAtLeast(0L)
        val totalDur = latestPlayer.duration.coerceAtLeast(0L)
        val target = if (forward) {
            if (totalDur > 0L) (curPos + deltaMs).coerceAtMost(totalDur) else curPos + deltaMs
        } else {
            (curPos - deltaMs).coerceAtLeast(0L)
        }
        latestPlayer.seekTo(target)
        positionMs = target
    }

    fun readCurrentBrightness(): Float {
        val winVal = activity?.window?.attributes?.screenBrightness ?: -1f
        if (winVal in 0.01f..1.0f) return winVal
        val sysVal = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128)
        return (sysVal / 255f).coerceIn(0.05f, 1.0f)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                var pendingSingleTapJob: Job? = null
                var lastTapTimeMs = 0L
                var lastTapOnRight = false
                val edgeGuardPx = with(density) { 24.dp.toPx() }
                val touchSlop = viewConfiguration.touchSlop

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val downPos = down.position

                    // Ignore gestures starting right on top/bottom system edge bars
                    if (downPos.y < edgeGuardPx || downPos.y > size.height - edgeGuardPx) {
                        return@awaitEachGesture
                    }

                    var boostActive = false
                    var dragMode = 0 // 0=undecided, 1=horizontal seek, 2=left brightness, 3=right volume
                    var dragStartBrightness = brightness
                    var dragStartVolume = 0f
                    var maxVol = 15
                    var lastAppliedVol = -1
                    var seekStartPos = 0L
                    var pendingSeekTarget = 0L
                    var wasControlsVisibleBeforeBoost = controlsVisible

                    // YouTube-style Long-Press 2x Speed timer (350ms hold)
                    val longPressJob = gestureScope.launch {
                        delay(350L)
                        if (!latestLocked && dragMode == 0 && latestPlayer.playWhenReady) {
                            boostActive = true
                            wasControlsVisibleBeforeBoost = controlsVisible
                            controlsVisible = false
                            toolsExpanded = false
                            isBoostedSpeed = true
                            if (latestSettings.longPressVibration) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            latestPlayer.setPlaybackSpeed(latestSettings.longPressSpeed)
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                break
                            }

                            if (boostActive) {
                                // Stay locked in YouTube 2x mode even if thumb drifts slightly while holding
                                change.consume()
                                continue
                            }

                            val dx = change.position.x - downPos.x
                            val dy = change.position.y - downPos.y

                            if (dragMode == 0 && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                                longPressJob.cancel()
                                if (latestLocked) {
                                    // Do not perform swipe gestures while screen is locked
                                    dragMode = -1
                                    continue
                                }
                                dragMode = if (abs(dx) > abs(dy) * 1.15f) {
                                    seekStartPos = latestPlayer.currentPosition.coerceAtLeast(0L)
                                    pendingSeekTarget = seekStartPos
                                    1
                                } else if (downPos.x < size.width / 2f) {
                                    dragStartBrightness = readCurrentBrightness()
                                    brightness = dragStartBrightness
                                    2
                                } else {
                                    maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    dragStartVolume = curVol.toFloat()
                                    lastAppliedVol = curVol
                                    3
                                }
                            }

                            when (dragMode) {
                                1 -> {
                                    change.consume()
                                    val totalDur = latestPlayer.duration.coerceAtLeast(0L)
                                    val widthF = size.width.coerceAtLeast(1).toFloat()
                                    val deltaMs = ((dx / widthF) * 90_000f).toLong()
                                    pendingSeekTarget = if (totalDur > 0L) {
                                        (seekStartPos + deltaMs).coerceIn(0L, totalDur)
                                    } else {
                                        (seekStartPos + deltaMs).coerceAtLeast(0L)
                                    }
                                    val sign = if (deltaMs >= 0L) "+" else "-"
                                    gestureHud = GestureHudState(
                                        kind = GestureHudKind.SEEK,
                                        label = "${MediaRepository.formatDuration(pendingSeekTarget)}  ($sign${abs(deltaMs / 1000L)}s)",
                                        progress = if (totalDur > 0L) pendingSeekTarget.toFloat() / totalDur.toFloat() else 0f
                                    )
                                }

                                2 -> {
                                    change.consume()
                                    val sensitivityPx = (size.height * 0.65f).coerceAtLeast(220f)
                                    val newBrightness = (dragStartBrightness - (dy / sensitivityPx)).coerceIn(0.02f, 1.0f)
                                    brightness = newBrightness
                                    activity?.window?.let { win ->
                                        val lp = win.attributes
                                        lp.screenBrightness = newBrightness
                                        win.attributes = lp
                                    }
                                    gestureHud = GestureHudState(
                                        kind = GestureHudKind.BRIGHTNESS,
                                        label = "${(newBrightness * 100f).roundToInt()}%",
                                        progress = newBrightness
                                    )
                                }

                                3 -> {
                                    change.consume()
                                    val sensitivityPx = (size.height * 0.65f).coerceAtLeast(220f)
                                    val newVolFloat = (dragStartVolume - (dy / sensitivityPx) * maxVol).coerceIn(0f, maxVol.toFloat())
                                    val newVolInt = newVolFloat.roundToInt().coerceIn(0, maxVol)
                                    if (newVolInt != lastAppliedVol) {
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVolInt, 0)
                                        lastAppliedVol = newVolInt
                                    }
                                    if (isMuted && newVolInt > 0) {
                                        isMuted = false
                                        latestPlayer.volume = 1f
                                    }
                                    val pct = ((newVolFloat / maxVol.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                                    gestureHud = GestureHudState(
                                        kind = GestureHudKind.VOLUME,
                                        label = "$pct%",
                                        progress = (newVolFloat / maxVol.toFloat()).coerceIn(0f, 1f)
                                    )
                                }
                            }
                        }
                    } finally {
                        longPressJob.cancel()

                        if (boostActive) {
                            // Guaranteed speed restore on finger lift OR gesture cancellation
                            isBoostedSpeed = false
                            latestPlayer.setPlaybackSpeed(latestPlaybackSpeed)
                            if (wasControlsVisibleBeforeBoost) {
                                controlsVisible = false
                            }
                        } else if (dragMode == 1) {
                            latestPlayer.seekTo(pendingSeekTarget)
                            positionMs = pendingSeekTarget
                        } else if (dragMode == 2) {
                            if (latestSettings.rememberBrightness) {
                                latestOnUpdateSettings(latestSettings.copy(savedBrightness = brightness))
                            }
                        } else if (dragMode == 0) {
                            // Quick Single-Tap or Double-Tap
                            // Locked: double-tap anywhere toggles Play/Pause; single-tap shows/hides lock button.
                            // Unlocked: double-tap left/right half rewinds/fast-forwards (when doubleTapSeek is on);
                            // single-tap toggles player controls.
                            val now = System.currentTimeMillis()
                            val tappedRight = downPos.x >= size.width / 2f
                            val tappedSide = if (tappedRight) 1 else -1
                            val canDoubleTapSeek = !latestLocked && latestSettings.doubleTapSeek
                            val isContinuingSeek = canDoubleTapSeek && seekPulseSide == tappedSide
                            val isDoubleTap = isContinuingSeek || (
                                (now - lastTapTimeMs) < 280L &&
                                    (latestLocked || (canDoubleTapSeek && tappedRight == lastTapOnRight))
                                )

                            if (isDoubleTap) {
                                pendingSingleTapJob?.cancel()
                                lastTapTimeMs = 0L
                                if (latestLocked) {
                                    val willPlay = !latestPlayer.playWhenReady
                                    if (willPlay) {
                                        latestPlayer.play()
                                        isPlayWhenReady = true
                                        gestureHud = GestureHudState(
                                            kind = GestureHudKind.PLAY_PAUSE,
                                            label = "Play",
                                            progress = 1f
                                        )
                                    } else {
                                        latestPlayer.pause()
                                        isPlayWhenReady = false
                                        // Clear transient HUD; persistent locked Paused indicator stays visible
                                        gestureHud = GestureHudState()
                                    }
                                } else {
                                    performRelativeSeek(forward = tappedRight)
                                }
                            } else {
                                lastTapTimeMs = now
                                lastTapOnRight = tappedRight
                                pendingSingleTapJob?.cancel()
                                if (latestLocked || canDoubleTapSeek) {
                                    pendingSingleTapJob = gestureScope.launch {
                                        delay(250L)
                                        controlsVisible = !controlsVisible
                                        if (!controlsVisible) toolsExpanded = false
                                    }
                                } else {
                                    controlsVisible = !controlsVisible
                                    if (!controlsVisible) toolsExpanded = false
                                }
                            }
                        }
                    }
                }
            }
    ) {
        // Resolution-adaptive breakpoints (automatically adapts across all phones, foldables, tablets & orientations)
        val screenWidth = maxWidth
        val isWide = screenWidth >= 560.dp
        val isCompactPhone = screenWidth < 400.dp
        val horizontalMargin = when {
            screenWidth >= 800.dp -> 24.dp
            isWide -> 16.dp
            else -> 8.dp
        }
        val topActionSize = if (isCompactPhone) 36.dp else 40.dp
        val opticalEdgeInset = (topActionSize - 22.dp) / 2
        val quickButtonSize = when {
            screenWidth >= 800.dp -> 44.dp
            isWide -> 40.dp
            isCompactPhone -> 38.dp
            else -> 40.dp
        }

        // Isolated Video Surface (internal SubtitleView hidden so aspect ratio zoom/crop never clips subtitles)
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    subtitleView?.visibility = View.GONE
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                view.player = exoPlayer
                view.resizeMode = resizeMode
                view.subtitleView?.visibility = View.GONE
            },
            modifier = Modifier.fillMaxSize()
        )

        // Independent Viewport-Bound Subtitle Overlay:
        // Stays strictly inside the visible screen across Fit / Crop-Zoom / Stretch / Fit-Width / Fit-Height,
        // lifts smoothly above the seekbar when controls appear, and stays un-flipped in Mirror mode.
        val subtitleBottomPadding by animateDpAsState(
            targetValue = when {
                isInPipMode -> 4.dp
                controlsVisible && !isLocked -> 96.dp
                else -> 16.dp
            },
            label = "subtitleBottomPadding"
        )
        AndroidView(
            factory = { ctx ->
                SubtitleView(ctx).apply {
                    isClickable = false
                    isFocusable = false
                    setApplyEmbeddedStyles(true)
                    setApplyEmbeddedFontSizes(false)
                    setBottomPaddingFraction(0.03f)
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { sub ->
                sub.setCues(currentCues)
                sub.setFixedTextSize(
                    TypedValue.COMPLEX_UNIT_SP,
                    if (isInPipMode) 11f else settings.subtitleTextSizeSp
                )
                val bgColor = if (settings.subtitleBgOpaque) 0x99000000.toInt() else AndroidColor.TRANSPARENT
                sub.setStyle(
                    CaptionStyleCompat(
                        settings.subtitleColor.argb,
                        bgColor,
                        AndroidColor.TRANSPARENT,
                        CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                        AndroidColor.BLACK,
                        null
                    )
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(start = 16.dp, end = 16.dp, bottom = subtitleBottomPadding)
        )

        // Night Mode warm dimming overlay
        if (isNightMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66221400))
            )
        }

        // YouTube-style 2x Long-Press Speed Pill
        if (isBoostedSpeed && !isInPipMode) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .safeDrawingPadding()
                    .padding(top = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = formatSpeedLabel(settings.longPressSpeed),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Icon(
                        imageVector = Icons.Default.FastForward,
                        contentDescription = null,
                        tint = MaxGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Dedicated Left-Side Rewind Pulse (permanently anchored to CenterStart — never jumps across screen)
        AnimatedVisibility(
            visible = seekPulseSide < 0 && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .safeDrawingPadding()
                .padding(start = horizontalMargin + 28.dp)
        ) {
            Surface(
                color = Color(0xCC0E1318),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.2.dp, MaxGreen.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FastRewind,
                        contentDescription = null,
                        tint = MaxGreen,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "-${lastLeftSeekSec}s",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Dedicated Right-Side Forward Pulse (permanently anchored to CenterEnd — never jumps across screen)
        AnimatedVisibility(
            visible = seekPulseSide > 0 && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .safeDrawingPadding()
                .padding(end = horizontalMargin + 28.dp)
        ) {
            Surface(
                color = Color(0xCC0E1318),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.2.dp, MaxGreen.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "+${lastRightSeekSec}s",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Default.FastForward,
                        contentDescription = null,
                        tint = MaxGreen,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Visual Gesture HUD: Left-side Brightness bar, Right-side Volume bar, or Center Seek pill
        if (gestureHud.kind != GestureHudKind.NONE && !isInPipMode) {
            when (gestureHud.kind) {
                GestureHudKind.BRIGHTNESS -> {
                    VerticalGestureBarHud(
                        icon = Icons.Default.BrightnessHigh,
                        progress = gestureHud.progress,
                        label = gestureHud.label,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .safeDrawingPadding()
                            .padding(start = horizontalMargin + 8.dp)
                    )
                }
                GestureHudKind.VOLUME -> {
                    VerticalGestureBarHud(
                        icon = if (gestureHud.progress <= 0.01f) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        progress = gestureHud.progress,
                        label = gestureHud.label,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .safeDrawingPadding()
                            .padding(end = horizontalMargin + 8.dp)
                    )
                }
                GestureHudKind.SEEK -> {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Text(
                            text = gestureHud.label,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                }
                GestureHudKind.PLAY_PAUSE -> {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (gestureHud.progress > 0.5f) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = gestureHud.label,
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }
                GestureHudKind.NONE -> Unit
            }
        }

        // Floating Status Pill (positioned cleanly above bottom controls, matching reference)
        statusBanner?.let { msg ->
            if (!isInPipMode) {
                Surface(
                    color = Color(0xCC1E2228),
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .safeDrawingPadding()
                        .padding(bottom = if (controlsVisible) 104.dp else 32.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_max_logo),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(msg, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Clean Centered Playback Error Card (replaces dead black screen on incomplete/corrupted files)
        playbackFailure?.let { failure ->
            if (!isInPipMode) {
                Surface(
                    color = Color(0xEB14181D),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (failure.isIncompleteFile) Color(0xFFFFB74D).copy(alpha = 0.45f)
                        else Color(0xFFEF5350).copy(alpha = 0.45f)
                    ),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(min = 260.dp, max = 420.dp)
                        .padding(horizontal = 24.dp)
                        .pointerInput(Unit) {
                            awaitEachGesture { awaitFirstDown(requireUnconsumed = false) }
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (failure.isIncompleteFile) Color(0xFFFFB74D).copy(alpha = 0.16f)
                                    else Color(0xFFEF5350).copy(alpha = 0.16f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (failure.isIncompleteFile) Icons.Default.DownloadForOffline else Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = if (failure.isIncompleteFile) Color(0xFFFFB74D) else Color(0xFFEF5350),
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Text(
                            text = failure.title,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = failure.message,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(4.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onClose,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                            ) {
                                Text("Back", color = Color.White, fontSize = 13.sp)
                            }

                            Button(
                                onClick = {
                                    playbackFailure = null
                                    triedAlternateUri = false
                                    disableMkvCuesSeek = false
                                    seekOnRebuildMs = 0L
                                    retryNonce += 1
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaxGreen,
                                    contentColor = Color.Black
                                )
                            ) {
                                Text("Retry", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }

                            if (currentIndex < mutableQueue.lastIndex) {
                                OutlinedButton(
                                    onClick = {
                                        playbackFailure = null
                                        seekOnRebuildMs = 0L
                                        currentIndex += 1
                                    },
                                    border = BorderStroke(1.dp, MaxGreen.copy(alpha = 0.60f))
                                ) {
                                    Text("Next", color = MaxGreen, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Persistent Paused Indicator when player is locked (never disappears until playback resumes or unlocked)
        AnimatedVisibility(
            visible = isLocked && !isPlayWhenReady && !isInPipMode && !showResumePrompt,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.70f),
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = "Paused",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = CircleShape
                ) {
                    Text(
                        text = "Paused • Double-tap to play",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Auto-hiding Lock Buttons Overlay (displayed at both Top-Right and Bottom-Left, same icon, no green tint)
        AnimatedVisibility(
            visible = isLocked && controlsVisible && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = horizontalMargin, vertical = 14.dp)
            ) {
                PlayerEdgeIconButton(
                    icon = Icons.Outlined.Lock,
                    contentDescription = "Unlock",
                    size = topActionSize,
                    iconSize = 22.dp,
                    onClick = {
                        isLocked = false
                        controlsVisible = true
                    },
                    modifier = Modifier.align(Alignment.TopEnd)
                )

                PlayerEdgeIconButton(
                    icon = Icons.Outlined.Lock,
                    contentDescription = "Unlock",
                    size = topActionSize,
                    iconSize = 22.dp,
                    onClick = {
                        isLocked = false
                        controlsVisible = true
                    },
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
        }

        // Independent, Resolution-Adaptive Compose Controls Overlay (unlocked state)
        if (controlsVisible && !isLocked && !isInPipMode) {
            run {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top Gradient Scrim + Unified Header & Quick Tools
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.82f), Color.Black.copy(alpha = 0.45f), Color.Transparent)
                                )
                            )
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                            .padding(horizontal = horizontalMargin, vertical = 6.dp)
                    ) {
                        // Slim Status Bar Strip aligned cleanly to the optical left/right rails
                        if (settings.showStatusBarInPlayback) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = opticalEdgeInset, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = currentClock,
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        Icons.Default.BatteryStd,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.88f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "$batteryPct%",
                                        color = Color.White.copy(alpha = 0.88f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        // Main Title & Uniform Header Action Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlayerEdgeIconButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                size = topActionSize,
                                iconSize = 22.dp,
                                onClick = onClose
                            )

                            Spacer(Modifier.width(4.dp))

                            Text(
                                text = title,
                                color = Color.White,
                                fontSize = if (isCompactPhone) 14.sp else 16.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            Spacer(Modifier.width(8.dp))

                            // Unified, optically balanced borderless Top-Right Action Bar
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (isCompactPhone) 2.dp else 4.dp)
                            ) {
                                // Borderless Decoder Toggle (HW+ / HW / SW)
                                Box(
                                    modifier = Modifier
                                        .height(topActionSize)
                                        .widthIn(min = topActionSize)
                                        .clip(CircleShape)
                                        .clickable {
                                            seekOnRebuildMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                            decoderMode = when (decoderMode) {
                                                DecoderMode.AUTO -> DecoderMode.SW
                                                DecoderMode.SW -> DecoderMode.HW
                                                DecoderMode.HW -> DecoderMode.AUTO
                                            }
                                            statusBanner = "Decoder: ${decoderMode.label}"
                                        }
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (decoderMode == DecoderMode.SW) "SW" else decoderMode.label,
                                        color = if (decoderMode == DecoderMode.SW) MaxGreen else Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }

                                // Optically balanced Audio Track icon (matches Subtitles & Queue visual weight)
                                Box(
                                    modifier = Modifier
                                        .size(topActionSize)
                                        .clip(CircleShape)
                                        .clickable { activeTrackDialog = C.TRACK_TYPE_AUDIO },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_audio_track),
                                        contentDescription = "Audio Track",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                TopHeaderIcon(
                                    icon = Icons.Outlined.Subtitles,
                                    contentDescription = "Subtitles",
                                    size = topActionSize,
                                    iconSize = 21.dp,
                                    onClick = { activeTrackDialog = C.TRACK_TYPE_TEXT }
                                )

                                if (isWide) {
                                    TopHeaderIcon(
                                        icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                                        contentDescription = "Now playing",
                                        size = topActionSize,
                                        iconSize = 22.dp,
                                        onClick = {
                                            controlsVisible = false
                                            toolsExpanded = false
                                            showQueueDialog = true
                                        }
                                    )
                                }

                                Box {
                                    TopHeaderIcon(
                                        icon = Icons.Default.MoreVert,
                                        contentDescription = "More",
                                        size = topActionSize,
                                        iconSize = 21.dp,
                                        onClick = { showOverflowMenu = true }
                                    )
                                    DropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false }
                                    ) {
                                        if (!isWide) {
                                            DropdownMenuItem(
                                                text = { Text("Now playing (${mutableQueue.size})") },
                                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, null) },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    controlsVisible = false
                                                    toolsExpanded = false
                                                    showQueueDialog = true
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Load external subtitle (.srt/.ass/.vtt)") },
                                            leadingIcon = { Icon(Icons.Default.FileOpen, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                subtitlePicker.launch(arrayOf("*/*"))
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Sleep timer") },
                                            leadingIcon = { Icon(Icons.Default.Bedtime, null) },
                                            onClick = { showOverflowMenu = false; showSleepDialog = true }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Media info") },
                                            leadingIcon = { Icon(Icons.Default.Info, null) },
                                            onClick = { showOverflowMenu = false; showMediaInfoDialog = true }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        // Uniform Circular Quick Tools Row aligned cleanly with the optical left rail
                        if (!toolsExpanded) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = opticalEdgeInset),
                                horizontalArrangement = Arrangement.spacedBy(if (isCompactPhone) 8.dp else 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val orientLocked = orientationMode == OrientationMode.LOCKED_LANDSCAPE ||
                                    orientationMode == OrientationMode.LOCKED_PORTRAIT
                                CircleToolButton(
                                    icon = orientationIcon(orientationMode),
                                    contentDescription = orientationMode.label,
                                    size = quickButtonSize,
                                    active = false,
                                    highlighted = orientLocked,
                                    onClick = { cycleOrientation() },
                                    onLongClick = { showOrientationDialog = true }
                                )
                                CircleToolButton(
                                    icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Mute",
                                    size = quickButtonSize,
                                    active = isMuted,
                                    onClick = {
                                        isMuted = !isMuted
                                        exoPlayer.volume = if (isMuted) 0f else 1f
                                    }
                                )
                                CirclePainterToolButton(
                                    painter = painterResource(id = R.drawable.ic_volume_boost),
                                    contentDescription = "Volume Boost",
                                    size = quickButtonSize,
                                    active = settings.volumeBoostEnabled,
                                    onClick = {
                                        val nextEnabled = !settings.volumeBoostEnabled
                                        onUpdateSettings(settings.copy(volumeBoostEnabled = nextEnabled))
                                        statusBanner = if (nextEnabled) "Volume Boost On" else "Volume Boost Off"
                                    }
                                )
                                CircleToolButton(
                                    icon = Icons.Default.Headphones,
                                    contentDescription = "Background Play",
                                    size = quickButtonSize,
                                    active = isBackgroundPlay,
                                    onClick = {
                                        isBackgroundPlay = !isBackgroundPlay
                                        onBackgroundPlayChanged(isBackgroundPlay)
                                        if (settings.rememberBackgroundPlay) {
                                            onUpdateSettings(settings.copy(savedBackgroundPlay = isBackgroundPlay))
                                        }
                                        statusBanner = if (isBackgroundPlay) "Background audio enabled" else "Background audio disabled"
                                    }
                                )
                                // Speed Circular Badge (same uniform diameter as every other tool)
                                Box(
                                    modifier = Modifier
                                        .size(quickButtonSize)
                                        .clip(CircleShape)
                                        .background(if (playbackSpeed != 1.0f) MaxGreen else Color.White.copy(alpha = 0.16f))
                                        .clickable(onClick = { cycleSpeed() }),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = formatSpeedLabel(playbackSpeed),
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                                // Expand Chevron (>) — exact same uniform diameter as every other tool
                                CircleToolButton(
                                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "More tools",
                                    size = quickButtonSize,
                                    active = false,
                                    onClick = { toolsExpanded = true }
                                )
                            }
                        } else {
                            // Expanded Grid/FlowRow aligned cleanly to the same optical rail
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = opticalEdgeInset, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(if (isCompactPhone) 8.dp else 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LabeledCircleTool(
                                    icon = Icons.Default.Sync,
                                    label = if (audioDelayMs == 0L) "Sync" else "${audioDelayMs}ms",
                                    size = quickButtonSize,
                                    active = audioDelayMs != 0L,
                                    onClick = { showAudioSyncDialog = true }
                                )
                                LabeledCircleTool(
                                    icon = Icons.Default.DarkMode,
                                    label = "Night Mode",
                                    size = quickButtonSize,
                                    active = isNightMode,
                                    onClick = { isNightMode = !isNightMode }
                                )
                                LabeledCircleTool(
                                    icon = Icons.Default.PictureInPictureAlt,
                                    label = "Pop-up",
                                    size = quickButtonSize,
                                    active = false,
                                    onClick = { enterPip() }
                                )
                                LabeledCircleTool(
                                    icon = Icons.Default.Equalizer,
                                    label = "Equalizer",
                                    size = quickButtonSize,
                                    active = settings.eqEnabled,
                                    onClick = {
                                        controlsVisible = false
                                        toolsExpanded = false
                                        showEqualizerDialog = true
                                    }
                                )
                                LabeledPainterCircleTool(
                                    painter = painterResource(id = R.drawable.ic_volume_boost),
                                    label = "Vol Boost",
                                    size = quickButtonSize,
                                    active = settings.volumeBoostEnabled,
                                    onClick = {
                                        val nextEnabled = !settings.volumeBoostEnabled
                                        onUpdateSettings(settings.copy(volumeBoostEnabled = nextEnabled))
                                        statusBanner = if (nextEnabled) "Volume Boost On" else "Volume Boost Off"
                                    }
                                )
                                LabeledCircleTool(
                                    icon = orientationIcon(orientationMode),
                                    label = orientationShortLabel(orientationMode),
                                    size = quickButtonSize,
                                    active = false,
                                    highlighted = orientationMode == OrientationMode.LOCKED_LANDSCAPE || orientationMode == OrientationMode.LOCKED_PORTRAIT,
                                    onClick = { cycleOrientation() },
                                    onLongClick = { showOrientationDialog = true }
                                )
                                LabeledCircleTool(
                                    icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    label = "Mute",
                                    size = quickButtonSize,
                                    active = isMuted,
                                    onClick = {
                                        isMuted = !isMuted
                                        exoPlayer.volume = if (isMuted) 0f else 1f
                                    }
                                )
                                LabeledCircleTool(
                                    icon = Icons.Default.Headphones,
                                    label = "BG Play",
                                    size = quickButtonSize,
                                    active = isBackgroundPlay,
                                    onClick = {
                                        isBackgroundPlay = !isBackgroundPlay
                                        onBackgroundPlayChanged(isBackgroundPlay)
                                        if (settings.rememberBackgroundPlay) {
                                            onUpdateSettings(settings.copy(savedBackgroundPlay = isBackgroundPlay))
                                        }
                                        statusBanner = if (isBackgroundPlay) "Background audio enabled" else "Background audio disabled"
                                    }
                                )
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(62.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(quickButtonSize)
                                            .clip(CircleShape)
                                            .background(if (playbackSpeed != 1.0f) MaxGreen else Color.White.copy(alpha = 0.16f))
                                            .clickable(onClick = { cycleSpeed() }),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = formatSpeedLabel(playbackSpeed),
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Speed",
                                        color = Color.White.copy(alpha = 0.9f),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                LabeledCircleTool(
                                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    label = "Less",
                                    size = quickButtonSize,
                                    active = false,
                                    onClick = { toolsExpanded = false }
                                )
                            }
                        }
                    }

                    // Floating Screenshot Camera Button aligned strictly to the right optical rail
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
                            .padding(end = horizontalMargin + opticalEdgeInset)
                            .size(quickButtonSize)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f))
                            .clickable(onClick = { takeScreenshot() }),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoCamera,
                            contentDescription = "Screenshot",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Bottom Gradient Scrim + Seekbar + Uniformly Aligned Transport Controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.85f))
                                )
                            )
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                            .padding(horizontal = horizontalMargin, vertical = 10.dp)
                    ) {
                        val displayPos = if (isScrubbing) scrubPositionMs else positionMs

                        // Seekbar Row aligned strictly to the left/right optical rails
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = opticalEdgeInset),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = MediaRepository.formatDuration(displayPos),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.widthIn(min = 40.dp)
                            )

                            val bufferedFrac = if (durationMs > 0L) {
                                (bufferedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            val scrubDeltaSec = (scrubPositionMs - scrubStartMs) / 1000L
                            val scrubPreviewLabel = if (isScrubbing && durationMs > 0L) {
                                val sign = if (scrubDeltaSec >= 0L) "+" else "-"
                                "${MediaRepository.formatDuration(scrubPositionMs)}  ($sign${abs(scrubDeltaSec)}s)"
                            } else ""

                            PlayerSeekBar(
                                value = if (durationMs > 0L) (displayPos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                                bufferedValue = bufferedFrac,
                                scrubPreviewLabel = scrubPreviewLabel,
                                onScrubStart = { frac ->
                                    scrubStartMs = positionMs
                                    isScrubbing = true
                                    scrubPositionMs = (frac * durationMs).toLong()
                                },
                                onScrubChange = { frac ->
                                    scrubPositionMs = (frac * durationMs).toLong()
                                },
                                onScrubEnd = {
                                    exoPlayer.seekTo(scrubPositionMs)
                                    positionMs = scrubPositionMs
                                    isScrubbing = false
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp)
                            )

                            Text(
                                text = MediaRepository.formatDuration(durationMs),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.End,
                                modifier = Modifier.widthIn(min = 40.dp)
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        // Uniform Transport Controls Row (Left Lock & Right Aspect Ratio share exact 40.dp rail with Top Bar)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left Anchor: Lock button
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                PlayerEdgeIconButton(
                                    icon = Icons.Outlined.LockOpen,
                                    contentDescription = "Lock",
                                    size = topActionSize,
                                    iconSize = 22.dp,
                                    onClick = { isLocked = true; controlsVisible = true }
                                )
                            }

                            // Center Transport Group
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (isWide) 14.dp else 10.dp)
                            ) {
                                if (isWide) {
                                    PlayerEdgeIconButton(
                                        icon = Icons.Default.Replay10,
                                        contentDescription = "Rewind",
                                        size = 42.dp,
                                        iconSize = 24.dp,
                                        onClick = { performRelativeSeek(forward = false) }
                                    )
                                }

                                PlayerEdgeIconButton(
                                    icon = Icons.Default.SkipPrevious,
                                    contentDescription = "Previous",
                                    size = 42.dp,
                                    iconSize = 26.dp,
                                    enabled = currentIndex > 0,
                                    tint = if (currentIndex > 0) Color.White else Color.White.copy(alpha = 0.35f),
                                    onClick = {
                                        seekOnRebuildMs = 0L
                                        currentIndex -= 1
                                    }
                                )

                                // Clean circular outlined Play / Pause button
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .border(1.8.dp, Color.White, CircleShape)
                                        .background(Color.Black.copy(alpha = 0.35f))
                                        .clickable {
                                            if (playbackFailure != null) {
                                                playbackFailure = null
                                                triedAlternateUri = false
                                                disableMkvCuesSeek = false
                                                seekOnRebuildMs = 0L
                                                retryNonce += 1
                                            } else if (exoPlayer.isPlaying) {
                                                exoPlayer.pause()
                                            } else {
                                                exoPlayer.play()
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play/Pause",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }

                                PlayerEdgeIconButton(
                                    icon = Icons.Default.SkipNext,
                                    contentDescription = "Next",
                                    size = 42.dp,
                                    iconSize = 26.dp,
                                    enabled = currentIndex < mutableQueue.lastIndex,
                                    tint = if (currentIndex < mutableQueue.lastIndex) Color.White else Color.White.copy(alpha = 0.35f),
                                    onClick = {
                                        seekOnRebuildMs = 0L
                                        currentIndex += 1
                                    }
                                )

                                if (isWide) {
                                    PlayerEdgeIconButton(
                                        icon = Icons.Default.Forward10,
                                        contentDescription = "Forward",
                                        size = 42.dp,
                                        iconSize = 24.dp,
                                        onClick = { performRelativeSeek(forward = true) }
                                    )
                                }
                            }

                            // Right Anchor: Aspect Ratio
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                PlayerEdgeIconButton(
                                    icon = Icons.Default.AspectRatio,
                                    contentDescription = "Aspect Ratio",
                                    size = topActionSize,
                                    iconSize = 22.dp,
                                    onClick = {
                                        if (settings.tapRatioDirect) {
                                            resizeMode = when (resizeMode) {
                                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                            }
                                            if (settings.rememberRatio) {
                                                onUpdateSettings(settings.copy(savedResizeMode = resizeMode))
                                            }
                                            statusBanner = when (resizeMode) {
                                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Aspect: Crop / Zoom"
                                                AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Aspect: Stretch"
                                                else -> "Aspect: Fit"
                                            }
                                        } else {
                                            showAspectDialog = true
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Now Playing Queue Drawer (Right-side drawer in landscape/wide, Bottom sheet in portrait)
        if (showQueueDialog && !isInPipMode) {
            NowPlayingQueuePanel(
                items = mutableQueue,
                currentIndex = currentIndex,
                isSidePanel = isWide,
                onSelectIndex = { idx ->
                    if (idx in mutableQueue.indices) {
                        if (idx != currentIndex) {
                            seekOnRebuildMs = 0L
                            currentIndex = idx
                        }
                        showQueueDialog = false
                    }
                },
                onRemoveIndex = { idx ->
                    if (idx in mutableQueue.indices) {
                        if (mutableQueue.size <= 1) {
                            showQueueDialog = false
                            onClose()
                        } else {
                            val updated = mutableQueue.toMutableList().apply { removeAt(idx) }
                            val newCurrent = when {
                                idx < currentIndex -> currentIndex - 1
                                idx == currentIndex -> currentIndex.coerceAtMost(updated.lastIndex)
                                else -> currentIndex
                            }
                            if (idx == currentIndex) seekOnRebuildMs = 0L
                            mutableQueue = updated
                            currentIndex = newCurrent
                        }
                    }
                },
                onMoveItem = { from, to ->
                    if (from in mutableQueue.indices && to in mutableQueue.indices && from != to) {
                        val updated = mutableQueue.toMutableList()
                        val moved = updated.removeAt(from)
                        updated.add(to, moved)
                        val newCurrent = when {
                            currentIndex == from -> to
                            from < currentIndex && to >= currentIndex -> currentIndex - 1
                            from > currentIndex && to <= currentIndex -> currentIndex + 1
                            else -> currentIndex
                        }
                        mutableQueue = updated
                        currentIndex = newCurrent
                    }
                },
                onMoveSelectedBlock = { selectedIndices, moveUp ->
                    val sorted = selectedIndices.filter { it in mutableQueue.indices }.sorted()
                    if (sorted.isEmpty()) {
                        selectedIndices
                    } else {
                        val playingId = mutableQueue.getOrNull(currentIndex)?.queueId
                        val updated = mutableQueue.toMutableList()
                        val newSelected = mutableSetOf<Int>()
                        if (moveUp) {
                            for (i in sorted) {
                                if (i > 0 && (i - 1) !in newSelected) {
                                    val tmp = updated[i - 1]
                                    updated[i - 1] = updated[i]
                                    updated[i] = tmp
                                    newSelected.add(i - 1)
                                } else {
                                    newSelected.add(i)
                                }
                            }
                        } else {
                            for (i in sorted.reversed()) {
                                if (i < updated.lastIndex && (i + 1) !in newSelected) {
                                    val tmp = updated[i + 1]
                                    updated[i + 1] = updated[i]
                                    updated[i] = tmp
                                    newSelected.add(i + 1)
                                } else {
                                    newSelected.add(i)
                                }
                            }
                        }
                        mutableQueue = updated
                        if (playingId != null) {
                            val trackedIdx = updated.indexOfFirst { it.queueId == playingId }
                            if (trackedIdx >= 0) currentIndex = trackedIdx
                        }
                        newSelected
                    }
                },
                onClose = { showQueueDialog = false }
            )
        }

        // Full Equalizer Panel (Right-side drawer in landscape/wide, Full-screen in portrait)
        if (showEqualizerDialog && !isInPipMode) {
            EqualizerPanel(
                settings = settings,
                isSidePanel = isWide,
                onUpdateSettings = onUpdateSettings,
                onClose = { showEqualizerDialog = false }
            )
        }
    }

    // Resume Prompt with "Remember my choice" option (default stays Ask every time)
    if (showResumePrompt) {
        AlertDialog(
            onDismissRequest = {
                showResumePrompt = false
                exoPlayer.play()
            },
            title = { Text("Resume Playback?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Continue from ${MediaRepository.formatDuration(pendingResumeMs)}?")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { rememberResumeChoice = !rememberResumeChoice },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = rememberResumeChoice,
                            onCheckedChange = { rememberResumeChoice = it },
                            colors = CheckboxDefaults.colors(checkedColor = MaxGreen)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Remember my choice",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (rememberResumeChoice) {
                        onUpdateSettings(settings.copy(resumeMode = ResumeMode.AUTO_RESUME))
                    }
                    exoPlayer.seekTo(pendingResumeMs)
                    exoPlayer.play()
                    showResumePrompt = false
                }) { Text("Resume", color = MaxGreen) }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (rememberResumeChoice) {
                        onUpdateSettings(settings.copy(resumeMode = ResumeMode.START_OVER))
                    }
                    exoPlayer.seekTo(0L)
                    exoPlayer.play()
                    showResumePrompt = false
                }) { Text("Start Over") }
            }
        )
    }

    // Screen Orientation Picker Dialog (all 5 modes including Locked horizontal & Locked vertical)
    if (showOrientationDialog) {
        AlertDialog(
            onDismissRequest = { showOrientationDialog = false },
            title = { Text("Screen orientation") },
            text = {
                Column {
                    OrientationMode.entries.forEach { mode ->
                        val selected = orientationMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    applyOrientationMode(mode)
                                    showOrientationDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    applyOrientationMode(mode)
                                    showOrientationDialog = false
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = MaxGreen)
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = orientationIcon(mode),
                                contentDescription = null,
                                tint = if (selected) MaxGreen else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = mode.label,
                                color = if (selected) MaxGreen else Color.White,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOrientationDialog = false }) { Text("Close") }
            }
        )
    }

    // Aspect Ratio Menu Dialog
    if (showAspectDialog) {
        val options = listOf(
            AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Crop / Zoom",
            AspectRatioFrameLayout.RESIZE_MODE_FILL to "Stretch",
            AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH to "Fit Width",
            AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT to "Fit Height"
        )
        AlertDialog(
            onDismissRequest = { showAspectDialog = false },
            title = { Text("Aspect Ratio") },
            text = {
                Column {
                    options.forEach { (mode, label) ->
                        TextButton(onClick = {
                            resizeMode = mode
                            if (settings.rememberRatio) onUpdateSettings(settings.copy(savedResizeMode = mode))
                            showAspectDialog = false
                        }) {
                            Text(label, color = if (resizeMode == mode) MaxGreen else Color.White)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAspectDialog = false }) { Text("Close") } }
        )
    }

    // Sleep Timer Dialog
    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text("Sleep Timer") },
            text = {
                Column {
                    listOf(0 to "Off", 15 to "15 minutes", 30 to "30 minutes", 60 to "60 minutes").forEach { (mins, label) ->
                        TextButton(onClick = {
                            sleepTimerEndMs = if (mins == 0) null else System.currentTimeMillis() + mins * 60_000L
                            statusBanner = if (mins == 0) "Sleep timer off" else "Sleep timer set: $label"
                            showSleepDialog = false
                        }) { Text(label) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleepDialog = false }) { Text("Close") } }
        )
    }

    // Media Info Dialog
    if (showMediaInfoDialog) {
        val vf = exoPlayer.videoFormat
        val af = exoPlayer.audioFormat
        AlertDialog(
            onDismissRequest = { showMediaInfoDialog = false },
            title = { Text("Media Info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Title: $title", style = MaterialTheme.typography.bodySmall)
                    Text("Decoder: ${decoderMode.label}", style = MaterialTheme.typography.bodySmall)
                    Text("Video: ${vf?.sampleMimeType ?: "Unknown"} (${vf?.width ?: 0}x${vf?.height ?: 0})", style = MaterialTheme.typography.bodySmall)
                    Text("Audio: ${af?.sampleMimeType ?: "Unknown"} (${af?.channelCount ?: 0}ch, ${af?.sampleRate ?: 0} Hz)", style = MaterialTheme.typography.bodySmall)
                    Text("A/V Sync Offset: ${audioDelayMs} ms", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showMediaInfoDialog = false }) { Text("Close") } }
        )
    }

    // Audio Sync / Delay Dialog
    if (showAudioSyncDialog) {
        AlertDialog(
            onDismissRequest = { showAudioSyncDialog = false },
            title = { Text("Audio / Video Sync") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "If audio plays ahead of video, increase positive delay (+ms). If audio lags behind video, use negative offset (-ms).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Offset: ${if (audioDelayMs >= 0) "+" else ""}$audioDelayMs ms",
                        color = MaxGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Slider(
                        value = audioDelayMs.toFloat(),
                        onValueChange = { raw ->
                            val snapped = ((raw / 50f).roundToInt() * 50L).coerceIn(-2000L, 2000L)
                            val wasZero = audioDelayMs == 0L
                            val isNowZero = snapped == 0L
                            if (wasZero != isNowZero) {
                                seekOnRebuildMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                            }
                            audioDelayMs = snapped
                            audioOffsetUs.set(snapped * 1000L)
                        },
                        valueRange = -2000f..2000f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            if (audioDelayMs != 0L) seekOnRebuildMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                            audioDelayMs = 0L
                            audioOffsetUs.set(0L)
                        }) { Text("Reset 0ms") }
                        OutlinedButton(onClick = {
                            exoPlayer.seekTo(exoPlayer.currentPosition)
                            statusBanner = "A/V Clocks Re-Synced"
                        }) { Text("Re-Sync Clock") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioSyncDialog = false }) { Text("Done") }
            }
        )
    }



    // Audio / Subtitle Track Selector
    activeTrackDialog?.let { trackType ->
        val groups = exoPlayer.currentTracks.groups.filter { it.type == trackType }
        AlertDialog(
            onDismissRequest = { activeTrackDialog = null },
            title = { Text(if (trackType == C.TRACK_TYPE_AUDIO) "Audio Tracks" else "Subtitles") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    if (trackType == C.TRACK_TYPE_TEXT) {
                        item {
                            TextButton(onClick = {
                                activeTrackDialog = null
                                subtitlePicker.launch(arrayOf("*/*"))
                            }) { Text("+ Load External Subtitle (.srt / .ass / .vtt)", color = MaxGreen) }
                        }
                        item {
                            TextButton(onClick = {
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                    .build()
                                currentCues = emptyList()
                                activeTrackDialog = null
                            }) { Text("Disable Subtitles") }
                        }
                    }
                    if (groups.isEmpty()) {
                        item { Text("No embedded tracks found in this video.") }
                    } else {
                        items(groups) { group ->
                            val format = group.getTrackFormat(0)
                            val label = listOfNotNull(format.label, format.language)
                                .joinToString(" • ")
                                .ifBlank { "Track ${groups.indexOf(group) + 1}" }
                            TextButton(onClick = {
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(trackType, false)
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
                                    .build()
                                activeTrackDialog = null
                            }) {
                                Text(label, color = if (group.isSelected) MaxGreen else Color.White)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeTrackDialog = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun PlayerEdgeIconButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.White
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun TopHeaderIcon(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    iconSize: Dp = 21.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun CirclePainterToolButton(
    painter: Painter,
    contentDescription: String,
    size: Dp,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (active) MaxGreen else Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun LabeledPainterCircleTool(
    painter: Painter,
    label: String,
    size: Dp,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(62.dp)
    ) {
        CirclePainterToolButton(
            painter = painter,
            contentDescription = label,
            size = size,
            active = active,
            onClick = onClick
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = if (active) MaxGreen else Color.White.copy(alpha = 0.9f),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@kotlin.OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CircleToolButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    active: Boolean,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val bgColor = when {
        active -> MaxGreen
        highlighted -> MaxGreen.copy(alpha = 0.24f)
        else -> Color.White.copy(alpha = 0.16f)
    }
    val iconTint = if (highlighted && !active) MaxGreen else Color.White

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun LabeledCircleTool(
    icon: ImageVector,
    label: String,
    size: Dp,
    active: Boolean,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(62.dp)
    ) {
        CircleToolButton(
            icon = icon,
            contentDescription = label,
            size = size,
            active = active,
            highlighted = highlighted,
            onClick = onClick,
            onLongClick = onLongClick
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = if (active || highlighted) MaxGreen else Color.White.copy(alpha = 0.9f),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun VerticalGestureBarHud(
    icon: ImageVector,
    progress: Float,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.Black.copy(alpha = 0.72f),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaxGreen,
                modifier = Modifier.size(20.dp)
            )
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(110.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.25f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(progress.coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaxGreen)
                )
            }
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun PlayerSeekBar(
    value: Float,
    bufferedValue: Float = 0f,
    scrubPreviewLabel: String = "",
    onScrubStart: (Float) -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf(false) }
    val latestOnScrubStart by rememberUpdatedState(onScrubStart)
    val latestOnScrubChange by rememberUpdatedState(onScrubChange)
    val latestOnScrubEnd by rememberUpdatedState(onScrubEnd)

    val animatedTrackHeight by animateDpAsState(
        targetValue = if (dragging) 7.5.dp else 4.5.dp,
        label = "seekTrackHeight"
    )
    val animatedCursorHeight by animateDpAsState(
        targetValue = if (dragging) 22.dp else 16.dp,
        label = "seekCursorHeight"
    )
    val animatedCursorWidth by animateDpAsState(
        targetValue = if (dragging) 4.5.dp else 3.5.dp,
        label = "seekCursorWidth"
    )

    BoxWithConstraints(
        modifier = modifier
            .height(34.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Consume down immediately so parent screen swipe/2x-hold never fires during seekbar scrub
                    down.consume()
                    dragging = true
                    val startFrac = (down.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    latestOnScrubStart(startFrac)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            latestOnScrubChange(frac)
                        }
                    } finally {
                        dragging = false
                        latestOnScrubEnd()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val clampedValue = value.coerceIn(0f, 1f)
        val clampedBuffered = bufferedValue.coerceIn(0f, 1f)

        // Floating Scrub Time & Delta Preview Pill directly above the active cursor
        if (dragging && scrubPreviewLabel.isNotEmpty()) {
            val pillHalfW = 58.dp
            val rawCenterX = maxWidth * clampedValue
            val clampedOffsetX = (rawCenterX - pillHalfW).coerceIn(0.dp, (maxWidth - pillHalfW * 2).coerceAtLeast(0.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .offset(x = clampedOffsetX, y = (-38).dp)
            ) {
                Surface(
                    color = Color(0xE60E1318),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaxGreen.copy(alpha = 0.70f))
                ) {
                    Text(
                        text = scrubPreviewLabel,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Precision Split-Gap Emerald Gradient Capsule + Vertical Glowing Cursor
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerY = size.height / 2f
            val trackH = animatedTrackHeight.toPx()
            val trackR = CornerRadius(trackH / 2f, trackH / 2f)
            val cursorW = animatedCursorWidth.toPx()
            val cursorH = animatedCursorHeight.toPx()
            val cursorR = CornerRadius(cursorW / 2f, cursorW / 2f)
            val gap = 4.dp.toPx()

            val padX = cursorW / 2f + 2.dp.toPx()
            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
            val cursorCenterX = padX + usableW * clampedValue
            val topTrackY = centerY - trackH / 2f

            // 1. Right segment (Inactive track + buffered rail, cleanly split after the cursor gap)
            val rightStart = (cursorCenterX + cursorW / 2f + gap).coerceAtMost(size.width - padX)
            val rightEnd = size.width - padX
            val rightWidth = (rightEnd - rightStart).coerceAtLeast(0f)
            if (rightWidth > 1f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.20f),
                    topLeft = Offset(rightStart, topTrackY),
                    size = Size(rightWidth, trackH),
                    cornerRadius = trackR
                )

                val bufferedX = padX + usableW * clampedBuffered
                val bufferedW = (bufferedX - rightStart).coerceIn(0f, rightWidth)
                if (bufferedW > 1f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.36f),
                        topLeft = Offset(rightStart, topTrackY),
                        size = Size(bufferedW, trackH),
                        cornerRadius = trackR
                    )
                }
            }

            // 2. Left segment (Active emerald-to-mint gradient capsule, cleanly split before cursor gap)
            val leftStart = padX
            val leftEnd = (cursorCenterX - cursorW / 2f - gap).coerceAtLeast(leftStart)
            val leftWidth = (leftEnd - leftStart).coerceAtLeast(0f)
            if (leftWidth > 1f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF16A34A), MaxGreen, Color(0xFF34F598)),
                        startX = leftStart,
                        endX = leftEnd
                    ),
                    topLeft = Offset(leftStart, topTrackY),
                    size = Size(leftWidth, trackH),
                    cornerRadius = trackR
                )
            }

            // 3. Subtle quarter-interval guide dots while actively scrubbing
            if (dragging) {
                val dotRadius = 1.6.dp.toPx()
                for (q in 1..3) {
                    val tickX = padX + usableW * (q * 0.25f)
                    if (abs(tickX - cursorCenterX) > cursorW + gap + 4.dp.toPx()) {
                        drawCircle(
                            color = if (tickX < cursorCenterX) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.45f),
                            radius = dotRadius,
                            center = Offset(tickX, centerY)
                        )
                    }
                }
            }

            // 4. Soft emerald glow halo behind vertical cursor while scrubbing
            if (dragging) {
                drawRoundRect(
                    color = MaxGreen.copy(alpha = 0.35f),
                    topLeft = Offset(cursorCenterX - cursorW * 1.15f, centerY - cursorH / 2f - 2.dp.toPx()),
                    size = Size(cursorW * 2.3f, cursorH + 4.dp.toPx()),
                    cornerRadius = CornerRadius(cursorW, cursorW)
                )
            }

            // 5. Crisp Vertical Precision Pill Cursor
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(cursorCenterX - cursorW / 2f, centerY - cursorH / 2f),
                size = Size(cursorW, cursorH),
                cornerRadius = cursorR
            )
        }
    }
}
