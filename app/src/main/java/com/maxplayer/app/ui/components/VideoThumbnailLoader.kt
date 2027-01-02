package com.maxplayer.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi

object SharedThumbnailCache {
    private val cache = LruCache<String, Bitmap>(180)
    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bitmap: Bitmap) { cache.put(key, bitmap) }
    fun clear() { cache.evictAll() }
}

@OptIn(ExperimentalCoroutinesApi::class)
val SharedThumbnailDispatcher = Dispatchers.IO.limitedParallelism(3)

private fun isMostlyBlackFrame(bitmap: Bitmap): Boolean {
    val w = bitmap.width
    val h = bitmap.height
    if (w < 8 || h < 8) return true

    val startX = (w * 0.1f).toInt()
    val endX = (w * 0.9f).toInt().coerceAtLeast(startX + 1)
    val startY = (h * 0.1f).toInt()
    val endY = (h * 0.9f).toInt().coerceAtLeast(startY + 1)

    val cols = 10
    val rows = 8
    val stepX = ((endX - startX) / cols).coerceAtLeast(1)
    val stepY = ((endY - startY) / rows).coerceAtLeast(1)

    var totalSamples = 0
    var brightPixels = 0
    var lumaSum = 0.0

    var y = startY
    while (y < endY) {
        var x = startX
        while (x < endX) {
            val px = bitmap.getPixel(x, y)
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            val luma = 0.299 * r + 0.587 * g + 0.114 * b
            lumaSum += luma
            if (luma > 28.0) brightPixels++
            totalSamples++
            x += stepX
        }
        y += stepY
    }

    if (totalSamples == 0) return true
    val avgLuma = lumaSum / totalSamples
    val brightRatio = brightPixels.toDouble() / totalSamples
    return avgLuma < 18.0 || brightRatio < 0.12
}

private fun scaleThumbnailBitmap(src: Bitmap, maxWidth: Int = 320): Bitmap {
    if (src.width <= maxWidth || src.width <= 0 || src.height <= 0) return src
    val targetH = ((src.height.toFloat() / src.width.toFloat()) * maxWidth).toInt().coerceAtLeast(1)
    return runCatching {
        val scaled = Bitmap.createScaledBitmap(src, maxWidth, targetH, true)
        if (scaled !== src) src.recycle()
        scaled
    }.getOrDefault(src)
}

fun loadVideoThumbnailFrame(context: Context, uri: Uri, durationMs: Long): Bitmap? {
    var fallbackDarkFrame: Bitmap? = null

    val retriever = MediaMetadataRetriever()
    try {
        if (uri.scheme == "file" && uri.path != null) {
            retriever.setDataSource(uri.path)
        } else {
            retriever.setDataSource(context, uri)
        }

        val effectiveDurationMs = if (durationMs > 0L) {
            durationMs
        } else {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        }

        val candidateUsList = when {
            effectiveDurationMs >= 120_000L -> listOf(
                effectiveDurationMs * 120L,
                effectiveDurationMs * 250L,
                effectiveDurationMs * 450L,
                effectiveDurationMs * 650L
            )
            effectiveDurationMs >= 10_000L -> listOf(
                effectiveDurationMs * 200L,
                effectiveDurationMs * 450L,
                effectiveDurationMs * 700L
            )
            effectiveDurationMs > 0L -> listOf(
                effectiveDurationMs * 350L,
                effectiveDurationMs * 600L
            )
            else -> listOf(15_000_000L, 45_000_000L, 120_000_000L, 3_000_000L)
        }

        for (timeUs in candidateUsList) {
            val rawFrame = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        320,
                        180
                    )
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?.let { scaleThumbnailBitmap(it, 320) }
                }
            }.getOrNull() ?: continue

            if (!isMostlyBlackFrame(rawFrame)) {
                fallbackDarkFrame?.recycle()
                return rawFrame
            } else if (fallbackDarkFrame == null) {
                fallbackDarkFrame = rawFrame
            } else {
                rawFrame.recycle()
            }
        }
    } catch (_: Throwable) {
        // Fall through to OS thumbnail fallback below
    } finally {
        runCatching { retriever.release() }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.scheme == "content") {
        val osThumb = runCatching {
            context.contentResolver.loadThumbnail(uri, Size(320, 180), null)
        }.getOrNull()
        if (osThumb != null && !isMostlyBlackFrame(osThumb)) {
            fallbackDarkFrame?.recycle()
            return osThumb
        }
        if (fallbackDarkFrame == null && osThumb != null) {
            return osThumb
        }
    }

    return fallbackDarkFrame
}
