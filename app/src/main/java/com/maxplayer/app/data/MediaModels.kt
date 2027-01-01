package com.maxplayer.app.data

import android.net.Uri

data class VideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val folderName: String,
    val relativePath: String,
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
    AUTO_RESUME("Resume from where you left off"),
    START_OVER("Start from beginning")
}

enum class OrientationMode(val label: String) {
    AUTO("Auto rotation"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait"),
    LOCKED_LANDSCAPE("Locked horizontal"),
    LOCKED_PORTRAIT("Locked vertical")
}

enum class SortMode(val label: String) {
    DATE_DESC("Newest first"),
    NAME_ASC("Name (A–Z)"),
    SIZE_DESC("Largest first"),
    DURATION_DESC("Longest first")
}

enum class SubtitleColorPreset(val label: String, val argb: Int) {
    WHITE("White", 0xFFFFFFFF.toInt()),
    YELLOW("Yellow", 0xFFFFEB3B.toInt()),
    CYAN("Cyan", 0xFF00E5FF.toInt()),
    GREEN("Green", 0xFF69F0AE.toInt())
}

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val appLanguage: String = LanguageCatalog.AUTO_CODE,
    val showHistory: Boolean = true,
    val showMusicTab: Boolean = true,
    val showStatusBarInPlayback: Boolean = true,
    val orientationMode: OrientationMode = OrientationMode.AUTO,
    val resumeMode: ResumeMode = ResumeMode.ASK,
    val autoPlayNext: Boolean = true,
    val autoPip: Boolean = true,
    val seekIntervalSec: Int = 10,
    val doubleTapSeek: Boolean = true,
    val longPressSpeed: Float = 2.0f,
    val longPressVibration: Boolean = true,
    val tapRatioDirect: Boolean = true,
    val rememberBackgroundPlay: Boolean = false,
    val rememberSpeed: Boolean = true,
    val rememberRatio: Boolean = true,
    val rememberBrightness: Boolean = true,
    val defaultDecoder: DecoderMode = DecoderMode.AUTO,
    val preferredAudioLang: String = "",
    val audioLangCustomized: Boolean = false,
    val subtitlesEnabled: Boolean = true,
    val rememberSubtitleStyle: Boolean = true,
    val subtitleTextSizeSp: Float = 18f,
    val subtitleColor: SubtitleColorPreset = SubtitleColorPreset.WHITE,
    val subtitleBgOpaque: Boolean = true,
    val preferredSubtitleLang: String = "",
    val subtitleLangCustomized: Boolean = false,
    val savedSpeed: Float = 1.0f,
    val savedResizeMode: Int = 0,
    val savedBrightness: Float = -1f,
    val savedBackgroundPlay: Boolean = false,
    val excludedFolders: Set<String> = emptySet(),
    val privateUris: Set<String> = emptySet(),
    val privacyPinHash: String = ""
) {
    /**
     * Returns the remembered audio language if user customized it;
     * otherwise defaults automatically to the General language.
     */
    fun effectiveAudioLang(): String {
        return if (audioLangCustomized) {
            LanguageCatalog.normalizeMediaLangCode(preferredAudioLang)
        } else {
            LanguageCatalog.resolveGeneralToMediaCode(appLanguage)
        }
    }

    /**
     * Returns the remembered subtitle language if user customized it;
     * otherwise defaults automatically to the General language.
     */
    fun effectiveSubtitleLang(): String {
        return if (subtitleLangCustomized) {
            LanguageCatalog.normalizeMediaLangCode(preferredSubtitleLang)
        } else {
            LanguageCatalog.resolveGeneralToMediaCode(appLanguage)
        }
    }
}

enum class VideoViewMode {
    FOLDERS,
    ALL_VIDEOS,
    RECENT,
    DIRECTORIES,
    PRIVACY
}

data class HomeNavState(
    val selectedTab: Int = 0,
    val videoViewMode: VideoViewMode = VideoViewMode.FOLDERS,
    val selectedFolder: String? = null,
    val selectedDirectory: String? = null,
    val selectedPlaylistId: String? = null
)
