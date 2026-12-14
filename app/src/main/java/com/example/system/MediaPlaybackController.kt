package com.example.system

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import com.example.data.NowPlayingInfo

/**
 * Controls device media playback and volume without requiring BIND_NOTIFICATION_LISTENER_SERVICE.
 * Uses Android's standard AudioManager media key dispatch for universal playback control
 * while preserving live track metadata synced via Spotify Web API when connected.
 */
class MediaPlaybackController(private val context: Context) {

    private val audioManager: AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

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
        val previous = StudyVaultRuntimeBus.nowPlaying.value

        // Preserve rich Spotify Web API metadata when Spotify is connected
        if (previous.isSpotifyConnected && previous.hasActiveSession) {
            return previous
        }

        val fallbackPlaying = audioManager.isMusicActive
        val fallback = NowPlayingInfo(
            title = if (fallbackPlaying) "Media Playing" else "External Music Controls",
            artist = if (fallbackPlaying) "Tap to pause or skip tracks" else "Play, pause, or skip your music app",
            sourceApp = "System Media",
            isPlaying = fallbackPlaying,
            hasActiveSession = fallbackPlaying,
            shuffleEnabled = previous.shuffleEnabled,
            repeatMode = previous.repeatMode,
            isSpotifyConnected = previous.isSpotifyConnected,
            deviceName = previous.deviceName
        )
        StudyVaultRuntimeBus.updateNowPlaying(fallback)
        return fallback
    }

    fun togglePlayPause() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        refreshNowPlaying()
    }

    fun skipNext() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        refreshNowPlaying()
    }

    fun skipPrevious() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        refreshNowPlaying()
    }

    fun seekTo(positionMillis: Long): Boolean {
        val clamped = positionMillis.coerceAtLeast(0L)
        StudyVaultRuntimeBus.updateNowPlaying(
            StudyVaultRuntimeBus.nowPlaying.value.copy(positionMillis = clamped)
        )
        return false
    }

    fun seekBy(deltaMillis: Long): Boolean {
        val keyCode = if (deltaMillis >= 0L) {
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
        } else {
            KeyEvent.KEYCODE_MEDIA_REWIND
        }
        dispatchMediaKey(keyCode)
        return true
    }

    fun tryTriggerSystemCustomAction(keyword: String): Boolean {
        // Without BIND_NOTIFICATION_LISTENER_SERVICE, custom shuffle/repeat actions
        // are handled via the connected Spotify Focus Bridge.
        return false
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        val downEvent = KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0)
        val upEvent = KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0)
        runCatching {
            audioManager.dispatchMediaKeyEvent(downEvent)
            audioManager.dispatchMediaKeyEvent(upEvent)
        }
    }
}
