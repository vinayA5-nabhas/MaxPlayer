package com.maxplayer.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import com.maxplayer.app.BuildConfig
import com.maxplayer.app.data.*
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
    var showOrientationDialog by remember { mutableStateOf(false) }
    var showResumeDialog by remember { mutableStateOf(false) }
    var showStreamDialog by remember { mutableStateOf(false) }

    BackHandler {
        when {
            activeLangDialog != null -> activeLangDialog = null
            showOrientationDialog -> showOrientationDialog = false
            showResumeDialog -> showResumeDialog = false
            showStreamDialog -> showStreamDialog = false
            activeSection == "ROOT" -> onBack()
            else -> activeSection = "ROOT"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (activeSection) {
                            "GENERAL" -> "General"
                            "VIDEO" -> "Video"
                            "AUDIO" -> "Audio"
                            "SUBTITLE" -> "Subtitle"
                            "SCAN_LIST" -> "Manage Scan List"
                            else -> "Settings"
                        }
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
            "ROOT" -> LazyColumn(modifier = Modifier.padding(padding)) {
                item {
                    ListItem(
                        headlineContent = { Text("Manage scan list") },
                        supportingContent = {
                            val hiddenCountText = buildList {
                                add("${settings.excludedFolders.size} folder(s)")
                                if (settings.hiddenUris.isNotEmpty()) add("${settings.hiddenUris.size} video(s)")
                            }.joinToString(", ")
                            Text("$hiddenCountText hidden")
                        },
                        leadingContent = { Icon(Icons.Default.FolderOff, null, tint = MaxGreen) },
                        modifier = Modifier.clickable { activeSection = "SCAN_LIST" }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Theme") },
                        supportingContent = { Text(settings.themeMode.label) },
                        leadingContent = { Icon(Icons.Default.Palette, null, tint = MaxGreen) },
                        modifier = Modifier.clickable {
                            val next = when (settings.themeMode) {
                                AppThemeMode.DARK -> AppThemeMode.AMOLED
                                AppThemeMode.AMOLED -> AppThemeMode.LIGHT
                                AppThemeMode.LIGHT -> AppThemeMode.DARK
                            }
                            onUpdateSettings(settings.copy(themeMode = next))
                        }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Equalizer") },
                        supportingContent = {
                            Text(if (settings.eqEnabled) "On • ${settings.eqPresetName}" else "Off • Presets, Reverb, Bass Boost")
                        },
                        leadingContent = { Icon(Icons.Default.Equalizer, null, tint = MaxGreen) },
                        modifier = Modifier.clickable { onOpenEqualizer() }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Privacy") },
                        supportingContent = {
                            Text(
                                if (settings.privateUris.isEmpty()) "PIN-protected private video vault"
                                else "${settings.privateUris.size} private video${if (settings.privateUris.size == 1) "" else "s"}"
                            )
                        },
                        leadingContent = { Icon(Icons.Default.Lock, null, tint = MaxGreen) },
                        modifier = Modifier.clickable { onOpenPrivacy() }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Network Stream") },
                        supportingContent = { Text("Play HTTP / HLS (.m3u8) / DASH / MKV URL") },
                        leadingContent = { Icon(Icons.Default.RssFeed, null, tint = MaxGreen) },
                        modifier = Modifier.clickable { showStreamDialog = true }
                    )
                }
                item { HorizontalDivider() }
                item {
                    ListItem(
                        headlineContent = { Text("General") },
                        supportingContent = { Text("Language, Show history, Feedback, Version") },
                        leadingContent = { Icon(Icons.Default.PhoneAndroid, null) },
                        modifier = Modifier.clickable { activeSection = "GENERAL" }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Video") },
                        supportingContent = { Text("Display, Orientation, Playback, Gestures, Decoder") },
                        leadingContent = { Icon(Icons.Default.SmartDisplay, null) },
                        modifier = Modifier.clickable { activeSection = "VIDEO" }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Music") },
                        supportingContent = { Text("Show music, Scan music") },
                        leadingContent = { Icon(Icons.Default.MusicNote, null) },
                        modifier = Modifier.clickable { activeSection = "AUDIO" }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Subtitle") },
                        supportingContent = { Text("Subtitle rendering, Remember customization, Language") },
                        leadingContent = { Icon(Icons.Default.Subtitles, null) },
                        modifier = Modifier.clickable { activeSection = "SUBTITLE" }
                    )
                }
            }

            "GENERAL" -> LazyColumn(modifier = Modifier.padding(padding)) {
                item { SectionHeader("General") }
                item {
                    ListItem(
                        headlineContent = { Text("Language") },
                        supportingContent = {
                            Text(LanguageCatalog.getAppLanguageDisplayLabel(settings.appLanguage))
                        },
                        modifier = Modifier.clickable { activeLangDialog = LanguageDialogTarget.GENERAL }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Show history",
                        subtitle = "Show Recent videos folder and watch progress bars",
                        checked = settings.showHistory,
                        onCheckedChange = { onUpdateSettings(settings.copy(showHistory = it)) }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Media & notification permissions") },
                        supportingContent = { Text("Request Photos & videos, Music & audio, and Notifications") },
                        leadingContent = { Icon(Icons.Default.NotificationsActive, null, tint = MaxGreen) },
                        modifier = Modifier.clickable { onRequestRuntimePermissions() }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("All files access") },
                        supportingContent = { Text("Manage full storage permission in Android Settings") },
                        leadingContent = { Icon(Icons.Default.FolderOpen, null, tint = MaxGreen) },
                        modifier = Modifier.clickable { onOpenAllFilesSettings() }
                    )
                }
                item { SectionHeader("About") }
                item {
                    ListItem(
                        headlineContent = { Text("Report bugs & Feedback") },
                        supportingContent = { Text("Open GitHub Issues (vinayA5-nabhas/MaxPlayer)") },
                        leadingContent = { Icon(Icons.Default.BugReport, null) },
                        modifier = Modifier.clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/vinayA5-nabhas/MaxPlayer/issues"))
                                )
                            }
                        }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Source Code & Updates") },
                        supportingContent = { Text("https://github.com/vinayA5-nabhas/MaxPlayer") },
                        leadingContent = { Icon(Icons.Default.Code, null) },
                        modifier = Modifier.clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/vinayA5-nabhas/MaxPlayer"))
                                )
                            }
                        }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Check for updates") },
                        supportingContent = { Text("Current version: v${BuildConfig.VERSION_NAME} • Check GitHub Releases") },
                        leadingContent = { Icon(Icons.Default.SystemUpdate, null, tint = MaxGreen) },
                        modifier = Modifier.clickable { onCheckForUpdates() }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Version") },
                        supportingContent = { Text("${BuildConfig.VERSION_NAME} • Open Source (GPL-3.0) • Ad-Free") }
                    )
                }
            }

            "VIDEO" -> LazyColumn(modifier = Modifier.padding(padding)) {
                item { SectionHeader("Display") }
                item {
                    SwitchSettingItem(
                        title = "Show status bar during playback",
                        subtitle = "Clock, battery level, and remaining time",
                        checked = settings.showStatusBarInPlayback,
                        onCheckedChange = { onUpdateSettings(settings.copy(showStatusBarInPlayback = it)) }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Screen orientation") },
                        supportingContent = { Text(settings.orientationMode.label) },
                        modifier = Modifier.clickable { showOrientationDialog = true }
                    )
                }
                item { SectionHeader("Playback") }
                item {
                    ListItem(
                        headlineContent = { Text("Resume") },
                        supportingContent = { Text(settings.resumeMode.label) },
                        modifier = Modifier.clickable { showResumeDialog = true }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Auto miniplayer",
                        subtitle = "Continue playing videos in a floating PiP window when switching apps",
                        checked = settings.autoPip,
                        onCheckedChange = { onUpdateSettings(settings.copy(autoPip = it)) }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Auto play next",
                        subtitle = "Automatically play the next video when the current one ends",
                        checked = settings.autoPlayNext,
                        onCheckedChange = { onUpdateSettings(settings.copy(autoPlayNext = it)) }
                    )
                }
                item { SectionHeader("Control") }
                item {
                    ListItem(
                        headlineContent = { Text("Fast forward / rewind interval") },
                        supportingContent = { Text("${settings.seekIntervalSec}s") },
                        modifier = Modifier.clickable {
                            val next = when (settings.seekIntervalSec) {
                                5 -> 10
                                10 -> 15
                                15 -> 30
                                else -> 5
                            }
                            onUpdateSettings(settings.copy(seekIntervalSec = next))
                        }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Double tap to fast forward / rewind",
                        subtitle = "Double-tap left/right half to seek when unlocked (double-tap plays/pauses when locked)",
                        checked = settings.doubleTapSeek,
                        onCheckedChange = { onUpdateSettings(settings.copy(doubleTapSeek = it)) }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Long-press speed") },
                        supportingContent = { Text("${settings.longPressSpeed}x") },
                        modifier = Modifier.clickable {
                            val next = when (settings.longPressSpeed) {
                                1.5f -> 2.0f
                                2.0f -> 3.0f
                                else -> 1.5f
                            }
                            onUpdateSettings(settings.copy(longPressSpeed = next))
                        }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Long press vibration",
                        subtitle = "Vibrate briefly when activating speed boost",
                        checked = settings.longPressVibration,
                        onCheckedChange = { onUpdateSettings(settings.copy(longPressVibration = it)) }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Tap ratios to switch directly",
                        subtitle = "Off = open Aspect Ratio menu on tap",
                        checked = settings.tapRatioDirect,
                        onCheckedChange = { onUpdateSettings(settings.copy(tapRatioDirect = it)) }
                    )
                }
                item { SectionHeader("Memory") }
                item {
                    SwitchSettingItem(
                        title = "Remember background play",
                        subtitle = "Keep background play preference across sessions",
                        checked = settings.rememberBackgroundPlay,
                        onCheckedChange = { onUpdateSettings(settings.copy(rememberBackgroundPlay = it)) }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Remember ratio",
                        subtitle = "Keep last used aspect ratio across videos",
                        checked = settings.rememberRatio,
                        onCheckedChange = { onUpdateSettings(settings.copy(rememberRatio = it)) }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Remember speed",
                        subtitle = "Keep last used playback speed",
                        checked = settings.rememberSpeed,
                        onCheckedChange = { onUpdateSettings(settings.copy(rememberSpeed = it)) }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Remember brightness",
                        subtitle = "Keep screen brightness level inside player",
                        checked = settings.rememberBrightness,
                        onCheckedChange = { onUpdateSettings(settings.copy(rememberBrightness = it)) }
                    )
                }
                item { SectionHeader("Advanced") }
                item {
                    ListItem(
                        headlineContent = { Text("Default decoder") },
                        supportingContent = { Text(settings.defaultDecoder.label) },
                        modifier = Modifier.clickable {
                            val next = when (settings.defaultDecoder) {
                                DecoderMode.AUTO -> DecoderMode.HW
                                DecoderMode.HW -> DecoderMode.SW
                                DecoderMode.SW -> DecoderMode.AUTO
                            }
                            onUpdateSettings(settings.copy(defaultDecoder = next))
                        }
                    )
                }
                item {
                    val effectiveAudio = settings.effectiveAudioLang()
                    ListItem(
                        headlineContent = { Text("Preferred audio language") },
                        supportingContent = {
                            Text(LanguageCatalog.getMediaLanguageDisplayLabel(effectiveAudio))
                        },
                        modifier = Modifier.clickable { activeLangDialog = LanguageDialogTarget.AUDIO }
                    )
                }
            }

            "AUDIO" -> LazyColumn(modifier = Modifier.padding(padding)) {
                item {
                    ListItem(
                        headlineContent = { Text("Equalizer") },
                        supportingContent = {
                            Text(if (settings.eqEnabled) "On • ${settings.eqPresetName}" else "Off")
                        },
                        leadingContent = { Icon(Icons.Default.Equalizer, null, tint = MaxGreen) },
                        modifier = Modifier.clickable { onOpenEqualizer() }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Show music",
                        subtitle = "Support music player & playlist",
                        checked = settings.showMusicTab,
                        onCheckedChange = { onUpdateSettings(settings.copy(showMusicTab = it)) }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Scan music") },
                        supportingContent = { Text("Refresh local audio tracks from storage") },
                        leadingContent = { Icon(Icons.Default.Refresh, null, tint = MaxGreen) },
                        modifier = Modifier.clickable { onRescanMedia() }
                    )
                }
            }

            "SUBTITLE" -> LazyColumn(modifier = Modifier.padding(padding)) {
                item {
                    SwitchSettingItem(
                        title = "Subtitle",
                        subtitle = "Enable subtitle features (ASS/SSA via libass, SRT, VTT, PGS)",
                        checked = settings.subtitlesEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(subtitlesEnabled = it)) }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Remember subtitle customization",
                        subtitle = "Remember subtitle size, color, and background for all videos",
                        checked = settings.rememberSubtitleStyle,
                        onCheckedChange = { onUpdateSettings(settings.copy(rememberSubtitleStyle = it)) }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Subtitle size") },
                        supportingContent = { Text("${settings.subtitleTextSizeSp.toInt()} sp") },
                        modifier = Modifier.clickable {
                            val next = when (settings.subtitleTextSizeSp.toInt()) {
                                14 -> 18f
                                18 -> 22f
                                22 -> 26f
                                else -> 14f
                            }
                            onUpdateSettings(settings.copy(subtitleTextSizeSp = next))
                        }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Subtitle color") },
                        supportingContent = { Text(settings.subtitleColor.label) },
                        modifier = Modifier.clickable {
                            val all = SubtitleColorPreset.entries
                            val next = all[(all.indexOf(settings.subtitleColor) + 1) % all.size]
                            onUpdateSettings(settings.copy(subtitleColor = next))
                        }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Subtitle background box",
                        subtitle = "Dark semi-transparent backdrop behind captions",
                        checked = settings.subtitleBgOpaque,
                        onCheckedChange = { onUpdateSettings(settings.copy(subtitleBgOpaque = it)) }
                    )
                }
                item {
                    val effectiveSub = settings.effectiveSubtitleLang()
                    ListItem(
                        headlineContent = { Text("Preferred subtitle language") },
                        supportingContent = {
                            Text(LanguageCatalog.getMediaLanguageDisplayLabel(effectiveSub))
                        },
                        modifier = Modifier.clickable { activeLangDialog = LanguageDialogTarget.SUBTITLE }
                    )
                }
            }

            "SCAN_LIST" -> LazyColumn(modifier = Modifier.padding(padding)) {
                if (settings.hiddenUris.isNotEmpty()) {
                    item {
                        ListItem(
                            headlineContent = { Text("Unhide all hidden videos (${settings.hiddenUris.size})") },
                            supportingContent = { Text("Restore hidden videos back to your library") },
                            leadingContent = { Icon(Icons.Default.Visibility, null, tint = MaxGreen) },
                            modifier = Modifier.clickable {
                                onUpdateSettings(settings.copy(hiddenUris = emptySet()))
                            }
                        )
                    }
                    item { HorizontalDivider() }
                }
                if (allFolders.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(32.dp)) {
                            Text("No video folders detected yet.")
                        }
                    }
                } else {
                    items(allFolders) { folder ->
                        val isHidden = folder in settings.excludedFolders
                        ListItem(
                            headlineContent = { Text(folder) },
                            supportingContent = { Text(if (isHidden) "Hidden from library" else "Visible") },
                            trailingContent = {
                                Switch(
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
                        )
                    }
                }
            }
        }
    }

    // Full-height scrollable Radio Language Picker Dialogs matching reference screenshots
    when (activeLangDialog) {
        LanguageDialogTarget.GENERAL -> {
            LanguagePickerDialog(
                title = "Select Language",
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
                title = "Preferred audio language",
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
                title = "Preferred subtitle language",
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
        AlertDialog(
            onDismissRequest = { showOrientationDialog = false },
            title = { Text("Screen orientation") },
            text = {
                Column {
                    OrientationMode.entries.forEach { mode ->
                        val selected = settings.orientationMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings(settings.copy(orientationMode = mode))
                                    showOrientationDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    onUpdateSettings(settings.copy(orientationMode = mode))
                                    showOrientationDialog = false
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = MaxGreen)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(mode.label, fontSize = 15.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOrientationDialog = false }) { Text("Close") }
            }
        )
    }

    if (showResumeDialog) {
        AlertDialog(
            onDismissRequest = { showResumeDialog = false },
            title = { Text("Resume playback") },
            text = {
                Column {
                    ResumeMode.entries.forEach { mode ->
                        val selected = settings.resumeMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings(settings.copy(resumeMode = mode))
                                    showResumeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    onUpdateSettings(settings.copy(resumeMode = mode))
                                    showResumeDialog = false
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = MaxGreen)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(mode.label, fontSize = 15.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showResumeDialog = false }) { Text("Close") }
            }
        )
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
                }) { Text("Play", color = MaxGreen) }
            },
            dismissButton = {
                TextButton(onClick = { showStreamDialog = false }) { Text("Cancel") }
            }
        )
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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.86f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)
                )

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(options, key = { it.code }) { option ->
                        val isSelected = option.code.equals(selectedCode, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(option.code) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelect(option.code) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = MaxGreen,
                                    unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = option.label,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        color = MaxGreen,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun SwitchSettingItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        },
        modifier = Modifier.clickable { onCheckedChange(!checked) }
    )
}
