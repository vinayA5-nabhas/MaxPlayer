package com.maxplayer.app.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

data class PlaybackErrorDiagnosis(
    val title: String,
    val message: String,
    val isIncompleteFile: Boolean = false
)

object MediaRepository {

    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v",
        "3gp", "3g2", "ts", "m2ts", "mts", "vob", "ogv", "mpg",
        "mpeg", "rmvb", "asf", "f4v", "divx", "m2v"
    )

    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "wma",
        "amr", "alac", "aiff", "mid", "midi", "mka"
    )

    private val SKIPPED_DIR_NAMES = setOf(
        ".thumbnails", ".trash", ".trashed", ".cache", "cache",
        ".android_secure", "lost+found"
    )

    fun hasAllFilesPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    private fun getStorageRoots(context: Context): List<File> {
        val roots = linkedSetOf<File>()

        runCatching {
            val primary = Environment.getExternalStorageDirectory()
            if (primary != null && primary.exists() && primary.canRead()) {
                roots.add(primary)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val sm = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
                sm.storageVolumes.forEach { vol ->
                    val dir = vol.directory
                    if (dir != null && dir.exists() && dir.canRead()) {
                        roots.add(dir)
                    }
                }
            }
        }

        // Also check secondary storage mounts from getExternalFilesDirs
        runCatching {
            context.getExternalFilesDirs(null).forEach { appDir ->
                val path = appDir?.absolutePath ?: return@forEach
                val idx = path.indexOf("/Android/data")
                if (idx > 0) {
                    val volRoot = File(path.substring(0, idx))
                    if (volRoot.exists() && volRoot.canRead()) {
                        roots.add(volRoot)
                    }
                }
            }
        }

        return roots.toList()
    }

    private fun shouldSkipDirectory(dir: File): Boolean {
        val nameLower = dir.name.lowercase(Locale.US)
        if (nameLower in SKIPPED_DIR_NAMES) return true
        val pathLower = dir.absolutePath.lowercase(Locale.US)
        // Android blocks direct reads inside /Android/data and /Android/obb even with All Files Access
        if (pathLower.endsWith("/android/data") || pathLower.endsWith("/android/obb")) return true
        return false
    }

    private fun scanFilesByExtension(roots: List<File>, extensions: Set<String>): List<File> {
        val discovered = mutableListOf<File>()
        val visited = HashSet<String>()
        val stack = ArrayDeque<File>()

        roots.forEach { root ->
            val canonical = runCatching { root.canonicalPath }.getOrDefault(root.absolutePath)
            if (visited.add(canonical)) {
                stack.addLast(root)
            }
        }

        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            val children = runCatching { current.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    if (!shouldSkipDirectory(child)) {
                        val canonical = runCatching { child.canonicalPath }.getOrDefault(child.absolutePath)
                        if (visited.add(canonical)) {
                            stack.addLast(child)
                        }
                    }
                } else if (child.isFile && child.length() > 0L) {
                    val ext = child.extension.lowercase(Locale.US)
                    if (ext in extensions) {
                        discovered.add(child)
                    }
                }
            }
        }
        return discovered
    }

    suspend fun loadVideos(context: Context): List<VideoItem> = withContext(Dispatchers.IO) {
        val mediaStoreByPath = LinkedHashMap<String, VideoItem>()
        val fallbackList = mutableListOf<VideoItem>()

        // 1. Fast pass from MediaStore to reuse indexed duration/resolution metadata
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            @Suppress("DEPRECATION")
            add(MediaStore.Video.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        try {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val folderCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val folder = cursor.getString(folderCol) ?: "Internal Storage"
                    val relPath = if (relPathCol >= 0) {
                        cursor.getString(relPathCol)?.trimEnd('/') ?: folder
                    } else folder
                    val rawPath = if (dataCol >= 0) cursor.getString(dataCol) else null

                    val item = VideoItem(
                        id = id,
                        uri = uri,
                        title = cursor.getString(nameCol) ?: "Unknown Video",
                        folderName = folder,
                        relativePath = relPath.ifBlank { folder },
                        durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                        sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                        dateAddedSec = cursor.getLong(dateCol),
                        width = if (widthCol >= 0) cursor.getInt(widthCol) else 0,
                        height = if (heightCol >= 0) cursor.getInt(heightCol) else 0,
                        filePath = rawPath
                    )

                    if (!rawPath.isNullOrBlank()) {
                        val key = runCatching { File(rawPath).canonicalPath }.getOrDefault(rawPath)
                        mediaStoreByPath[key] = item
                    } else {
                        fallbackList.add(item)
                    }
                }
            }
        } catch (_: SecurityException) {
            // Will rely on All Files Access scan below
        }

        // 2. Deep full-storage filesystem scan (finds MKV, .nomedia folders, Telegram/Downloads, SD/OTG)
        val merged = LinkedHashMap<String, VideoItem>()
        val roots = getStorageRoots(context)
        val primaryRootPath = runCatching { Environment.getExternalStorageDirectory().absolutePath }.getOrDefault("")
        var nextFsId = -1L
        var probedCount = 0

        if (roots.isNotEmpty()) {
            val diskFiles = scanFilesByExtension(roots, VIDEO_EXTENSIONS)
            for (file in diskFiles) {
                val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                val existing = mediaStoreByPath[canonical]
                if (existing != null) {
                    val preferFileUri = hasAllFilesPermission() && file.exists() && file.canRead()
                    merged[canonical] = existing.copy(
                        uri = if (preferFileUri) Uri.fromFile(file) else existing.uri,
                        filePath = file.absolutePath
                    )
                } else {
                    val parent = file.parentFile
                    val folderName = parent?.name?.ifBlank { "Internal Storage" } ?: "Internal Storage"
                    val relPath = parent?.absolutePath
                        ?.removePrefix(primaryRootPath)
                        ?.trimStart('/')
                        ?.ifBlank { "Internal Storage" }
                        ?: folderName

                    var durationMs = 0L
                    var width = 0
                    var height = 0
                    // Extract duration & resolution for unindexed files (capped to keep initial scan fast)
                    if (probedCount < 120) {
                        probedCount++
                        val retriever = MediaMetadataRetriever()
                        runCatching {
                            retriever.setDataSource(file.absolutePath)
                            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                        }
                        runCatching { retriever.release() }
                    }

                    merged[canonical] = VideoItem(
                        id = nextFsId--,
                        uri = Uri.fromFile(file),
                        title = file.name,
                        folderName = folderName,
                        relativePath = relPath,
                        durationMs = durationMs.coerceAtLeast(0L),
                        sizeBytes = file.length().coerceAtLeast(0L),
                        dateAddedSec = file.lastModified() / 1000L,
                        width = width,
                        height = height,
                        filePath = file.absolutePath
                    )
                }
            }
        }

        // Include any MediaStore entries not visited on disk (skip ghost entries if All Files Access sees they are deleted)
        val allFilesGranted = hasAllFilesPermission()
        mediaStoreByPath.forEach { (k, v) ->
            if (k !in merged) {
                val diskFile = File(k)
                if (!allFilesGranted || diskFile.exists()) {
                    val preferFileUri = allFilesGranted && diskFile.exists() && diskFile.canRead()
                    merged[k] = v.copy(
                        uri = if (preferFileUri) Uri.fromFile(diskFile) else v.uri,
                        filePath = v.filePath ?: k
                    )
                }
            }
        }

        (merged.values + fallbackList).sortedByDescending { it.dateAddedSec }
    }

    suspend fun loadAudio(context: Context): List<AudioItem> = withContext(Dispatchers.IO) {
        val mediaStoreByPath = LinkedHashMap<String, AudioItem>()
        val fallbackList = mutableListOf<AudioItem>()

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            @Suppress("DEPRECATION")
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_RINGTONE} = 0 AND ${MediaStore.Audio.Media.IS_NOTIFICATION} = 0 AND ${MediaStore.Audio.Media.IS_ALARM} = 0"

        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val folderCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                } else -1
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val rawPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) else null
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol) else null
                    val title = rawTitle?.takeIf { it.isNotBlank() }
                        ?: displayName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                        ?: "Unknown Track"
                    val rawArtist = if (artistCol >= 0) cursor.getString(artistCol) else null
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist
                    val rawAlbum = if (albumCol >= 0) cursor.getString(albumCol) else null
                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") "Unknown Album" else rawAlbum
                    val folder = (if (folderCol >= 0) cursor.getString(folderCol) else null)
                        ?.takeIf { it.isNotBlank() }
                        ?: rawPath?.let { File(it).parentFile?.name }
                        ?: "Music"

                    val item = AudioItem(
                        id = id,
                        uri = uri,
                        title = title,
                        artist = artist,
                        album = album,
                        folderName = folder,
                        durationMs = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L,
                        albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol).coerceAtLeast(0L) else 0L,
                        sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L,
                        dateAddedSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    )
                    if (!rawPath.isNullOrBlank()) {
                        val key = runCatching { File(rawPath).canonicalPath }.getOrDefault(rawPath)
                        mediaStoreByPath[key] = item
                    } else {
                        fallbackList.add(item)
                    }
                }
            }
        } catch (_: SecurityException) {
            // Rely on All Files Access scan below
        }

        val merged = LinkedHashMap<String, AudioItem>()
        val roots = getStorageRoots(context)
        var nextFsId = -1L
        var probedCount = 0

        if (roots.isNotEmpty()) {
            val diskFiles = scanFilesByExtension(roots, AUDIO_EXTENSIONS)
            for (file in diskFiles) {
                val parentLower = file.parentFile?.name?.lowercase(Locale.US) ?: ""
                if (parentLower in setOf("ringtones", "notifications", "alarms")) continue

                val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                val existing = mediaStoreByPath[canonical]
                if (existing != null) {
                    val preferFileUri = hasAllFilesPermission() && file.exists() && file.canRead()
                    merged[canonical] = if (preferFileUri) existing.copy(uri = Uri.fromFile(file)) else existing
                } else {
                    var title = file.nameWithoutExtension.ifBlank { file.name }
                    var artist = "Unknown Artist"
                    var album = file.parentFile?.name ?: "Music"
                    var durationMs = 0L

                    if (probedCount < 100) {
                        probedCount++
                        val retriever = MediaMetadataRetriever()
                        runCatching {
                            retriever.setDataSource(file.absolutePath)
                            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                                ?.takeIf { it.isNotBlank() }?.let { title = it }
                            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                                ?.takeIf { it.isNotBlank() }?.let { artist = it }
                            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                                ?.takeIf { it.isNotBlank() }?.let { album = it }
                            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                ?.toLongOrNull() ?: 0L
                        }
                        runCatching { retriever.release() }
                    }

                    merged[canonical] = AudioItem(
                        id = nextFsId--,
                        uri = Uri.fromFile(file),
                        title = title,
                        artist = artist,
                        album = album,
                        folderName = file.parentFile?.name ?: "Music",
                        durationMs = durationMs.coerceAtLeast(0L),
                        albumId = 0L,
                        sizeBytes = file.length().coerceAtLeast(0L),
                        dateAddedSec = file.lastModified() / 1000L
                    )
                }
            }
        }

        mediaStoreByPath.forEach { (k, v) ->
            if (k !in merged) merged[k] = v
        }

        (merged.values + fallbackList).sortedBy { it.title.lowercase(Locale.US) }
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "00:00"
        val totalSeconds = ms / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatSize(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            String.format(Locale.US, "%.2f GB", mb / 1024.0)
        } else {
            String.format(Locale.US, "%.1f MB", mb)
        }
    }

    private const val CACHE_FILE_NAME = "maxplayer_media_cache_v1.json"

    suspend fun loadCachedLibrary(context: Context): Pair<List<VideoItem>, List<AudioItem>>? = withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, CACHE_FILE_NAME)
        if (!file.exists()) return@withContext null
        runCatching {
            val root = JSONObject(file.readText())
            val vArr = root.optJSONArray("videos") ?: JSONArray()
            val aArr = root.optJSONArray("audios") ?: JSONArray()

            val videos = ArrayList<VideoItem>(vArr.length())
            for (i in 0 until vArr.length()) {
                val o = vArr.getJSONObject(i)
                videos.add(
                    VideoItem(
                        id = o.optLong("id", -(i + 1L)),
                        uri = Uri.parse(o.getString("uri")),
                        title = o.getString("title"),
                        folderName = o.optString("folder", "Internal Storage"),
                        relativePath = o.optString("relPath", "Internal Storage"),
                        durationMs = o.optLong("dur", 0L),
                        sizeBytes = o.optLong("size", 0L),
                        dateAddedSec = o.optLong("date", 0L),
                        width = o.optInt("w", 0),
                        height = o.optInt("h", 0),
                        filePath = o.optString("path", "").ifBlank { null }
                    )
                )
            }

            val audios = ArrayList<AudioItem>(aArr.length())
            for (i in 0 until aArr.length()) {
                val o = aArr.getJSONObject(i)
                audios.add(
                    AudioItem(
                        id = o.optLong("id", -(i + 1L)),
                        uri = Uri.parse(o.getString("uri")),
                        title = o.getString("title"),
                        artist = o.optString("artist", "Unknown Artist"),
                        album = o.optString("album", "Music"),
                        folderName = o.optString("folder", "Music"),
                        durationMs = o.optLong("dur", 0L),
                        albumId = o.optLong("albumId", 0L),
                        sizeBytes = o.optLong("size", 0L),
                        dateAddedSec = o.optLong("date", 0L)
                    )
                )
            }
            Pair(videos, audios)
        }.getOrNull()
    }

    suspend fun saveCachedLibrary(context: Context, videos: List<VideoItem>, audios: List<AudioItem>) = withContext(Dispatchers.IO) {
        runCatching {
            val vArr = JSONArray()
            videos.forEach { v ->
                vArr.put(
                    JSONObject().apply {
                        put("id", v.id)
                        put("uri", v.uri.toString())
                        put("title", v.title)
                        put("folder", v.folderName)
                        put("relPath", v.relativePath)
                        put("dur", v.durationMs)
                        put("size", v.sizeBytes)
                        put("date", v.dateAddedSec)
                        put("w", v.width)
                        put("h", v.height)
                        if (!v.filePath.isNullOrBlank()) put("path", v.filePath)
                    }
                )
            }
            val aArr = JSONArray()
            audios.forEach { a ->
                aArr.put(
                    JSONObject().apply {
                        put("id", a.id)
                        put("uri", a.uri.toString())
                        put("title", a.title)
                        put("artist", a.artist)
                        put("album", a.album)
                        put("folder", a.folderName)
                        put("dur", a.durationMs)
                        put("albumId", a.albumId)
                        put("size", a.sizeBytes)
                        put("date", a.dateAddedSec)
                    }
                )
            }
            val root = JSONObject().apply {
                put("videos", vArr)
                put("audios", aArr)
            }
            File(context.cacheDir, CACHE_FILE_NAME).writeText(root.toString())
        }
    }

    /**
     * Ultra-fast MediaStore-only video scan (~50ms) used on cold launch before
     * the deep full-storage filesystem scan runs silently in the background.
     */
    suspend fun loadVideosFast(context: Context): List<VideoItem> = withContext(Dispatchers.IO) {
        val list = mutableListOf<VideoItem>()
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            @Suppress("DEPRECATION")
            add(MediaStore.Video.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        try {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val folderCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val folder = cursor.getString(folderCol) ?: "Internal Storage"
                    val relPath = if (relPathCol >= 0) {
                        cursor.getString(relPathCol)?.trimEnd('/') ?: folder
                    } else folder
                    val rawPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val diskFile = rawPath?.let { File(it) }
                    val effectiveUri = if (hasAllFilesPermission() && diskFile != null && diskFile.exists() && diskFile.canRead()) {
                        Uri.fromFile(diskFile)
                    } else uri
                    list.add(
                        VideoItem(
                            id = id,
                            uri = effectiveUri,
                            title = cursor.getString(nameCol) ?: "Unknown Video",
                            folderName = folder,
                            relativePath = relPath.ifBlank { folder },
                            durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                            sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            dateAddedSec = cursor.getLong(dateCol),
                            width = if (widthCol >= 0) cursor.getInt(widthCol) else 0,
                            height = if (heightCol >= 0) cursor.getInt(heightCol) else 0,
                            filePath = rawPath
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted yet
        }
        list
    }

    private fun resolvePhysicalFile(context: Context, uri: Uri): File? {
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            return File(uri.path!!)
        }
        if (uri.scheme == "content") {
            @Suppress("DEPRECATION")
            val projection = arrayOf(MediaStore.Video.Media.DATA)
            runCatching {
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        @Suppress("DEPRECATION")
                        val col = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                        if (col >= 0) {
                            val path = cursor.getString(col)
                            if (!path.isNullOrBlank()) return File(path)
                        }
                    }
                }
            }
        }
        return null
    }

    /**
     * Permanently deletes ONLY the specified video files from device storage & MediaStore.
     * Never deletes folders or any non-video files (images, PDFs, subtitles, documents, etc.).
     * Returns the set of video URI strings that were successfully deleted.
     */
    suspend fun deleteVideos(
        context: Context,
        targets: List<VideoItem>
    ): Set<String> = withContext(Dispatchers.IO) {
        val deletedUris = linkedSetOf<String>()

        for (video in targets) {
            val file = resolvePhysicalFile(context, video.uri)
            var removed = false

            // 1. Delete physical video file directly (strictly guarded to video extensions & regular files)
            if (file != null && file.isFile && file.extension.lowercase(Locale.US) in VIDEO_EXTENSIONS) {
                if (file.exists()) {
                    if (runCatching { file.delete() }.getOrDefault(false)) {
                        removed = true
                    }
                } else {
                    removed = true
                }
            } else if (file != null && !file.exists()) {
                removed = true
            }

            // 2. Remove entry from MediaStore so OS index stays completely in sync
            if (video.uri.scheme == "content") {
                val rows = runCatching { context.contentResolver.delete(video.uri, null, null) }.getOrDefault(0)
                if (rows > 0) removed = true
            } else if (file != null && file.extension.lowercase(Locale.US) in VIDEO_EXTENSIONS) {
                runCatching {
                    @Suppress("DEPRECATION")
                    context.contentResolver.delete(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        "${MediaStore.Video.Media.DATA} = ?",
                        arrayOf(file.absolutePath)
                    )
                }
            }

            if (removed) {
                deletedUris.add(video.uri.toString())
            }
        }

        deletedUris
    }

    /**
     * Converts video URIs into Share-safe content:// URIs using FileProvider for file:// items.
     */
    fun resolveShareableUris(context: Context, targets: List<VideoItem>): ArrayList<Uri> {
        val result = ArrayList<Uri>(targets.size)
        val authority = "${context.packageName}.fileprovider"
        for (video in targets) {
            if (video.uri.scheme == "content") {
                result.add(video.uri)
            } else if (video.uri.scheme == "file" && !video.uri.path.isNullOrBlank()) {
                val file = File(video.uri.path!!)
                if (file.exists()) {
                    runCatching {
                        result.add(FileProvider.getUriForFile(context, authority, file))
                    }
                }
            }
        }
        return result
    }

    private fun uniqueTargetFile(destDir: File, fileName: String): File {
        var candidate = File(destDir, fileName)
        if (!candidate.exists()) return candidate
        val base = fileName.substringBeforeLast('.', fileName)
        val ext = fileName.substringAfterLast('.', "")
        var idx = 1
        while (candidate.exists()) {
            val nextName = if (ext.isNotEmpty()) "$base ($idx).$ext" else "$base ($idx)"
            candidate = File(destDir, nextName)
            idx++
        }
        return candidate
    }

    /**
     * Renames a video file on storage (preserving its original extension) and refreshes MediaStore.
     */
    suspend fun renameVideo(
        context: Context,
        video: VideoItem,
        newNameInput: String
    ): Boolean = withContext(Dispatchers.IO) {
        val src = resolvePhysicalFile(context, video.uri) ?: return@withContext false
        if (!src.exists() || !src.isFile) return@withContext false
        val parent = src.parentFile ?: return@withContext false

        val sanitized = newNameInput.trim().replace(Regex("[\\/:*?\"<>|]"), "_")
        if (sanitized.isEmpty()) return@withContext false

        val origExt = src.extension
        val finalName = if (origExt.isNotEmpty() && !sanitized.endsWith(".$origExt", ignoreCase = true)) {
            "$sanitized.$origExt"
        } else {
            sanitized
        }
        val dest = File(parent, finalName)
        if (dest.absolutePath == src.absolutePath || dest.exists()) return@withContext false

        val renamed = runCatching { src.renameTo(dest) }.getOrDefault(false)
        if (renamed) {
            runCatching {
                if (video.uri.scheme == "content") {
                    context.contentResolver.delete(video.uri, null, null)
                }
                MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), null, null)
            }
        }
        renamed
    }

    /**
     * Copies selected video files into [destDir] without deleting the originals.
     */
    suspend fun copyVideos(
        context: Context,
        targets: List<VideoItem>,
        destDir: File
    ): Int = withContext(Dispatchers.IO) {
        if (!destDir.exists()) destDir.mkdirs()
        if (!destDir.isDirectory) return@withContext 0

        var copiedCount = 0
        val scannedPaths = mutableListOf<String>()
        for (video in targets) {
            val src = resolvePhysicalFile(context, video.uri) ?: continue
            if (!src.exists() || !src.isFile) continue
            val dest = uniqueTargetFile(destDir, src.name)
            val ok = runCatching {
                src.inputStream().use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                }
                true
            }.getOrDefault(false)
            if (ok) {
                copiedCount++
                scannedPaths.add(dest.absolutePath)
            }
        }
        if (scannedPaths.isNotEmpty()) {
            runCatching {
                MediaScannerConnection.scanFile(context, scannedPaths.toTypedArray(), null, null)
            }
        }
        copiedCount
    }

    /**
     * Moves selected video files into [destDir] (fast rename on same volume, copy+delete fallback across volumes).
     */
    suspend fun moveVideos(
        context: Context,
        targets: List<VideoItem>,
        destDir: File
    ): Int = withContext(Dispatchers.IO) {
        if (!destDir.exists()) destDir.mkdirs()
        if (!destDir.isDirectory) return@withContext 0

        var movedCount = 0
        val scannedPaths = mutableListOf<String>()
        for (video in targets) {
            val src = resolvePhysicalFile(context, video.uri) ?: continue
            if (!src.exists() || !src.isFile) continue
            if (src.parentFile?.canonicalPath == destDir.canonicalPath) continue

            val dest = uniqueTargetFile(destDir, src.name)
            var moved = runCatching { src.renameTo(dest) }.getOrDefault(false)
            if (!moved) {
                val copied = runCatching {
                    src.inputStream().use { input ->
                        dest.outputStream().use { output ->
                            input.copyTo(output, bufferSize = 64 * 1024)
                        }
                    }
                    true
                }.getOrDefault(false)
                if (copied) {
                    runCatching { src.delete() }
                    moved = true
                }
            }

            if (moved) {
                movedCount++
                scannedPaths.add(dest.absolutePath)
                runCatching {
                    if (video.uri.scheme == "content") {
                        context.contentResolver.delete(video.uri, null, null)
                    } else {
                        @Suppress("DEPRECATION")
                        context.contentResolver.delete(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                            "${MediaStore.Video.Media.DATA} = ?",
                            arrayOf(src.absolutePath)
                        )
                    }
                }
            }
        }
        if (scannedPaths.isNotEmpty()) {
            runCatching {
                MediaScannerConnection.scanFile(context, scannedPaths.toTypedArray(), null, null)
            }
        }
        movedCount
    }

    /**
     * Returns selectable destination folders (existing video folders + standard Movies/Download/DCIM directories).
     */
    fun getDestinationFolders(context: Context, videos: List<VideoItem>): List<File> {
        val dirs = linkedMapOf<String, File>()
        val primary = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
        if (primary != null && primary.exists()) {
            listOf("Movies", "Download", "DCIM/Camera", "Videos").forEach { sub ->
                val f = File(primary, sub)
                if (f.exists() && f.isDirectory) {
                    dirs[f.absolutePath] = f
                }
            }
        }
        for (v in videos) {
            val f = resolvePhysicalFile(context, v.uri)?.parentFile
            if (f != null && f.exists() && f.isDirectory) {
                dirs[f.absolutePath] = f
            }
        }
        return dirs.values.sortedBy { it.name.lowercase(Locale.US) }
    }

    private fun resolvePhysicalAudioFile(context: Context, uri: Uri): File? {
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            return File(uri.path!!)
        }
        if (uri.scheme == "content") {
            @Suppress("DEPRECATION")
            val projection = arrayOf(MediaStore.Audio.Media.DATA)
            runCatching {
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        @Suppress("DEPRECATION")
                        val col = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                        if (col >= 0) {
                            val path = cursor.getString(col)
                            if (!path.isNullOrBlank()) return File(path)
                        }
                    }
                }
            }
        }
        return null
    }

    /**
     * Permanently deletes ONLY the specified audio files from device storage & MediaStore.
     * Strictly guarded to AUDIO_EXTENSIONS so folders and non-audio files are never touched.
     */
    suspend fun deleteAudios(
        context: Context,
        targets: List<AudioItem>
    ): Set<String> = withContext(Dispatchers.IO) {
        val deletedUris = linkedSetOf<String>()

        for (audio in targets) {
            val file = resolvePhysicalAudioFile(context, audio.uri)
            var removed = false

            if (file != null && file.isFile && file.extension.lowercase(Locale.US) in AUDIO_EXTENSIONS) {
                if (file.exists()) {
                    if (runCatching { file.delete() }.getOrDefault(false)) {
                        removed = true
                    }
                } else {
                    removed = true
                }
            } else if (file != null && !file.exists()) {
                removed = true
            }

            if (audio.uri.scheme == "content") {
                val rows = runCatching { context.contentResolver.delete(audio.uri, null, null) }.getOrDefault(0)
                if (rows > 0) removed = true
            } else if (file != null && file.extension.lowercase(Locale.US) in AUDIO_EXTENSIONS) {
                runCatching {
                    @Suppress("DEPRECATION")
                    context.contentResolver.delete(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        "${MediaStore.Audio.Media.DATA} = ?",
                        arrayOf(file.absolutePath)
                    )
                }
            }

            if (removed) {
                deletedUris.add(audio.uri.toString())
            }
        }

        deletedUris
    }

    /**
     * Renames an audio file on storage (preserving its original extension) and updates MediaStore.
     */
    suspend fun renameAudio(
        context: Context,
        audio: AudioItem,
        newNameInput: String
    ): Boolean = withContext(Dispatchers.IO) {
        val src = resolvePhysicalAudioFile(context, audio.uri) ?: return@withContext false
        if (!src.exists() || !src.isFile) return@withContext false
        val parent = src.parentFile ?: return@withContext false

        val sanitized = newNameInput.trim().replace(Regex("[\\/:*?\"<>|]"), "_")
        if (sanitized.isEmpty()) return@withContext false

        val origExt = src.extension
        val finalName = if (origExt.isNotEmpty() && !sanitized.endsWith(".$origExt", ignoreCase = true)) {
            "$sanitized.$origExt"
        } else {
            sanitized
        }
        val dest = File(parent, finalName)
        if (dest.absolutePath == src.absolutePath || dest.exists()) return@withContext false

        val renamed = runCatching { src.renameTo(dest) }.getOrDefault(false)
        if (renamed) {
            runCatching {
                if (audio.uri.scheme == "content") {
                    context.contentResolver.delete(audio.uri, null, null)
                }
                MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), null, null)
            }
        }
        renamed
    }

    /**
     * Converts audio URIs into Share-safe content:// URIs using FileProvider for file:// items.
     */
    fun resolveShareableAudioUris(context: Context, targets: List<AudioItem>): ArrayList<Uri> {
        val result = ArrayList<Uri>(targets.size)
        val authority = "${context.packageName}.fileprovider"
        for (audio in targets) {
            if (audio.uri.scheme == "content") {
                result.add(audio.uri)
            } else if (audio.uri.scheme == "file" && !audio.uri.path.isNullOrBlank()) {
                val file = File(audio.uri.path!!)
                if (file.exists()) {
                    runCatching {
                        result.add(FileProvider.getUriForFile(context, authority, file))
                    }
                }
            }
        }
        return result
    }

    /**
     * Resolves an alternate readable URI when ExoPlayer hits an I/O error:
     * - content:// -> file:// (via filePath or MediaStore DATA)
     * - file:// -> content:// (via MediaStore query by DATA or DISPLAY_NAME)
     */
    fun resolveAlternateVideoUri(
        context: Context,
        failedUri: Uri,
        knownFilePath: String? = null
    ): Uri? {
        if (failedUri.scheme == "content") {
            val candidateFile = knownFilePath?.takeIf { it.isNotBlank() }?.let { File(it) }
                ?: resolvePhysicalFile(context, failedUri)
            if (candidateFile != null && candidateFile.exists() && candidateFile.canRead()) {
                return Uri.fromFile(candidateFile)
            }
            return null
        }

        if (failedUri.scheme == "file") {
            val path = knownFilePath?.takeIf { it.isNotBlank() } ?: failedUri.path ?: return null
            // Look up the MediaStore content:// URI by exact path
            runCatching {
                @Suppress("DEPRECATION")
                context.contentResolver.query(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Video.Media._ID),
                    "${MediaStore.Video.Media.DATA} = ?",
                    arrayOf(path),
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getLong(0)
                        return ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    }
                }
            }
            // Fallback lookup by DISPLAY_NAME if path alias differed (/sdcard vs /storage/emulated/0)
            val fileName = File(path).name
            if (fileName.isNotBlank()) {
                runCatching {
                    context.contentResolver.query(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        arrayOf(MediaStore.Video.Media._ID),
                        "${MediaStore.Video.Media.DISPLAY_NAME} = ?",
                        arrayOf(fileName),
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val id = cursor.getLong(0)
                            return ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                        }
                    }
                }
            }
        }
        return null
    }

    /**
     * Inspects the first bytes of a local file to detect pre-allocated (zero-filled)
     * or empty downloads before displaying an error message.
     */
    private fun isHeaderAllZeroBytes(context: Context, uri: Uri, diskFile: File?): Boolean {
        val buf = ByteArray(128)
        val readCount = runCatching {
            if (diskFile != null && diskFile.exists() && diskFile.canRead()) {
                diskFile.inputStream().use { it.read(buf) }
            } else if (uri.scheme == "content") {
                context.contentResolver.openInputStream(uri)?.use { it.read(buf) } ?: -1
            } else {
                -1
            }
        }.getOrDefault(-1)

        if (readCount <= 0) return false
        for (i in 0 until readCount) {
            if (buf[i].toInt() != 0) return false
        }
        return true
    }

    /**
     * Produces a clear, user-friendly title and message explaining why playback failed.
     */
    fun diagnosePlaybackFailure(
        context: Context,
        uri: Uri,
        knownFilePath: String?,
        errorCode: Int,
        errorCodeName: String,
        error: Throwable?,
        triedPartialMkvMode: Boolean
    ): PlaybackErrorDiagnosis {
        val chain = generateSequence(error) { it.cause }.toList()
        val combinedMessages = chain.mapNotNull { it.message }.joinToString(" | ")
        val combinedTypes = chain.joinToString(" | ") { it.javaClass.simpleName }

        val isNetwork = uri.scheme.equals("http", ignoreCase = true) ||
            uri.scheme.equals("https", ignoreCase = true) ||
            uri.scheme.equals("rtsp", ignoreCase = true)

        if (isNetwork) {
            return PlaybackErrorDiagnosis(
                title = "Stream connection failed",
                message = "Could not load this network stream. Check your internet connection or verify that the link is still active."
            )
        }

        val diskFile = knownFilePath?.takeIf { it.isNotBlank() }?.let { File(it) }
            ?: resolvePhysicalFile(context, uri)

        val isPermissionError = combinedTypes.contains("Security", ignoreCase = true) ||
            combinedMessages.contains("EACCES", ignoreCase = true) ||
            combinedMessages.contains("Permission", ignoreCase = true)

        if (isPermissionError) {
            return PlaybackErrorDiagnosis(
                title = "Storage permission required",
                message = if (!hasAllFilesPermission()) {
                    "Android blocked access to this file. Enable All files access in Settings → General, then try again."
                } else {
                    "Cannot access this file. Check that storage permissions are enabled for Max Player."
                }
            )
        }

        if (diskFile != null && !diskFile.exists()) {
            return PlaybackErrorDiagnosis(
                title = "Video file not found",
                message = "This video was moved or deleted from your device. Pull down on the Home screen to refresh your library."
            )
        }

        if (diskFile != null && diskFile.exists() && !diskFile.canRead()) {
            return PlaybackErrorDiagnosis(
                title = "Cannot read video file",
                message = if (!hasAllFilesPermission()) {
                    "Storage access is restricted. Enable All files access in Settings → General and try again."
                } else {
                    "This file is currently unreadable or locked by another app."
                }
            )
        }

        if (diskFile != null && diskFile.length() == 0L) {
            return PlaybackErrorDiagnosis(
                title = "Incomplete download",
                message = "This video file is empty (0 bytes) or hasn't finished downloading yet.",
                isIncompleteFile = true
            )
        }

        // Check if the file starts with all zero bytes (classic unfinished/pre-allocated torrent)
        if (isHeaderAllZeroBytes(context, uri, diskFile)) {
            return PlaybackErrorDiagnosis(
                title = "Incomplete download",
                message = "This file appears to be pre-allocated or still downloading (its header is empty). Wait for the download to reach 100% or run a force recheck in your download app, then tap Retry.",
                isIncompleteFile = true
            )
        }

        val isVarintOrMkvCorruption = combinedMessages.contains("varint", ignoreCase = true) ||
            combinedMessages.contains("ebml", ignoreCase = true) ||
            combinedMessages.contains("matroska", ignoreCase = true) ||
            combinedMessages.contains("Invalid element", ignoreCase = true)

        if (isVarintOrMkvCorruption || (triedPartialMkvMode && errorCode in 3001..3004)) {
            return PlaybackErrorDiagnosis(
                title = "Incomplete or corrupted video",
                message = "Missing or damaged video data was found inside this file. If it came from a torrent or browser download, run a force recheck to make sure it reached 100%.",
                isIncompleteFile = true
            )
        }

        if (errorCode == 3003 || combinedMessages.contains("None of the available extractors", ignoreCase = true)) {
            return PlaybackErrorDiagnosis(
                title = "Unsupported or corrupted file",
                message = "This file doesn't contain a valid video header. It may still be downloading, corrupted, or saved in an unsupported format.",
                isIncompleteFile = true
            )
        }

        if (errorCode in 3001..3004) {
            return PlaybackErrorDiagnosis(
                title = "Corrupted video file",
                message = "The video container could not be read properly. Try re-downloading the file.",
                isIncompleteFile = true
            )
        }

        if (errorCode in 2000..2008) {
            return PlaybackErrorDiagnosis(
                title = "Unable to read video",
                message = if (!hasAllFilesPermission()) {
                    "Could not open this video. Enable All files access in Settings → General and try again."
                } else {
                    "Could not read data from this video. The file may be incomplete, corrupted, or on disconnected storage."
                }
            )
        }

        return PlaybackErrorDiagnosis(
            title = "Unable to play video",
            message = "Playback stopped unexpectedly ($errorCodeName). Tap Retry or try switching the decoder."
        )
    }
}
