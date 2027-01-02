package com.maxplayer.app.data

import android.net.Uri

data class PlayerQueueItem(
    val uri: Uri,
    val title: String,
    val durationMs: Long = 0L,
    val filePath: String? = null,
    val queueId: String = java.util.UUID.randomUUID().toString()
)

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
    val height: Int = 0,
    val filePath: String? = null
)

data class AudioItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val folderName: String,
    val durationMs: Long,
    val albumId: Long = 0L,
    val sizeBytes: Long = 0L,
    val dateAddedSec: Long = 0L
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
    val hiddenUris: Set<String> = emptySet(),
    val privateUris: Set<String> = emptySet(),
    val privacyPinHash: String = "",
    val eqEnabled: Boolean = false,
    val eqPresetName: String = "Custom",
    val eqBandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val eqReverbPreset: Int = 0,
    val eqBassBoost: Int = 0,
    val eqVirtualizer: Int = 0,
    val eqCustomPresets: List<EqPreset> = emptyList(),
    val volumeBoostEnabled: Boolean = false,
    val homeMediaViewMode: String = "FOLDERS", // FOLDERS or VIDEOS
    val sortByField: String = "NAME", // NAME, DURATION, DATE, SIZE, LOCATION
    val sortAscending: Boolean = true,
    val showFieldDuration: Boolean = true,
    val showFieldFolderDuration: Boolean = true,
    val showFieldExtension: Boolean = true,
    val showFieldPath: Boolean = false,
    val showFieldProgress: Boolean = true,
    val showFieldResolution: Boolean = true,
    val showFieldSize: Boolean = true,
    val showFieldThumbnail: Boolean = true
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

data class EqPreset(
    val name: String,
    val bandsMb: List<Int>,
    val isCustom: Boolean = false
)

enum class ReverbPresetOption(val label: String, val androidPreset: Short) {
    NONE("None", 0),
    SMALL_ROOM("Small Room", 1),
    MEDIUM_ROOM("Medium Room", 2),
    LARGE_ROOM("Large Room", 3),
    MEDIUM_HALL("Medium Hall", 4),
    LARGE_HALL("Large Hall", 5),
    PLATE("Plate", 6);

    companion object {
        fun fromPreset(preset: Int): ReverbPresetOption =
            entries.firstOrNull { it.androidPreset.toInt() == preset } ?: NONE
    }
}

object EqPresetCatalog {
    val defaultFrequencies: List<String> = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")

    // Levels in millibels (100 mB = 1 dB), matching standard 5-band Android Equalizer
    val builtInPresets: List<EqPreset> = listOf(
        EqPreset("Normal", listOf(300, 0, 0, 0, 300)),
        EqPreset("Classical", listOf(500, 300, -200, 400, 400)),
        EqPreset("Dance", listOf(600, 0, 200, 400, 100)),
        EqPreset("Flat", listOf(0, 0, 0, 0, 0)),
        EqPreset("Folk", listOf(300, 0, 0, 200, -100)),
        EqPreset("Heavy Metal", listOf(400, 100, 900, 300, 0)),
        EqPreset("Hip Hop", listOf(500, 300, 0, 100, 300)),
        EqPreset("Jazz", listOf(400, 200, -200, 200, 500)),
        EqPreset("Pop", listOf(-100, 200, 500, 100, -200)),
        EqPreset("Rock", listOf(500, 300, -100, 300, 500)),
        EqPreset("Vocal", listOf(-200, 0, 400, 300, 100))
    )
}
