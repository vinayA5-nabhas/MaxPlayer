package com.maxplayer.app.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.ContentValues
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Rational
import android.util.TypedValue
import android.view.PixelCopy
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.maxplayer.app.data.*
import com.maxplayer.app.player.SyncRenderersFactory
import com.maxplayer.app.ui.theme.MaxGreen
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    queue: List<Pair<Uri, String>>,
    initialIndex: Int,
    settings: AppSettings,
    savedResumeMs: Long,
    isInPipMode: Boolean,
    onSavePosition: (String, Long, Long) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onBackgroundPlayChanged: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val haptic = LocalHapticFeedback.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var currentIndex by remember { mutableIntStateOf(initialIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))) }
    val currentEntry = queue.getOrElse(currentIndex) { queue.first() }
    val mediaUri = currentEntry.first
    val title = currentEntry.second

    var decoderMode by remember { mutableStateOf(settings.defaultDecoder) }
    var audioDelayMs by remember { mutableLongStateOf(0L) }
    val audioOffsetUs = remember { AtomicLong(0L) }
    val useSyncEngine = audioDelayMs != 0L
    var externalSubtitleUri by remember(mediaUri) { mutableStateOf<Uri?>(null) }

    var isPlaying by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var isNightMode by remember { mutableStateOf(false) }
    var isMirrored by remember { mutableStateOf(false) }
    var isBackgroundPlay by remember {
        mutableStateOf(if (settings.rememberBackgroundPlay) settings.savedBackgroundPlay else false)
    }
    var playbackSpeed by remember { mutableFloatStateOf(if (settings.rememberSpeed) settings.savedSpeed else 1.0f) }
    var isBoostedSpeed by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(if (settings.rememberRatio) settings.savedResizeMode else AspectRatioFrameLayout.RESIZE_MODE_FIT) }

    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var seekOnRebuildMs by remember {
        mutableLongStateOf(
            if (settings.resumeMode == ResumeMode.AUTO_RESUME && savedResumeMs > 2000L) savedResumeMs else 0L
        )
    }
    var showResumePrompt by remember {
        mutableStateOf(settings.resumeMode == ResumeMode.ASK && savedResumeMs > 3000L)
    }

    // A-B Repeat & Sleep Timer
    var abPointA by remember { mutableStateOf<Long?>(null) }
    var abPointB by remember { mutableStateOf<Long?>(null) }
    var sleepTimerEndMs by remember { mutableStateOf<Long?>(null) }

    // Dialog & HUD states
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var gestureHud by remember { mutableStateOf<String?>(null) }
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

    // Apply orientation preference & remembered brightness
    LaunchedEffect(Unit) {
        onBackgroundPlayChanged(isBackgroundPlay)
        when (settings.orientationMode) {
            OrientationMode.LANDSCAPE -> activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OrientationMode.PORTRAIT -> activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            OrientationMode.AUTO -> Unit
        }
        if (settings.rememberBrightness && settings.savedBrightness in 0.05f..1f) {
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = settings.savedBrightness
                win.attributes = lp
            }
        }
    }

    // Immersive full-screen mode & clean restore
    DisposableEffect(Unit) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            onBackgroundPlayChanged(false)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = -1f
                win.attributes = lp
                WindowCompat.getInsetsController(win, win.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Build ExoPlayer with NextLib FFmpeg/libass OR SyncRenderersFactory when audio delay is active
    val exoPlayer = remember(mediaUri, decoderMode, useSyncEngine, externalSubtitleUri) {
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

        val mediaItemBuilder = MediaItem.Builder().setUri(mediaUri)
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
            .build().apply {
                val trackParams = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !settings.subtitlesEnabled && externalSubtitleUri == null)
                    .apply {
                        if (settings.preferredAudioLang.isNotBlank()) {
                            setPreferredAudioLanguage(settings.preferredAudioLang)
                        }
                        if (settings.preferredSubtitleLang.isNotBlank() && externalSubtitleUri == null) {
                            setPreferredTextLanguage(settings.preferredSubtitleLang)
                        }
                    }
                    .build()
                trackSelectionParameters = trackParams
                setMediaItem(mediaItemBuilder.build())
                setPlaybackSpeed(playbackSpeed)
                volume = if (isMuted) 0f else 1f
                if (seekOnRebuildMs > 0L) seekTo(seekOnRebuildMs)
                playWhenReady = true
                prepare()
            }
    }

    // Listeners: error auto-recovery, severe frame-drop auto-fallback to SW FFmpeg, auto-play next
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && settings.autoPlayNext && currentIndex < queue.lastIndex) {
                    seekOnRebuildMs = 0L
                    abPointA = null
                    abPointB = null
                    currentIndex += 1
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (decoderMode != DecoderMode.SW) {
                    seekOnRebuildMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    statusBanner = "Hardware decoder failed — switched to SW (FFmpeg)"
                    decoderMode = DecoderMode.SW
                } else {
                    statusBanner = "Playback error: ${error.errorCodeName}"
                }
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

    // Poll seekbar, A-B Repeat loop, Sleep Timer, and status bar clock/battery
    LaunchedEffect(exoPlayer, abPointA, abPointB, sleepTimerEndMs) {
        val clockFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            currentClock = clockFormat.format(Date())
            batteryPct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)

            val pointA = abPointA
            val pointB = abPointB
            if (pointA != null && pointB != null && pointB > pointA && positionMs >= pointB) {
                exoPlayer.seekTo(pointA)
            }

            val endAt = sleepTimerEndMs
            if (endAt != null && System.currentTimeMillis() >= endAt) {
                exoPlayer.pause()
                sleepTimerEndMs = null
                statusBanner = "Sleep timer paused playback"
            }

            delay(350)
        }
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(3000)
            statusBanner = null
        }
    }

    LaunchedEffect(gestureHud) {
        if (gestureHud != null) {
            delay(1200)
            gestureHud = null
        }
    }

    fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                activity.enterPictureInPictureMode(params)
            }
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isLocked, settings.doubleTapSeek, settings.seekIntervalSec, settings.longPressSpeed) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        if (!isLocked && settings.doubleTapSeek) {
                            val deltaMs = settings.seekIntervalSec * 1000L
                            if (offset.x < size.width / 2f) {
                                exoPlayer.seekTo((exoPlayer.currentPosition - deltaMs).coerceAtLeast(0L))
                                gestureHud = "-${settings.seekIntervalSec}s"
                            } else {
                                exoPlayer.seekTo(exoPlayer.currentPosition + deltaMs)
                                gestureHud = "+${settings.seekIntervalSec}s"
                            }
                        }
                    },
                    onLongPress = {
                        if (!isLocked) {
                            isBoostedSpeed = true
                            if (settings.longPressVibration) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            exoPlayer.setPlaybackSpeed(settings.longPressSpeed)
                        }
                    },
                    onPress = {
                        tryAwaitRelease()
                        if (isBoostedSpeed) {
                            isBoostedSpeed = false
                            exoPlayer.setPlaybackSpeed(playbackSpeed)
                        }
                    }
                )
            }
            .pointerInput(isLocked) {
                var dragMode = 0
                var startX = 0f
                var seekDeltaMs = 0L
                detectDragGestures(
                    onDragStart = { start ->
                        dragMode = 0
                        startX = start.x
                        seekDeltaMs = 0L
                    },
                    onDragEnd = {
                        if (dragMode == 1 && seekDeltaMs != 0L && !isLocked) {
                            exoPlayer.seekTo((exoPlayer.currentPosition + seekDeltaMs).coerceAtLeast(0L))
                        }
                        dragMode = 0
                    },
                    onDrag = { _, dragAmount ->
                        if (isLocked) return@detectDragGestures
                        if (dragMode == 0) {
                            dragMode = if (abs(dragAmount.x) > abs(dragAmount.y)) {
                                1
                            } else if (startX < size.width / 2f) {
                                2
                            } else {
                                3
                            }
                        }
                        when (dragMode) {
                            1 -> {
                                seekDeltaMs += (dragAmount.x * 80L).toLong()
                                val target = (exoPlayer.currentPosition + seekDeltaMs).coerceAtLeast(0L)
                                val sign = if (seekDeltaMs >= 0) "+" else "-"
                                gestureHud = "${MediaRepository.formatDuration(target)} ($sign${abs(seekDeltaMs / 1000)}s)"
                            }
                            2 -> {
                                brightness = (brightness - dragAmount.y / size.height).coerceIn(0.05f, 1.0f)
                                activity?.window?.let { win ->
                                    val lp = win.attributes
                                    lp.screenBrightness = brightness
                                    win.attributes = lp
                                }
                                if (settings.rememberBrightness) {
                                    onUpdateSettings(settings.copy(savedBrightness = brightness))
                                }
                                gestureHud = "Brightness ${(brightness * 100).roundToInt()}%"
                            }
                            3 -> {
                                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                val deltaStep = if (dragAmount.y < -12f) 1 else if (dragAmount.y > 12f) -1 else 0
                                if (deltaStep != 0) {
                                    val newVol = (curVol + deltaStep).coerceIn(0, maxVol)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
                                    gestureHud = "Volume ${(newVol * 100 / maxVol)}%"
                                }
                            }
                        }
                    }
                )
            }
    ) {
        // Isolated Video Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                view.player = exoPlayer
                view.resizeMode = resizeMode
                view.subtitleView?.let { sub ->
                    sub.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, settings.subtitleTextSizeSp)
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
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { scaleX = if (isMirrored) -1f else 1f }
        )

        // Night Mode warm dimming overlay
        if (isNightMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66221400))
            )
        }

        // 2x Boost Badge
        if (isBoostedSpeed && !isInPipMode) {
            Surface(
                color = Color.Black.copy(alpha = 0.75f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 42.dp)
            ) {
                Text(
                    "${settings.longPressSpeed}x Speed Boost",
                    color = MaxGreen,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        // Gesture HUD
        gestureHud?.let { hud ->
            if (!isInPipMode) {
                Surface(
                    color = Color.Black.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(
                        hud,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Status Banner
        statusBanner?.let { msg ->
            if (!isInPipMode) {
                Surface(
                    color = Color.Black.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 80.dp)
                ) {
                    Text(msg, color = Color.White, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                }
            }
        }

        // Independent Compose Controls Overlay (never hidden/broken by bad video streams)
        if (controlsVisible && !isInPipMode) {
            if (isLocked) {
                IconButton(
                    onClick = { isLocked = false },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(24.dp)
                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = "Unlock", tint = MaxGreen)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Bar + Expandable Quick Actions
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onClose) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                            Text(
                                text = title,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (settings.showStatusBarInPlayback) {
                                Text(
                                    "$currentClock  $batteryPct%",
                                    color = Color.LightGray,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                            TextButton(onClick = {
                                seekOnRebuildMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                decoderMode = when (decoderMode) {
                                    DecoderMode.AUTO -> DecoderMode.SW
                                    DecoderMode.SW -> DecoderMode.HW
                                    DecoderMode.HW -> DecoderMode.AUTO
                                }
                                statusBanner = "Decoder: ${decoderMode.label}"
                            }) {
                                Text(decoderMode.label, color = MaxGreen, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = { activeTrackDialog = C.TRACK_TYPE_AUDIO }) {
                                Icon(Icons.Default.Audiotrack, contentDescription = "Audio Track", tint = Color.White)
                            }
                            IconButton(onClick = { activeTrackDialog = C.TRACK_TYPE_TEXT }) {
                                Icon(Icons.Default.Subtitles, contentDescription = "Subtitles", tint = Color.White)
                            }
                            IconButton(onClick = { showQueueDialog = true }) {
                                Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = "Queue", tint = Color.White)
                            }
                            Box {
                                IconButton(onClick = { showOverflowMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "More", tint = Color.White)
                                }
                                DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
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

                        // Quick Actions Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QuickPill(
                                icon = Icons.Default.Sync,
                                label = if (audioDelayMs == 0L) "Sync" else "${audioDelayMs}ms",
                                active = audioDelayMs != 0L,
                                onClick = { showAudioSyncDialog = true }
                            )
                            QuickPill(
                                icon = Icons.Default.DarkMode,
                                label = "Night",
                                active = isNightMode,
                                onClick = { isNightMode = !isNightMode }
                            )
                            QuickPill(
                                icon = Icons.Default.Repeat,
                                label = when {
                                    abPointA == null -> "A-B"
                                    abPointB == null -> "Set B"
                                    else -> "Loop On"
                                },
                                active = abPointA != null,
                                onClick = {
                                    when {
                                        abPointA == null -> {
                                            abPointA = exoPlayer.currentPosition
                                            statusBanner = "A-B Repeat: Point A set"
                                        }
                                        abPointB == null -> {
                                            abPointB = exoPlayer.currentPosition
                                            statusBanner = "A-B Repeat: Looping active"
                                        }
                                        else -> {
                                            abPointA = null
                                            abPointB = null
                                            statusBanner = "A-B Repeat cleared"
                                        }
                                    }
                                }
                            )
                            QuickPill(
                                icon = Icons.Default.PictureInPictureAlt,
                                label = "Pop-up",
                                active = false,
                                onClick = { enterPip() }
                            )
                            QuickPill(
                                icon = Icons.Default.Equalizer,
                                label = "EQ",
                                active = false,
                                onClick = { showEqualizerDialog = true }
                            )
                            QuickPill(
                                icon = Icons.Default.Flip,
                                label = "Mirror",
                                active = isMirrored,
                                onClick = { isMirrored = !isMirrored }
                            )
                            QuickPill(
                                icon = Icons.Default.ScreenRotation,
                                label = "Rotate",
                                active = false,
                                onClick = {
                                    activity?.requestedOrientation =
                                        if (activity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
                                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                        } else {
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                        }
                                }
                            )
                            QuickPill(
                                icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                label = "Mute",
                                active = isMuted,
                                onClick = {
                                    isMuted = !isMuted
                                    exoPlayer.volume = if (isMuted) 0f else 1f
                                }
                            )
                            QuickPill(
                                icon = Icons.Default.Headphones,
                                label = "BG Play",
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
                            QuickPill(
                                icon = Icons.Default.Speed,
                                label = "${playbackSpeed}x",
                                active = playbackSpeed != 1.0f,
                                onClick = {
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
                            )
                            QuickPill(
                                icon = Icons.Default.PhotoCamera,
                                label = "Shot",
                                active = false,
                                onClick = { takeScreenshot() }
                            )
                        }
                    }

                    // Bottom Seekbar & Transport Controls
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(MediaRepository.formatDuration(positionMs), color = Color.White, fontSize = 13.sp)
                            Slider(
                                value = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                                onValueChange = { frac ->
                                    val target = (frac * durationMs).toLong()
                                    positionMs = target
                                    exoPlayer.seekTo(target)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp),
                                colors = SliderDefaults.colors(thumbColor = MaxGreen, activeTrackColor = MaxGreen)
                            )
                            Text(MediaRepository.formatDuration(durationMs), color = Color.White, fontSize = 13.sp)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { isLocked = true }) {
                                Icon(Icons.Default.LockOpen, contentDescription = "Lock", tint = Color.White)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        exoPlayer.seekTo((exoPlayer.currentPosition - settings.seekIntervalSec * 1000L).coerceAtLeast(0L))
                                    }
                                ) {
                                    Icon(Icons.Default.Replay10, contentDescription = "Rewind", tint = Color.White)
                                }
                                IconButton(
                                    enabled = currentIndex > 0,
                                    onClick = {
                                        seekOnRebuildMs = 0L
                                        currentIndex -= 1
                                    }
                                ) {
                                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = if (currentIndex > 0) Color.White else Color.Gray)
                                }
                                IconButton(
                                    onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Icon(
                                        if (isPlaying) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled,
                                        contentDescription = "Play/Pause",
                                        tint = Color.White,
                                        modifier = Modifier.size(48.dp)
                                    )
                                }
                                IconButton(
                                    enabled = currentIndex < queue.lastIndex,
                                    onClick = {
                                        seekOnRebuildMs = 0L
                                        currentIndex += 1
                                    }
                                ) {
                                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = if (currentIndex < queue.lastIndex) Color.White else Color.Gray)
                                }
                                IconButton(
                                    onClick = {
                                        exoPlayer.seekTo(exoPlayer.currentPosition + settings.seekIntervalSec * 1000L)
                                    }
                                ) {
                                    Icon(Icons.Default.Forward10, contentDescription = "Forward", tint = Color.White)
                                }
                            }
                            IconButton(onClick = {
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
                            }) {
                                Icon(Icons.Default.AspectRatio, contentDescription = "Aspect Ratio", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    // Resume Prompt
    if (showResumePrompt) {
        AlertDialog(
            onDismissRequest = { showResumePrompt = false },
            title = { Text("Resume Playback?") },
            text = { Text("Continue from ${MediaRepository.formatDuration(savedResumeMs)}?") },
            confirmButton = {
                TextButton(onClick = {
                    exoPlayer.seekTo(savedResumeMs)
                    showResumePrompt = false
                }) { Text("Resume") }
            },
            dismissButton = {
                TextButton(onClick = {
                    exoPlayer.seekTo(0L)
                    showResumePrompt = false
                }) { Text("Start Over") }
            }
        )
    }

    // Queue Drawer Dialog
    if (showQueueDialog) {
        AlertDialog(
            onDismissRequest = { showQueueDialog = false },
            title = { Text("Playing Queue (${queue.size})") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    itemsIndexed(queue) { idx, item ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    item.second,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (idx == currentIndex) MaxGreen else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            leadingContent = {
                                Icon(
                                    if (idx == currentIndex) Icons.Default.PlayArrow else Icons.Default.Movie,
                                    null,
                                    tint = if (idx == currentIndex) MaxGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            modifier = Modifier.clickable {
                                seekOnRebuildMs = 0L
                                currentIndex = idx
                                showQueueDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQueueDialog = false }) { Text("Close") }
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

    // 5-Band Hardware Equalizer
    if (showEqualizerDialog) {
        EqualizerDialog(
            audioSessionId = exoPlayer.audioSessionId,
            onDismiss = { showEqualizerDialog = false }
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
private fun QuickPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (active) MaxGreen.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (active) MaxGreen else Color.White, modifier = Modifier.size(18.dp))
            Text(label, color = if (active) MaxGreen else Color.White, fontSize = 12.sp)
        }
    }
}

@Composable
fun EqualizerDialog(
    audioSessionId: Int,
    onDismiss: () -> Unit
) {
    val eq = remember(audioSessionId) {
        runCatching {
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
                Equalizer(0, audioSessionId).apply { setEnabled(true) }
            } else null
        }.getOrNull()
    }

    DisposableEffect(eq) {
        onDispose {
            runCatching { eq?.release() }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Equalizer") },
        text = {
            if (eq == null) {
                Text("Start playing a video or song first to adjust the Equalizer.")
            } else {
                val bandCount = eq.numberOfBands.toInt()
                val minLevel = eq.bandLevelRange[0].toFloat()
                val maxLevel = eq.bandLevelRange[1].toFloat()
                val levels = remember(eq) {
                    mutableStateListOf<Float>().apply {
                        for (i in 0 until bandCount) add(eq.getBandLevel(i.toShort()).toFloat())
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until bandCount) {
                        val freqHz = eq.getCenterFreq(i.toShort()) / 1000
                        val freqLabel = if (freqHz >= 1000) "${freqHz / 1000} kHz" else "$freqHz Hz"
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(freqLabel, modifier = Modifier.width(62.dp), fontSize = 12.sp)
                            Slider(
                                value = levels[i],
                                onValueChange = { v ->
                                    levels[i] = v
                                    runCatching { eq.setBandLevel(i.toShort(), v.roundToInt().toShort()) }
                                },
                                valueRange = minLevel..maxLevel,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
