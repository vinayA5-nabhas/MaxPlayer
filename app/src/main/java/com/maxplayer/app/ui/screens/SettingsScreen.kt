package com.maxplayer.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maxplayer.app.BuildConfig
import com.maxplayer.app.data.*
import com.maxplayer.app.ui.components.*
import com.maxplayer.app.ui.theme.MaxGreen

private enum class LanguageDialogTarget {
    GENERAL,
    AUDIO,
    SUBTITLE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    allFolders: List<String>,
    onUpdateSettings: (AppSettings) -> Unit,
    onRescanMedia: () -> Unit,
    onOpenAllFilesSettings: () -> Unit,
    onRequestRuntimePermissions: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenNetworkStream: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var activeSection by remember { mutableStateOf("ROOT") }
    var activeLangDialog by remember { mutableStateOf<LanguageDialogTarget?>(null) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showOrientationDialog by remember { mutableStateOf(false) }
    var showResumeDialog by remember { mutableStateOf(false) }
    var showSeekIntervalDialog by remember { mutableStateOf(false) }
    var showLongPressSpeedDialog by remember { mutableStateOf(false) }
    var showDecoderDialog by remember { mutableStateOf(false) }
    var showSubSizeDialog by remember { mutableStateOf(false) }
    var showSubColorDialog by remember { mutableStateOf(false) }
    var showStreamDialog by remember { mutableStateOf(false) }

    BackHandler {
        when {
            activeLangDialog != null -> activeLangDialog = null
            showThemeDialog -> showThemeDialog = false
            showOrientationDialog -> showOrientationDialog = false
            showResumeDialog -> showResumeDialog = false
            showSeekIntervalDialog -> showSeekIntervalDialog = false
            showLongPressSpeedDialog -> showLongPressSpeedDialog = false
            showDecoderDialog -> showDecoderDialog = false
            showSubSizeDialog -> showSubSizeDialog = false
            showSubColorDialog -> showSubColorDialog = false
            showStreamDialog -> showStreamDialog = false
            activeSection == "ROOT" -> onBack()
            else -> activeSection = "ROOT"
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Text(
                        text = when (activeSection) {
                            "GENERAL" -> "General"
                            "VIDEO" -> "Video"
                            "AUDIO" -> "Music"
                            "SUBTITLE" -> "Subtitle"
                            "SCAN_LIST" -> "Manage Scan List"
                            else -> "Settings"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (activeSection == "ROOT") onBack() else activeSection = "ROOT"
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        when (activeSection) {
            "ROOT" -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item { MaxSectionLabel("Tools") }
                item {
                    MaxSettingGroup {
                        MaxSettingRow(
                            title = "Equalizer",
                            subtitle = if (settings.eqEnabled) "On • ${settings.eqPresetName}" else "Off • Presets, Reverb, Bass Boost",
                            icon = Icons.Default.Equalizer,
                            iconAccent = settings.eqEnabled,
                            onClick = onOpenEqualizer
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Privacy Vault",
                            subtitle = if (settings.privateUris.isEmpty()) "PIN-protected private videos"
                            else "${settings.privateUris.size} private video${if (settings.privateUris.size == 1) "" else "s"}",
                            icon = Icons.Default.Lock,
                            onClick = onOpenPrivacy
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Network Stream",
                            subtitle = "Play HTTP / HLS (.m3u8) / DASH / MKV link",
                            icon = Icons.Default.RssFeed,
                            onClick = { showStreamDialog = true }
                        )
                    }
                }

                item { MaxSectionLabel("Library & Appearance") }
                item {
                    val hiddenSummary = buildList {
                        add("${settings.excludedFolders.size} folder${if (settings.excludedFolders.size == 1) "" else "s"}")
                        if (settings.hiddenUris.isNotEmpty()) {
                            add("${settings.hiddenUris.size} video${if (settings.hiddenUris.size == 1) "" else "s"}")
                        }
                    }.joinToString(", ")

                    MaxSettingGroup {
                        MaxSettingRow(
                            title = "Theme",
                            subtitle = "Choose app appearance",
                            icon = Icons.Default.Palette,
                            trailingValue = settings.themeMode.label,
                            onClick = { showThemeDialog = true }
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Manage scan list",
                            subtitle = "$hiddenSummary hidden",
                            icon = Icons.Default.FolderOff,
                            onClick = { activeSection = "SCAN_LIST" }
                        )
                    }
                }

                item { MaxSectionLabel("Preferences") }
                item {
                    MaxSettingGroup {
                        MaxSettingRow(
                            title = "General",
                            subtitle = "Language, history, permissions, updates",
                            icon = Icons.Default.Tune,
                            onClick = { activeSection = "GENERAL" }
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Video",
                            subtitle = "Display, orientation, gestures, memory, decoder",
                            icon = Icons.Default.SmartDisplay,
                            onClick = { activeSection = "VIDEO" }
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Music",
                            subtitle = "Music tab visibility, audio scan",
                            icon = Icons.Default.MusicNote,
                            onClick = { activeSection = "AUDIO" }
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Subtitle",
                            subtitle = "Style, size, color, preferred language",
                            icon = Icons.Default.Subtitles,
                            onClick = { activeSection = "SUBTITLE" }
                        )
                    }
                }
            }

            "GENERAL" -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item { MaxSectionLabel("General") }
                item {
                    MaxSettingGroup {
                        MaxSettingRow(
                            title = "Language",
                            subtitle = LanguageCatalog.getAppLanguageDisplayLabel(settings.appLanguage),
                            icon = Icons.Default.Language,
                            onClick = { activeLangDialog = LanguageDialogTarget.GENERAL }
                        )
                        MaxGroupDivider()
                        MaxSwitchRow(
                            title = "Show history",
                            subtitle = "Show Recent videos folder in your library",
                            icon = Icons.Default.History,
                            checked = settings.showHistory,
                            onCheckedChange = { onUpdateSettings(settings.copy(showHistory = it)) }
                        )
                    }
                }

                item { MaxSectionLabel("Permissions") }
                item {
                    MaxSettingGroup {
                        MaxSettingRow(
                            title = "Media & notifications",
                            subtitle = "Photos & videos, Music & audio, and Notifications",
                            icon = Icons.Default.NotificationsActive,
                            onClick = onRequestRuntimePermissions
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "All files access",
                            subtitle = "Scan every folder, MKV, subtitle, and SD card",
                            icon = Icons.Default.FolderOpen,
                            onClick = onOpenAllFilesSettings
                        )
                    }
                }

                item { MaxSectionLabel("About") }
                item {
                    MaxSettingGroup {
                        MaxSettingRow(
                            title = "Check for updates",
                            subtitle = "Check GitHub Releases for newer versions",
                            icon = Icons.Default.SystemUpdate,
                            iconAccent = true,
                            trailingValue = "v${BuildConfig.VERSION_NAME}",
                            onClick = onCheckForUpdates
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Report bugs & feedback",
                            subtitle = "GitHub Issues • vinayA5-nabhas/MaxPlayer",
                            icon = Icons.Default.BugReport,
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/vinayA5-nabhas/MaxPlayer/issues"))
                                    )
                                }
                            }
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Source code",
                            subtitle = "Open Source (GPL-3.0) • Ad-Free",
                            icon = Icons.Default.Code,
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/vinayA5-nabhas/MaxPlayer"))
                                    )
                                }
                            }
                        )
                    }
                }
            }

            "VIDEO" -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item { MaxSectionLabel("Display") }
                item {
                    MaxSettingGroup {
                        MaxSwitchRow(
                            title = "Show status bar during playback",
                            subtitle = "Clock and battery level above video title",
                            icon = Icons.Default.AccessTime,
                            checked = settings.showStatusBarInPlayback,
                            onCheckedChange = { onUpdateSettings(settings.copy(showStatusBarInPlayback = it)) }
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Screen orientation",
                            subtitle = settings.orientationMode.label,
                            icon = Icons.Default.ScreenRotation,
                            onClick = { showOrientationDialog = true }
                        )
                    }
                }

                item { MaxSectionLabel("Playback") }
                item {
                    MaxSettingGroup {
                        MaxSettingRow(
                            title = "Resume playback",
                            subtitle = settings.resumeMode.label,
                            icon = Icons.Default.PlayCircleOutline,
                            onClick = { showResumeDialog = true }
                        )
                        MaxGroupDivider()
                        MaxSwitchRow(
                            title = "Auto miniplayer (PiP)",
                            subtitle = "Float video when leaving the app",
                            icon = Icons.Default.PictureInPictureAlt,
                            checked = settings.autoPip,
                            onCheckedChange = { onUpdateSettings(settings.copy(autoPip = it)) }
                        )
                        MaxGroupDivider()
                        MaxSwitchRow(
                            title = "Auto play next",
                            subtitle = "Continue automatically to the next video in queue",
                            icon = Icons.Default.SkipNext,
                            checked = settings.autoPlayNext,
                            onCheckedChange = { onUpdateSettings(settings.copy(autoPlayNext = it)) }
                        )
                    }
                }

                item { MaxSectionLabel("Controls & Gestures") }
                item {
                    MaxSettingGroup {
                        MaxSettingRow(
                            title = "Seek interval",
                            subtitle = "Forward and rewind jump duration",
                            icon = Icons.Default.FastForward,
                            trailingValue = "${settings.seekIntervalSec}s",
                            onClick = { showSeekIntervalDialog = true }
                        )
                        MaxGroupDivider()
                        MaxSwitchRow(
                            title = "Double-tap to seek",
                            subtitle = "Left/right half seeks when unlocked; plays/pauses when locked",
                            icon = Icons.Default.TouchApp,
                            checked = settings.doubleTapSeek,
                            onCheckedChange = { onUpdateSettings(settings.copy(doubleTapSeek = it)) }
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Long-press speed",
                            subtitle = "Hold screen while playing for speed boost",
                            icon = Icons.Default.Speed,
                            trailingValue = "${settings.longPressSpeed}x",
                            onClick = { showLongPressSpeedDialog = true }
                        )
                        MaxGroupDivider()
                        MaxSwitchRow(
                            title = "Long-press vibration",
                            subtitle = "Haptic pulse when speed boost engages",
                            icon = Icons.Default.Vibration,
                            checked = settings.longPressVibration,
                            onCheckedChange = { onUpdateSettings(settings.copy(longPressVibration = it)) }
                        )
                        MaxGroupDivider()
                        MaxSwitchRow(
                            title = "Direct aspect ratio tap",
                            subtitle = "Tap cycles Fit / Crop / Stretch directly; off opens menu",
                            icon = Icons.Default.AspectRatio,
                            checked = settings.tapRatioDirect,
                            onCheckedChange = { onUpdateSettings(settings.copy(tapRatioDirect = it)) }
                        )
                    }
                }

                item { MaxSectionLabel("Memory") }
                item {
                    MaxSettingGroup {
                        MaxSwitchRow(
                            title = "Remember background play",
                            subtitle = "Keep background audio state across sessions",
                            checked = settings.rememberBackgroundPlay,
                            onCheckedChange = { onUpdateSettings(settings.copy(rememberBackgroundPlay = it)) }
                        )
                        MaxGroupDivider()
                        MaxSwitchRow(
                            title = "Remember aspect ratio",
                            subtitle = "Keep last used crop/fit ratio",
                            checked = settings.rememberRatio,
                            onCheckedChange = { onUpdateSettings(settings.copy(rememberRatio = it)) }
                        )
                        MaxGroupDivider()
                        MaxSwitchRow(
                            title = "Remember playback speed",
                            subtitle = "Keep last used speed across videos",
                            checked = settings.rememberSpeed,
                            onCheckedChange = { onUpdateSettings(settings.copy(rememberSpeed = it)) }
                        )
                        MaxGroupDivider()
                        MaxSwitchRow(
                            title = "Remember brightness",
                            subtitle = "Keep screen brightness inside player",
                            checked = settings.rememberBrightness,
                            onCheckedChange = { onUpdateSettings(settings.copy(rememberBrightness = it)) }
                        )
                    }
                }

                item { MaxSectionLabel("Advanced") }
                item {
                    val effectiveAudio = settings.effectiveAudioLang()
                    MaxSettingGroup {
                        MaxSettingRow(
                            title = "Default decoder",
                            subtitle = "Hardware accelerated or FFmpeg software",
                            icon = Icons.Default.Memory,
                            trailingValue = settings.defaultDecoder.label,
                            onClick = { showDecoderDialog = true }
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Preferred audio language",
                            subtitle = LanguageCatalog.getMediaLanguageDisplayLabel(effectiveAudio),
                            icon = Icons.Default.Audiotrack,
                            onClick = { activeLangDialog = LanguageDialogTarget.AUDIO }
                        )
                    }
                }
            }

            "AUDIO" -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item { MaxSectionLabel("Audio & Library") }
                item {
                    MaxSettingGroup {
                        MaxSettingRow(
                            title = "Equalizer",
                            subtitle = if (settings.eqEnabled) "On • ${settings.eqPresetName}" else "Off • Presets, Reverb, Bass Boost",
                            icon = Icons.Default.Equalizer,
                            iconAccent = settings.eqEnabled,
                            onClick = onOpenEqualizer
                        )
                        MaxGroupDivider()
                        MaxSwitchRow(
                            title = "Show Music tab",
                            subtitle = "Display local music player in the bottom dock",
                            icon = Icons.Default.MusicNote,
                            checked = settings.showMusicTab,
                            onCheckedChange = { onUpdateSettings(settings.copy(showMusicTab = it)) }
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Scan music",
                            subtitle = "Refresh local audio files from device storage",
                            icon = Icons.Default.Refresh,
                            onClick = onRescanMedia
                        )
                    }
                }
            }

            "SUBTITLE" -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item { MaxSectionLabel("Subtitles") }
                item {
                    MaxSettingGroup {
                        MaxSwitchRow(
                            title = "Enable subtitles",
                            subtitle = "ASS/SSA (libass), SRT, VTT, and PGS tracks",
                            icon = Icons.Default.Subtitles,
                            checked = settings.subtitlesEnabled,
                            onCheckedChange = { onUpdateSettings(settings.copy(subtitlesEnabled = it)) }
                        )
                        MaxGroupDivider()
                        MaxSwitchRow(
                            title = "Remember customization",
                            subtitle = "Apply your subtitle styling across all videos",
                            icon = Icons.Default.BookmarkBorder,
                            checked = settings.rememberSubtitleStyle,
                            onCheckedChange = { onUpdateSettings(settings.copy(rememberSubtitleStyle = it)) }
                        )
                    }
                }

                item { MaxSectionLabel("Appearance & Language") }
                item {
                    val effectiveSub = settings.effectiveSubtitleLang()
                    MaxSettingGroup {
                        MaxSettingRow(
                            title = "Subtitle size",
                            subtitle = "Caption text size during playback",
                            icon = Icons.Default.FormatSize,
                            trailingValue = "${settings.subtitleTextSizeSp.toInt()} sp",
                            onClick = { showSubSizeDialog = true }
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Subtitle color",
                            subtitle = "Text tint for captions",
                            icon = Icons.Default.ColorLens,
                            trailingValue = settings.subtitleColor.label,
                            onClick = { showSubColorDialog = true }
                        )
                        MaxGroupDivider()
                        MaxSwitchRow(
                            title = "Background box",
                            subtitle = "Subtle dark backdrop behind subtitle lines",
                            icon = Icons.Default.Contrast,
                            checked = settings.subtitleBgOpaque,
                            onCheckedChange = { onUpdateSettings(settings.copy(subtitleBgOpaque = it)) }
                        )
                        MaxGroupDivider()
                        MaxSettingRow(
                            title = "Preferred subtitle language",
                            subtitle = LanguageCatalog.getMediaLanguageDisplayLabel(effectiveSub),
                            icon = Icons.Default.Translate,
                            onClick = { activeLangDialog = LanguageDialogTarget.SUBTITLE }
                        )
                    }
                }
            }

            "SCAN_LIST" -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                if (settings.hiddenUris.isNotEmpty()) {
                    item { MaxSectionLabel("Hidden Videos") }
                    item {
                        MaxSettingGroup {
                            MaxSettingRow(
                                title = "Restore hidden videos (${settings.hiddenUris.size})",
                                subtitle = "Show all individually hidden videos again",
                                icon = Icons.Default.Visibility,
                                iconAccent = true,
                                onClick = {
                                    onUpdateSettings(settings.copy(hiddenUris = emptySet()))
                                }
                            )
                        }
                    }
                }

                item { MaxSectionLabel("Video Folders") }
                if (allFolders.isEmpty()) {
                    item {
                        MaxSettingGroup {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No video folders detected yet.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    item {
                        MaxSettingGroup {
                            allFolders.forEachIndexed { index, folder ->
                                if (index > 0) MaxGroupDivider()
                                val isHidden = folder in settings.excludedFolders
                                MaxSwitchRow(
                                    title = folder,
                                    subtitle = if (isHidden) "Hidden from library" else "Included in scan",
                                    icon = Icons.Default.Folder,
                                    checked = !isHidden,
                                    onCheckedChange = { visible ->
                                        val updated = if (visible) {
                                            settings.excludedFolders - folder
                                        } else {
                                            settings.excludedFolders + folder
                                        }
                                        onUpdateSettings(settings.copy(excludedFolders = updated))
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Unified Pickers & Dialogs (all using MaxDialog + MaxSelectableRow)
    if (showThemeDialog) {
        MaxDialog(
            title = "Theme",
            subtitle = "Applies instantly across the entire app",
            icon = Icons.Default.Palette,
            onDismissRequest = { showThemeDialog = false },
            footer = {
                MaxDialogSecondaryButton("Close") { showThemeDialog = false }
            }
        ) {
            AppThemeMode.entries.forEach { mode ->
                MaxSelectableRow(
                    label = mode.label,
                    selected = settings.themeMode == mode,
                    onClick = {
                        onUpdateSettings(settings.copy(themeMode = mode))
                        showThemeDialog = false
                    }
                )
            }
        }
    }

    when (activeLangDialog) {
        LanguageDialogTarget.GENERAL -> {
            LanguagePickerDialog(
                title = "App Language",
                options = remember { LanguageCatalog.getAppLanguageOptions() },
                selectedCode = settings.appLanguage,
                onSelect = { chosenCode ->
                    onUpdateSettings(settings.copy(appLanguage = chosenCode))
                    activeLangDialog = null
                },
                onDismiss = { activeLangDialog = null }
            )
        }
        LanguageDialogTarget.AUDIO -> {
            LanguagePickerDialog(
                title = "Preferred Audio Language",
                options = LanguageCatalog.mediaLanguages,
                selectedCode = settings.effectiveAudioLang(),
                onSelect = { chosenCode ->
                    onUpdateSettings(
                        settings.copy(
                            preferredAudioLang = chosenCode,
                            audioLangCustomized = true
                        )
                    )
                    activeLangDialog = null
                },
                onDismiss = { activeLangDialog = null }
            )
        }
        LanguageDialogTarget.SUBTITLE -> {
            LanguagePickerDialog(
                title = "Preferred Subtitle Language",
                options = LanguageCatalog.mediaLanguages,
                selectedCode = settings.effectiveSubtitleLang(),
                onSelect = { chosenCode ->
                    onUpdateSettings(
                        settings.copy(
                            preferredSubtitleLang = chosenCode,
                            subtitleLangCustomized = true
                        )
                    )
                    activeLangDialog = null
                },
                onDismiss = { activeLangDialog = null }
            )
        }
        null -> Unit
    }

    if (showOrientationDialog) {
        MaxDialog(
            title = "Screen Orientation",
            icon = Icons.Default.ScreenRotation,
            onDismissRequest = { showOrientationDialog = false },
            footer = {
                MaxDialogSecondaryButton("Close") { showOrientationDialog = false }
            }
        ) {
            OrientationMode.entries.forEach { mode ->
                MaxSelectableRow(
                    label = mode.label,
                    selected = settings.orientationMode == mode,
                    onClick = {
                        onUpdateSettings(settings.copy(orientationMode = mode))
                        showOrientationDialog = false
                    }
                )
            }
        }
    }

    if (showResumeDialog) {
        MaxDialog(
            title = "Resume Playback",
            icon = Icons.Default.PlayCircleOutline,
            onDismissRequest = { showResumeDialog = false },
            footer = {
                MaxDialogSecondaryButton("Close") { showResumeDialog = false }
            }
        ) {
            ResumeMode.entries.forEach { mode ->
                MaxSelectableRow(
                    label = mode.label,
                    selected = settings.resumeMode == mode,
                    onClick = {
                        onUpdateSettings(settings.copy(resumeMode = mode))
                        showResumeDialog = false
                    }
                )
            }
        }
    }

    if (showSeekIntervalDialog) {
        MaxDialog(
            title = "Seek Interval",
            icon = Icons.Default.FastForward,
            onDismissRequest = { showSeekIntervalDialog = false },
            footer = {
                MaxDialogSecondaryButton("Close") { showSeekIntervalDialog = false }
            }
        ) {
            listOf(5, 10, 15, 30).forEach { sec ->
                MaxSelectableRow(
                    label = "$sec seconds",
                    selected = settings.seekIntervalSec == sec,
                    onClick = {
                        onUpdateSettings(settings.copy(seekIntervalSec = sec))
                        showSeekIntervalDialog = false
                    }
                )
            }
        }
    }

    if (showLongPressSpeedDialog) {
        MaxDialog(
            title = "Long-Press Speed",
            icon = Icons.Default.Speed,
            onDismissRequest = { showLongPressSpeedDialog = false },
            footer = {
                MaxDialogSecondaryButton("Close") { showLongPressSpeedDialog = false }
            }
        ) {
            listOf(1.5f, 2.0f, 2.5f, 3.0f).forEach { spd ->
                MaxSelectableRow(
                    label = "${spd}x",
                    selected = settings.longPressSpeed == spd,
                    onClick = {
                        onUpdateSettings(settings.copy(longPressSpeed = spd))
                        showLongPressSpeedDialog = false
                    }
                )
            }
        }
    }

    if (showDecoderDialog) {
        MaxDialog(
            title = "Default Decoder",
            icon = Icons.Default.Memory,
            onDismissRequest = { showDecoderDialog = false },
            footer = {
                MaxDialogSecondaryButton("Close") { showDecoderDialog = false }
            }
        ) {
            DecoderMode.entries.forEach { mode ->
                MaxSelectableRow(
                    label = mode.label,
                    selected = settings.defaultDecoder == mode,
                    onClick = {
                        onUpdateSettings(settings.copy(defaultDecoder = mode))
                        showDecoderDialog = false
                    }
                )
            }
        }
    }

    if (showSubSizeDialog) {
        MaxDialog(
            title = "Subtitle Size",
            icon = Icons.Default.FormatSize,
            onDismissRequest = { showSubSizeDialog = false },
            footer = {
                MaxDialogSecondaryButton("Close") { showSubSizeDialog = false }
            }
        ) {
            listOf(14f to "Small (14 sp)", 18f to "Medium (18 sp)", 22f to "Large (22 sp)", 26f to "Extra Large (26 sp)").forEach { (spVal, label) ->
                MaxSelectableRow(
                    label = label,
                    selected = settings.subtitleTextSizeSp.toInt() == spVal.toInt(),
                    onClick = {
                        onUpdateSettings(settings.copy(subtitleTextSizeSp = spVal))
                        showSubSizeDialog = false
                    }
                )
            }
        }
    }

    if (showSubColorDialog) {
        MaxDialog(
            title = "Subtitle Color",
            icon = Icons.Default.ColorLens,
            onDismissRequest = { showSubColorDialog = false },
            footer = {
                MaxDialogSecondaryButton("Close") { showSubColorDialog = false }
            }
        ) {
            SubtitleColorPreset.entries.forEach { preset ->
                MaxSelectableRow(
                    label = preset.label,
                    selected = settings.subtitleColor == preset,
                    onClick = {
                        onUpdateSettings(settings.copy(subtitleColor = preset))
                        showSubColorDialog = false
                    }
                )
            }
        }
    }

    if (showStreamDialog) {
        var url by remember { mutableStateOf("") }
        MaxDialog(
            title = "Network Stream",
            subtitle = "Play HTTP, HLS (.m3u8), DASH, or direct MKV URL",
            icon = Icons.Default.RssFeed,
            iconTint = MaxGreen,
            onDismissRequest = { showStreamDialog = false },
            footer = {
                MaxDialogSecondaryButton("Cancel") { showStreamDialog = false }
                Spacer(Modifier.width(8.dp))
                MaxDialogPrimaryButton(
                    text = "Play",
                    enabled = url.isNotBlank(),
                    onClick = {
                        showStreamDialog = false
                        onOpenNetworkStream(url.trim())
                    }
                )
            }
        ) {
            MaxTextField(
                value = url,
                onValueChange = { url = it },
                label = "Stream URL",
                placeholder = "https://example.com/stream.m3u8"
            )
        }
    }
}

@Composable
private fun LanguagePickerDialog(
    title: String,
    options: List<LanguageOption>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedIndex = remember(options, selectedCode) {
        options.indexOfFirst { it.code.equals(selectedCode, ignoreCase = true) }.coerceAtLeast(0)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(selectedIndex) {
        if (selectedIndex > 5) {
            listState.scrollToItem((selectedIndex - 3).coerceAtLeast(0))
        }
    }

    MaxDialog(
        title = title,
        icon = Icons.Default.Language,
        onDismissRequest = onDismiss,
        footer = {
            MaxDialogSecondaryButton("Close", onDismiss)
        }
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
        ) {
            items(options, key = { it.code }) { option ->
                MaxSelectableRow(
                    label = option.label,
                    selected = option.code.equals(selectedCode, ignoreCase = true),
                    onClick = { onSelect(option.code) }
                )
            }
        }
    }
}
