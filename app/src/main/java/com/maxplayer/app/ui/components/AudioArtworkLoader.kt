package com.maxplayer.app.ui.components

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maxplayer.app.ui.theme.MaxGreen
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Collections

object SharedAudioArtCache {
    private val cache = LruCache<String, Bitmap>(160)
    private val missingKeys = Collections.synchronizedSet(HashSet<String>())

    fun get(key: String): Bitmap? = cache.get(key)
    fun isKnownMissing(key: String): Boolean = key in missingKeys
    fun put(key: String, bitmap: Bitmap) {
        missingKeys.remove(key)
        cache.put(key, bitmap)
    }
    fun markMissing(key: String) {
        missingKeys.add(key)
    }
    fun clear() {
        cache.evictAll()
        missingKeys.clear()
    }
}

private fun decodeSampledBitmap(bytes: ByteArray, reqSize: Int): Bitmap? {
    return runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        val maxDim = maxOf(opts.outWidth, opts.outHeight)
        var sample = 1
        while (maxDim / (sample * 2) >= reqSize) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }.getOrNull()
}

private fun extractEmbeddedPictureBytes(context: Context, uri: Uri): ByteArray? {
    val retriever = MediaMetadataRetriever()
    return try {
        if (uri.scheme == "file" && uri.path != null) {
            retriever.setDataSource(uri.path)
        } else {
            retriever.setDataSource(context, uri)
        }
        retriever.embeddedPicture
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

/**
 * Loads album art for an audio track using 3 fallbacks:
 * 1. Embedded ID3/FLAC/M4A artwork via MediaMetadataRetriever (works for file:// & content://)
 * 2. Android 10+ ContentResolver.loadThumbnail (fast system cache)
 * 3. Legacy MediaStore albumart URI via albumId
 */
fun loadAudioArtworkBitmap(
    context: Context,
    uri: Uri,
    albumId: Long,
    targetPx: Int = 320
): Bitmap? {
    // 1. Embedded cover art directly from the audio file
    val embedded = extractEmbeddedPictureBytes(context, uri)
    if (embedded != null && embedded.isNotEmpty()) {
        decodeSampledBitmap(embedded, targetPx)?.let { return it }
    }

    // 2. Android 10+ MediaStore thumbnail loader
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.scheme == "content") {
        runCatching {
            context.contentResolver.loadThumbnail(uri, Size(targetPx, targetPx), null)
        }.getOrNull()?.let { return it }
    }

    // 3. AlbumArt content URI fallback
    if (albumId > 0L) {
        val artUri = ContentUris.withAppendedId(
            Uri.parse("content://media/external/audio/albumart"),
            albumId
        )
        runCatching {
            context.contentResolver.openInputStream(artUri)?.use { stream ->
                val raw = stream.readBytes()
                if (raw.isNotEmpty()) decodeSampledBitmap(raw, targetPx) else null
            }
        }.getOrNull()?.let { return it }
    }

    return null
}

/**
 * Returns compact JPEG artwork bytes for Android MediaStyle notifications & lock-screen display.
 */
fun loadAudioArtworkBytes(
    context: Context,
    uri: Uri,
    albumId: Long
): ByteArray? {
    val embedded = extractEmbeddedPictureBytes(context, uri)
    if (embedded != null && embedded.isNotEmpty()) {
        if (embedded.size <= 300_000) return embedded
        val scaled = decodeSampledBitmap(embedded, 512) ?: return null
        return runCatching {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            scaled.recycle()
            out.toByteArray()
        }.getOrNull()
    }

    val bmp = loadAudioArtworkBitmap(context, uri, albumId, 512) ?: return null
    return runCatching {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
        out.toByteArray()
    }.getOrNull()
}

@Composable
fun AudioArtworkBox(
    uri: Uri,
    albumId: Long,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
    iconSize: Dp = 22.dp,
    targetPx: Int = 256,
    isHighlighted: Boolean = false,
    showPlayingOverlay: Boolean = false
) {
    val context = LocalContext.current
    val cacheKey = if (albumId > 0L) "album_${albumId}_$targetPx" else "${uri}_$targetPx"
    var bitmap by remember(cacheKey) { mutableStateOf(SharedAudioArtCache.get(cacheKey)) }

    LaunchedEffect(cacheKey) {
        val cached = SharedAudioArtCache.get(cacheKey)
        if (cached != null) {
            bitmap = cached
        } else if (!SharedAudioArtCache.isKnownMissing(cacheKey)) {
            val loaded = withContext(SharedThumbnailDispatcher) {
                loadAudioArtworkBitmap(context, uri, albumId, targetPx)
            }
            if (loaded != null) {
                SharedAudioArtCache.put(cacheKey, loaded)
                bitmap = loaded
            } else {
                SharedAudioArtCache.markMissing(cacheKey)
            }
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    val fallbackBg = if (isHighlighted) {
        MaxGreen.copy(alpha = 0.20f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fallbackBg),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (showPlayingOverlay) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = MaxGreen,
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
        } else {
            Icon(
                imageVector = if (showPlayingOverlay) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                contentDescription = null,
                tint = MaxGreen,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
