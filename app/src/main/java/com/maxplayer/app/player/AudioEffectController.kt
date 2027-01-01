package com.maxplayer.app.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import androidx.media3.common.C
import com.maxplayer.app.data.AppSettings

/**
 * Safely manages Android hardware audio effects (Equalizer, BassBoost, Virtualizer, PresetReverb)
 * bound to an ExoPlayer audioSessionId and keeps them synchronized with AppSettings.
 */
class AudioEffectController {

    private var boundSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var presetReverb: PresetReverb? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    fun apply(audioSessionId: Int, settings: AppSettings) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return

        if (boundSessionId != audioSessionId) {
            release()
            boundSessionId = audioSessionId
            equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
            bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
            virtualizer = runCatching { Virtualizer(0, audioSessionId) }.getOrNull()
            presetReverb = runCatching { PresetReverb(0, audioSessionId) }.getOrNull()
            loudnessEnhancer = runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull()
        }

        val enabled = settings.eqEnabled

        // 1. 5-Band Equalizer
        equalizer?.let { eq ->
            runCatching {
                eq.setEnabled(enabled)
                if (enabled) {
                    val hwBands = eq.numberOfBands.toInt().coerceAtLeast(1)
                    val minMb = eq.bandLevelRange[0].toInt()
                    val maxMb = eq.bandLevelRange[1].toInt()
                    val targetBands = settings.eqBandLevelsMb
                    for (i in 0 until hwBands) {
                        val mappedIdx = if (hwBands == targetBands.size) {
                            i
                        } else {
                            ((i.toFloat() / (hwBands - 1).coerceAtLeast(1)) * (targetBands.size - 1)).toInt()
                                .coerceIn(0, targetBands.lastIndex)
                        }
                        val levelMb = targetBands.getOrElse(mappedIdx) { 0 }.coerceIn(minMb, maxMb)
                        eq.setBandLevel(i.toShort(), levelMb.toShort())
                    }
                }
            }
        }

        // 2. Bass Boost (0..1000)
        bassBoost?.let { bb ->
            runCatching {
                val active = enabled && settings.eqBassBoost > 0
                bb.setEnabled(active)
                if (active && bb.strengthSupported) {
                    bb.setStrength(settings.eqBassBoost.coerceIn(0, 1000).toShort())
                }
            }
        }

        // 3. Virtualizer (0..1000)
        virtualizer?.let { virt ->
            runCatching {
                val active = enabled && settings.eqVirtualizer > 0
                virt.setEnabled(active)
                if (active && virt.strengthSupported) {
                    virt.setStrength(settings.eqVirtualizer.coerceIn(0, 1000).toShort())
                }
            }
        }

        // 4. Preset Reverb (0..6)
        presetReverb?.let { rev ->
            runCatching {
                val preset = settings.eqReverbPreset.coerceIn(0, 6).toShort()
                val active = enabled && preset != PresetReverb.PRESET_NONE
                rev.setEnabled(active)
                if (active) {
                    rev.preset = preset
                }
            }
        }

        // 5. Volume Boost via LoudnessEnhancer (+1000 mB / +10 dB real loudness gain while volume bar stays 0-100%)
        loudnessEnhancer?.let { enhancer ->
            runCatching {
                if (settings.volumeBoostEnabled) {
                    enhancer.setTargetGain(1000)
                    enhancer.setEnabled(true)
                } else {
                    enhancer.setTargetGain(0)
                    enhancer.setEnabled(false)
                }
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { presetReverb?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        presetReverb = null
        loudnessEnhancer = null
        boundSessionId = C.AUDIO_SESSION_ID_UNSET
    }
}
