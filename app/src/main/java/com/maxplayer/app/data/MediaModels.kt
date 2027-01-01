package com.maxplayer.app.data

import android.net.Uri

data class VideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val folderName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val width: Int = 0,
    val height: Int = 0
)

data class AudioItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val folderName: String,
    val durationMs: Long
)

data class UserPlaylist(
    val id: String,
    val name: String,
    val itemUris: List<String>
)

enum class DecoderMode(val label: String) {
    AUTO("HW+"),
    HW("HW"),
    SW("SW (FFmpeg)")
}

enum class AppThemeMode(val label: String) {
    DARK("Dark"),
    AMOLED("AMOLED Black"),
    LIGHT("Light")
}

enum class ResumeMode(val label: String) {
    ASK("Ask every time"),
    AUTO_RESUME("Auto resume"),
    START_OVER("Start from beginning")
}

enum class SortMode(val label: String) {
    DATE_DESC("Newest first"),
    NAME_ASC("Name (A–Z)"),
    SIZE_DESC("Largest first"),
    DURATION_DESC("Longest first")
}

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val showHistory: Boolean = true,
    val showMusicTab: Boolean = true,
    val showStatusBarInPlayback: Boolean = true,
    val resumeMode: ResumeMode = ResumeMode.ASK,
    val autoPlayNext: Boolean = true,
    val autoPip: Boolean = true,
    val seekIntervalSec: Int = 10,
    val doubleTapSeek: Boolean = true,
    val longPressSpeed: Float = 2.0f,
    val longPressVibration: Boolean = true,
    val rememberSpeed: Boolean = true,
    val rememberRatio: Boolean = true,
    val rememberBrightness: Boolean = true,
    val defaultDecoder: DecoderMode = DecoderMode.AUTO,
    val preferredAudioLang: String = "te",
    val subtitlesEnabled: Boolean = true,
    val subtitleTextSizeSp: Float = 18f,
    val preferredSubtitleLang: String = "en",
    val savedSpeed: Float = 1.0f,
    val savedResizeMode: Int = 0,
    val savedBrightness: Float = -1f,
    val excludedFolders: Set<String> = emptySet()
)
