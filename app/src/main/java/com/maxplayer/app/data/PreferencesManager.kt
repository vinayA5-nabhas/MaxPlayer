package com.maxplayer.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

class PreferencesManager(context: Context) {

    private val prefs = context.getSharedPreferences("max_player_prefs", Context.MODE_PRIVATE)
    private val historyPrefs = context.getSharedPreferences("max_player_history", Context.MODE_PRIVATE)

    fun hashPin(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest("maxplayer_pin:$pin".toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun loadSettings(): AppSettings {
        val theme = runCatching {
            AppThemeMode.valueOf(prefs.getString("theme_mode", AppThemeMode.DARK.name)!!)
        }.getOrDefault(AppThemeMode.DARK)

        val resume = runCatching {
            ResumeMode.valueOf(prefs.getString("resume_mode", ResumeMode.ASK.name)!!)
        }.getOrDefault(ResumeMode.ASK)

        val orientation = when (val savedOrient = prefs.getString("orientation_mode", OrientationMode.AUTO.name)) {
            "LOCKED_LANDSCAPE" -> OrientationMode.LANDSCAPE
            "LOCKED_PORTRAIT" -> OrientationMode.PORTRAIT
            else -> runCatching { OrientationMode.valueOf(savedOrient ?: OrientationMode.AUTO.name) }
                .getOrDefault(OrientationMode.AUTO)
        }

        val decoder = runCatching {
            DecoderMode.valueOf(prefs.getString("default_decoder", DecoderMode.AUTO.name)!!)
        }.getOrDefault(DecoderMode.AUTO)

        val subColor = runCatching {
            SubtitleColorPreset.valueOf(prefs.getString("subtitle_color", SubtitleColorPreset.WHITE.name)!!)
        }.getOrDefault(SubtitleColorPreset.WHITE)

        return AppSettings(
            themeMode = theme,
            appLanguage = prefs.getString("app_language", LanguageCatalog.AUTO_CODE) ?: LanguageCatalog.AUTO_CODE,
            showHistory = prefs.getBoolean("show_history", true),
            showMusicTab = prefs.getBoolean("show_music_tab", true),
            showStatusBarInPlayback = prefs.getBoolean("show_status_bar", true),
            orientationMode = orientation,
            resumeMode = resume,
            autoPlayNext = prefs.getBoolean("auto_play_next", true),
            autoPip = prefs.getBoolean("auto_pip", true),
            seekIntervalSec = prefs.getInt("seek_interval_sec", 10),
            doubleTapSeek = prefs.getBoolean("double_tap_seek", true),
            longPressSpeed = prefs.getFloat("long_press_speed", 2.0f),
            longPressVibration = prefs.getBoolean("long_press_vibration", true),
            tapRatioDirect = prefs.getBoolean("tap_ratio_direct", true),
            rememberBackgroundPlay = prefs.getBoolean("remember_bg_play", false),
            rememberSpeed = prefs.getBoolean("remember_speed", true),
            rememberRatio = prefs.getBoolean("remember_ratio", true),
            rememberBrightness = prefs.getBoolean("remember_brightness", true),
            defaultDecoder = decoder,
            preferredAudioLang = prefs.getString("preferred_audio_lang", "") ?: "",
            audioLangCustomized = prefs.getBoolean("audio_lang_customized", false),
            subtitlesEnabled = prefs.getBoolean("subtitles_enabled", true),
            rememberSubtitleStyle = prefs.getBoolean("remember_subtitle_style", true),
            subtitleTextSizeSp = prefs.getFloat("subtitle_text_size", 18f),
            subtitleColor = subColor,
            subtitleBgOpaque = prefs.getBoolean("subtitle_bg_opaque", true),
            preferredSubtitleLang = prefs.getString("preferred_subtitle_lang", "") ?: "",
            subtitleLangCustomized = prefs.getBoolean("subtitle_lang_customized", false),
            savedSpeed = prefs.getFloat("saved_speed", 1.0f),
            savedResizeMode = prefs.getInt("saved_resize_mode", 0),
            savedBrightness = prefs.getFloat("saved_brightness", -1f),
            savedBackgroundPlay = prefs.getBoolean("saved_bg_play", false),
            excludedFolders = prefs.getStringSet("excluded_folders", emptySet())?.toSet() ?: emptySet(),
            hiddenUris = prefs.getStringSet("hidden_uris", emptySet())?.toSet() ?: emptySet(),
            privateUris = prefs.getStringSet("private_uris", emptySet())?.toSet() ?: emptySet(),
            privacyPinHash = prefs.getString("privacy_pin_hash", "") ?: "",
            eqEnabled = prefs.getBoolean("eq_enabled", false),
            eqPresetName = prefs.getString("eq_preset_name", "Custom") ?: "Custom",
            eqBandLevelsMb = parseBands(prefs.getString("eq_band_levels", "0,0,0,0,0")),
            eqReverbPreset = prefs.getInt("eq_reverb_preset", 0).coerceIn(0, 6),
            eqBassBoost = prefs.getInt("eq_bass_boost", 0).coerceIn(0, 1000),
            eqVirtualizer = prefs.getInt("eq_virtualizer", 0).coerceIn(0, 1000),
            eqCustomPresets = parseCustomPresets(prefs.getString("eq_custom_presets", "[]")),
            volumeBoostEnabled = prefs.getBoolean("volume_boost_enabled", false),
            homeMediaViewMode = prefs.getString("home_media_view_mode", "FOLDERS") ?: "FOLDERS",
            sortByField = prefs.getString("sort_by_field", "NAME") ?: "NAME",
            sortAscending = prefs.getBoolean("sort_ascending", true),
            showFieldDuration = prefs.getBoolean("show_field_duration", true),
            showFieldFolderDuration = prefs.getBoolean("show_field_folder_duration", true),
            showFieldExtension = prefs.getBoolean("show_field_extension", true),
            showFieldPath = prefs.getBoolean("show_field_path", false),
            showFieldProgress = prefs.getBoolean("show_field_progress", true),
            showFieldResolution = prefs.getBoolean("show_field_resolution", true),
            showFieldSize = prefs.getBoolean("show_field_size", true),
            showFieldThumbnail = prefs.getBoolean("show_field_thumbnail", true)
        )
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putString("theme_mode", settings.themeMode.name)
            .putString("app_language", settings.appLanguage)
            .putBoolean("show_history", settings.showHistory)
            .putBoolean("show_music_tab", settings.showMusicTab)
            .putBoolean("show_status_bar", settings.showStatusBarInPlayback)
            .putString("orientation_mode", settings.orientationMode.name)
            .putString("resume_mode", settings.resumeMode.name)
            .putBoolean("auto_play_next", settings.autoPlayNext)
            .putBoolean("auto_pip", settings.autoPip)
            .putInt("seek_interval_sec", settings.seekIntervalSec)
            .putBoolean("double_tap_seek", settings.doubleTapSeek)
            .putFloat("long_press_speed", settings.longPressSpeed)
            .putBoolean("long_press_vibration", settings.longPressVibration)
            .putBoolean("tap_ratio_direct", settings.tapRatioDirect)
            .putBoolean("remember_bg_play", settings.rememberBackgroundPlay)
            .putBoolean("remember_speed", settings.rememberSpeed)
            .putBoolean("remember_ratio", settings.rememberRatio)
            .putBoolean("remember_brightness", settings.rememberBrightness)
            .putString("default_decoder", settings.defaultDecoder.name)
            .putString("preferred_audio_lang", settings.preferredAudioLang)
            .putBoolean("audio_lang_customized", settings.audioLangCustomized)
            .putBoolean("subtitles_enabled", settings.subtitlesEnabled)
            .putBoolean("remember_subtitle_style", settings.rememberSubtitleStyle)
            .putFloat("subtitle_text_size", settings.subtitleTextSizeSp)
            .putString("subtitle_color", settings.subtitleColor.name)
            .putBoolean("subtitle_bg_opaque", settings.subtitleBgOpaque)
            .putString("preferred_subtitle_lang", settings.preferredSubtitleLang)
            .putBoolean("subtitle_lang_customized", settings.subtitleLangCustomized)
            .putFloat("saved_speed", settings.savedSpeed)
            .putInt("saved_resize_mode", settings.savedResizeMode)
            .putFloat("saved_brightness", settings.savedBrightness)
            .putBoolean("saved_bg_play", settings.savedBackgroundPlay)
            .putStringSet("excluded_folders", settings.excludedFolders)
            .putStringSet("hidden_uris", settings.hiddenUris)
            .putStringSet("private_uris", settings.privateUris)
            .putString("privacy_pin_hash", settings.privacyPinHash)
            .putBoolean("eq_enabled", settings.eqEnabled)
            .putString("eq_preset_name", settings.eqPresetName)
            .putString("eq_band_levels", settings.eqBandLevelsMb.joinToString(","))
            .putInt("eq_reverb_preset", settings.eqReverbPreset)
            .putInt("eq_bass_boost", settings.eqBassBoost)
            .putInt("eq_virtualizer", settings.eqVirtualizer)
            .putString("eq_custom_presets", serializeCustomPresets(settings.eqCustomPresets))
            .putBoolean("volume_boost_enabled", settings.volumeBoostEnabled)
            .putString("home_media_view_mode", settings.homeMediaViewMode)
            .putString("sort_by_field", settings.sortByField)
            .putBoolean("sort_ascending", settings.sortAscending)
            .putBoolean("show_field_duration", settings.showFieldDuration)
            .putBoolean("show_field_folder_duration", settings.showFieldFolderDuration)
            .putBoolean("show_field_extension", settings.showFieldExtension)
            .putBoolean("show_field_path", settings.showFieldPath)
            .putBoolean("show_field_progress", settings.showFieldProgress)
            .putBoolean("show_field_resolution", settings.showFieldResolution)
            .putBoolean("show_field_size", settings.showFieldSize)
            .putBoolean("show_field_thumbnail", settings.showFieldThumbnail)
            .apply()
    }

    fun savePlaybackPosition(uriString: String, positionMs: Long, durationMs: Long) {
        if (durationMs <= 0L) return
        val stored = if (positionMs > (durationMs * 0.96).toLong()) 0L else positionMs
        historyPrefs.edit()
            .putLong("pos_$uriString", stored)
            .putLong("dur_$uriString", durationMs)
            .apply()
    }

    fun getPlaybackPosition(uriString: String): Long {
        return historyPrefs.getLong("pos_$uriString", 0L)
    }

    fun getAllPositions(): Map<String, Long> {
        return historyPrefs.all.entries
            .filter { it.key.startsWith("pos_") && it.value is Long }
            .associate { it.key.removePrefix("pos_") to (it.value as Long) }
    }

    fun getAllDurations(): Map<String, Long> {
        return historyPrefs.all.entries
            .filter { it.key.startsWith("dur_") && it.value is Long }
            .associate { it.key.removePrefix("dur_") to (it.value as Long) }
    }

    fun loadPlaylists(): List<UserPlaylist> {
        val raw = prefs.getString("user_playlists", null)
        if (raw.isNullOrBlank()) {
            return listOf(UserPlaylist(id = "favorites", name = "My Favorites", itemUris = emptyList()))
        }
        return runCatching {
            val arr = JSONArray(raw)
            val result = mutableListOf<UserPlaylist>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val itemsJson = obj.optJSONArray("items") ?: JSONArray()
                val uris = mutableListOf<String>()
                for (j in 0 until itemsJson.length()) {
                    uris.add(itemsJson.getString(j))
                }
                result.add(
                    UserPlaylist(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        itemUris = uris
                    )
                )
            }
            if (result.none { it.id == "favorites" }) {
                result.add(0, UserPlaylist("favorites", "My Favorites", emptyList()))
            }
            result
        }.getOrElse {
            listOf(UserPlaylist(id = "favorites", name = "My Favorites", itemUris = emptyList()))
        }
    }

    fun savePlaylists(playlists: List<UserPlaylist>) {
        val arr = JSONArray()
        playlists.forEach { pl ->
            val obj = JSONObject()
            obj.put("id", pl.id)
            obj.put("name", pl.name)
            val items = JSONArray()
            pl.itemUris.forEach { items.put(it) }
            obj.put("items", items)
            arr.put(obj)
        }
        prefs.edit().putString("user_playlists", arr.toString()).apply()
    }

    fun createPlaylist(name: String): List<UserPlaylist> {
        val current = loadPlaylists().toMutableList()
        current.add(UserPlaylist(id = UUID.randomUUID().toString(), name = name.trim(), itemUris = emptyList()))
        savePlaylists(current)
        return current
    }

    fun toggleItemInPlaylist(playlistId: String, uriString: String): List<UserPlaylist> {
        val current = loadPlaylists().map { pl ->
            if (pl.id == playlistId) {
                val updated = if (uriString in pl.itemUris) pl.itemUris - uriString else pl.itemUris + uriString
                pl.copy(itemUris = updated)
            } else pl
        }
        savePlaylists(current)
        return current
    }

    fun addItemsToPlaylist(playlistId: String, uris: Collection<String>): List<UserPlaylist> {
        val current = loadPlaylists().map { pl ->
            if (pl.id == playlistId) {
                pl.copy(itemUris = (pl.itemUris + uris).distinct())
            } else pl
        }
        savePlaylists(current)
        return current
    }

    fun deletePlaylist(playlistId: String): List<UserPlaylist> {
        if (playlistId == "favorites") return loadPlaylists()
        val updated = loadPlaylists().filterNot { it.id == playlistId }
        savePlaylists(updated)
        return updated
    }

    fun removeItemsFromAllPlaylists(urisToRemove: Set<String>): List<UserPlaylist> {
        if (urisToRemove.isEmpty()) return loadPlaylists()
        val updated = loadPlaylists().map { pl ->
            pl.copy(itemUris = pl.itemUris.filterNot { it in urisToRemove })
        }
        savePlaylists(updated)
        return updated
    }

    // Track when each video URI was first discovered so the NEW badge stays for 48 hours
    private val firstSeenPrefs = context.getSharedPreferences("max_player_first_seen", Context.MODE_PRIVATE)

    fun recordAndGetFirstSeenMap(videoUris: Collection<String>): Map<String, Long> {
        val now = System.currentTimeMillis()
        val editor = firstSeenPrefs.edit()
        var changed = false
        for (uri in videoUris) {
            if (!firstSeenPrefs.contains(uri)) {
                editor.putLong(uri, now)
                changed = true
            }
        }
        if (changed) editor.apply()
        return firstSeenPrefs.all.entries
            .mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }
            .toMap()
    }

