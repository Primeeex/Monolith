package com.example.system

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.view.KeyEvent
import com.example.data.NowPlayingInfo

class MediaPlaybackController(private val context: Context) {

    private val audioManager: AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val mediaSessionManager: MediaSessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager

    private val listenerComponent = ComponentName(
        context,
        StudyNotificationBlockerService::class.java
    )

    fun getVolumeFraction(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (current.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    fun setVolumeFraction(fraction: Float) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * max).toInt()
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }

    fun refreshNowPlaying(): NowPlayingInfo {
        val activeController = getPrimaryMediaController()
        if (activeController != null) {
            val metadata = activeController.metadata
            val playbackState = activeController.playbackState
            val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
            val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()
            val isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING ||
                playbackState?.state == PlaybackState.STATE_BUFFERING
            val sourceLabel = resolveAppLabel(activeController.packageName)

            val info = NowPlayingInfo(
                title = title.ifBlank { "Active Audio Session" },
                artist = artist.ifBlank { sourceLabel },
                sourceApp = sourceLabel,
                isPlaying = isPlaying,
                hasActiveSession = true
            )
            StudyVaultRuntimeBus.updateNowPlaying(info)
            return info
        }

        val fallbackPlaying = audioManager.isMusicActive
        val fallback = NowPlayingInfo(
            title = if (fallbackPlaying) "Media Playing" else "External Music Controls",
            artist = if (fallbackPlaying) "Tap to pause or skip tracks" else "Play, pause, or skip your music app",
            sourceApp = "System Media",
            isPlaying = fallbackPlaying,
            hasActiveSession = false
        )
        StudyVaultRuntimeBus.updateNowPlaying(fallback)
        return fallback
    }

    fun togglePlayPause() {
        val controller = getPrimaryMediaController()
        if (controller != null) {
            val state = controller.playbackState?.state
            if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
        refreshNowPlaying()
    }

    fun skipNext() {
        val controller = getPrimaryMediaController()
        if (controller != null) {
            controller.transportControls.skipToNext()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
        refreshNowPlaying()
    }

    fun skipPrevious() {
        val controller = getPrimaryMediaController()
        if (controller != null) {
            controller.transportControls.skipToPrevious()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
        refreshNowPlaying()
    }

    private fun getPrimaryMediaController(): MediaController? {
        return runCatching {
            val controllers = mediaSessionManager.getActiveSessions(listenerComponent)
            controllers.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: controllers.firstOrNull()
        }.getOrNull()
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        val downEvent = KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0)
        val upEvent = KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0)
        audioManager.dispatchMediaKeyEvent(downEvent)
        audioManager.dispatchMediaKeyEvent(upEvent)
    }

    private fun resolveAppLabel(packageName: String): String {
        return runCatching {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault("Music")
    }
}
