package com.maxplayer.app.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.util.concurrent.atomic.AtomicLong

/**
 * Adjusts the reported audio master clock by [offsetUsProvider] so video frames
 * stay aligned when source files have audio ahead of or behind video.
 */
@OptIn(UnstableApi::class)
class OffsetAudioSink(
    delegate: AudioSink,
    private val offsetUs: AtomicLong
) : ForwardingAudioSink(delegate) {

    private var streamEnded = false

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        val pos = super.getCurrentPositionUs(sourceEnded)
        if (streamEnded || sourceEnded || pos == AudioSink.CURRENT_POSITION_NOT_SET) {
            return pos
        }
        return (pos + offsetUs.get()).coerceAtLeast(0L)
    }

    override fun playToEndOfStream() {
        streamEnded = true
        super.playToEndOfStream()
    }

    override fun flush() {
        streamEnded = false
        super.flush()
    }
}

/**
 * RenderersFactory used when real-time Audio Sync Offset is active.
 */
@OptIn(UnstableApi::class)
class SyncRenderersFactory(
    context: Context,
    private val offsetUs: AtomicLong
) : DefaultRenderersFactory(context) {

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean
    ): AudioSink? {
        val baseSink = super.buildAudioSink(
            context,
            enableFloatOutput,
            enableAudioOutputPlaybackParams
        ) ?: return null
        return OffsetAudioSink(baseSink, offsetUs)
    }
}
