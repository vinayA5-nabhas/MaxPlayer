package com.maxplayer.app.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.maxplayer.app.MainActivity
import com.maxplayer.app.data.AppSettings
import com.maxplayer.app.data.PreferencesManager
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory

/**
 * Foreground MediaSessionService powering Max Player's audio playback,
 * Android MediaStyle notification controls, lock-screen controls, and Bluetooth headset actions.
 */
@OptIn(UnstableApi::class)
class AudioPlaybackService : MediaSessionService() {

    companion object {
        @Volatile
        private var activeInstance: AudioPlaybackService? = null

        fun updateAudioEffects(settings: AppSettings) {
            activeInstance?.applyEffectsInternal(settings)
        }
    }

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private val audioEffectController = AudioEffectController()

    private fun applyEffectsInternal(settings: AppSettings) {
        val player = exoPlayer ?: return
        audioEffectController.apply(player.audioSessionId, settings)
    }

    override fun onCreate() {
        super.onCreate()
        activeInstance = this

        val renderersFactory = NextRenderersFactory(this).apply {
            setEnableDecoderFallback(true)
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                val currentSettings = PreferencesManager(applicationContext).loadSettings()
                audioEffectController.apply(audioSessionId, currentSettings)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    val currentSettings = PreferencesManager(applicationContext).loadSettings()
                    audioEffectController.apply(player.audioSessionId, currentSettings)
                }
            }
        })

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            201,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        exoPlayer = player
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        activeInstance = null
        audioEffectController.release()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        exoPlayer = null
        super.onDestroy()
    }
}
