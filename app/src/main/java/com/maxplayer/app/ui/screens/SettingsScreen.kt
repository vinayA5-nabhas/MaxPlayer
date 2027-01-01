package com.maxplayer.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.maxplayer.app.BuildConfig
import com.maxplayer.app.data.*
import com.maxplayer.app.ui.theme.MaxGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    allFolders: List<String>,
    onUpdateSettings: (AppSettings) -> Unit,
    onBack: () -> Unit
) {
    var activeSection by remember { mutableStateOf("ROOT") }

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
                            Text("${settings.excludedFolders.size} folders hidden")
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
                item { HorizontalDivider() }
                item {
                    ListItem(
                        headlineContent = { Text("General") },
                        supportingContent = { Text("Watch history, About, Version") },
                        leadingContent = { Icon(Icons.Default.PhoneAndroid, null) },
                        modifier = Modifier.clickable { activeSection = "GENERAL" }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Video") },
                        supportingContent = { Text("Playback, Gestures, Decoder, Audio language") },
                        leadingContent = { Icon(Icons.Default.SmartDisplay, null) },
                        modifier = Modifier.clickable { activeSection = "VIDEO" }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Music") },
                        supportingContent = { Text("Show music tab") },
                        leadingContent = { Icon(Icons.Default.MusicNote, null) },
                        modifier = Modifier.clickable { activeSection = "AUDIO" }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Subtitle") },
                        supportingContent = { Text("Subtitle rendering, size, preferred language") },
                        leadingContent = { Icon(Icons.Default.Subtitles, null) },
                        modifier = Modifier.clickable { activeSection = "SUBTITLE" }
                    )
                }
            }

            "GENERAL" -> LazyColumn(modifier = Modifier.padding(padding)) {
                item {
                    SwitchSettingItem(
                        title = "Show watch history",
                        subtitle = "Display resume progress bars on videos",
                        checked = settings.showHistory,
                        onCheckedChange = { onUpdateSettings(settings.copy(showHistory = it)) }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Max Player Version") },
                        supportingContent = { Text("${BuildConfig.VERSION_NAME} • Open Source & Ad-Free") }
                    )
                }
            }

            "VIDEO" -> LazyColumn(modifier = Modifier.padding(padding)) {
                item { SectionHeader("Display") }
                item {
                    SwitchSettingItem(
                        title = "Show status bar during playback",
                        subtitle = "Clock & battery level inside player",
                        checked = settings.showStatusBarInPlayback,
                        onCheckedChange = { onUpdateSettings(settings.copy(showStatusBarInPlayback = it)) }
                    )
                }
                item { SectionHeader("Playback") }
                item {
                    ListItem(
                        headlineContent = { Text("Resume") },
                        supportingContent = { Text(settings.resumeMode.label) },
                        modifier = Modifier.clickable {
                            val next = when (settings.resumeMode) {
                                ResumeMode.ASK -> ResumeMode.AUTO_RESUME
                                ResumeMode.AUTO_RESUME -> ResumeMode.START_OVER
                                ResumeMode.START_OVER -> ResumeMode.ASK
                            }
                            onUpdateSettings(settings.copy(resumeMode = next))
                        }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Auto miniplayer (PiP)",
                        subtitle = "Continue playing in floating window when leaving app",
                        checked = settings.autoPip,
                        onCheckedChange = { onUpdateSettings(settings.copy(autoPip = it)) }
                    )
                }
                item {
                    SwitchSettingItem(
                        title = "Auto play next",
                        subtitle = "Automatically play the next video in folder",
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
                        subtitle = "Tap left or right half of screen",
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
                        title = "Long-press vibration",
                        subtitle = "Haptic feedback when boosting speed",
                        checked = settings.longPressVibration,
                        onCheckedChange = { onUpdateSettings(settings.copy(longPressVibration = it)) }
                    )
                }
                item { SectionHeader("Memory") }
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
                        subtitle = "Keep player screen brightness level",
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
                    val langs = listOf("te" to "తెలుగు (Telugu)", "en" to "English", "hi" to "हिन्दी (Hindi)", "ta" to "தமிழ் (Tamil)", "" to "Auto")
                    val currentLabel = langs.firstOrNull { it.first == settings.preferredAudioLang }?.second ?: "Auto"
                    ListItem(
                        headlineContent = { Text("Preferred audio language") },
                        supportingContent = { Text(currentLabel) },
                        modifier = Modifier.clickable {
                            val idx = langs.indexOfFirst { it.first == settings.preferredAudioLang }
                            val next = langs[(idx + 1) % langs.size].first
                            onUpdateSettings(settings.copy(preferredAudioLang = next))
                        }
                    )
                }
            }

            "AUDIO" -> LazyColumn(modifier = Modifier.padding(padding)) {
                item {
                    SwitchSettingItem(
                        title = "Show music",
                        subtitle = "Enable Music tab and audio library scanner",
                        checked = settings.showMusicTab,
                        onCheckedChange = { onUpdateSettings(settings.copy(showMusicTab = it)) }
                    )
                }
            }

            "SUBTITLE" -> LazyColumn(modifier = Modifier.padding(padding)) {
                item {
                    SwitchSettingItem(
                        title = "Subtitle",
                        subtitle = "Enable subtitle features (ASS/SSA via libass, SRT, VTT)",
                        checked = settings.subtitlesEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(subtitlesEnabled = it)) }
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Subtitle text size") },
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
                    val langs = listOf("en" to "English", "te" to "తెలుగు (Telugu)", "hi" to "हिन्दी (Hindi)", "ta" to "தமிழ் (Tamil)", "" to "Auto")
                    val currentLabel = langs.firstOrNull { it.first == settings.preferredSubtitleLang }?.second ?: "Auto"
                    ListItem(
                        headlineContent = { Text("Preferred subtitle language") },
                        supportingContent = { Text(currentLabel) },
                        modifier = Modifier.clickable {
                            val idx = langs.indexOfFirst { it.first == settings.preferredSubtitleLang }
                            val next = langs[(idx + 1) % langs.size].first
                            onUpdateSettings(settings.copy(preferredSubtitleLang = next))
                        }
                    )
                }
            }

            "SCAN_LIST" -> LazyColumn(modifier = Modifier.padding(padding)) {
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