    // Track which videos have been played so their NEW badge is removed immediately on playback
    private val playedPrefs = context.getSharedPreferences("max_player_played", Context.MODE_PRIVATE)

    fun markVideoPlayed(uriString: String) {
        if (!playedPrefs.getBoolean(uriString, false)) {
            playedPrefs.edit().putBoolean(uriString, true).apply()
        }
    }

    fun getPlayedUris(): Set<String> {
        return playedPrefs.all.entries
            .filter { it.value == true }
            .map { it.key }
            .toSet()
    }

    private fun parseBands(raw: String?): List<Int> {
        val parsed = raw.orEmpty()
            .split(",")
            .mapNotNull { it.trim().toIntOrNull()?.coerceIn(-1500, 1500) }
        return if (parsed.size == 5) parsed else listOf(0, 0, 0, 0, 0)
    }

    private fun parseCustomPresets(raw: String?): List<EqPreset> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val result = mutableListOf<EqPreset>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val name = obj.optString("name", "").trim()
                val bands = parseBands(obj.optString("bands", "0,0,0,0,0"))
                if (name.isNotEmpty()) {
                    result.add(EqPreset(name = name, bandsMb = bands, isCustom = true))
                }
            }
            result
        }.getOrDefault(emptyList())
    }

    private fun serializeCustomPresets(presets: List<EqPreset>): String {
        val arr = JSONArray()
        presets.forEach { preset ->
            arr.put(
                JSONObject().apply {
                    put("name", preset.name)
                    put("bands", preset.bandsMb.joinToString(","))
                }
            )
        }
        return arr.toString()
    }

    fun getLastNotifiedUpdateTag(): String = prefs.getString("last_notified_update_tag", "") ?: ""
    fun setLastNotifiedUpdateTag(tag: String) {
        prefs.edit().putString("last_notified_update_tag", tag).apply()
    }

    fun getSkippedUpdateTag(): String = prefs.getString("skipped_update_tag", "") ?: ""
    fun setSkippedUpdateTag(tag: String) {
        prefs.edit().putString("skipped_update_tag", tag).apply()
    }
}
