package com.example.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates brief, pleasant harmonic chimes and celebratory haptic pulses when users
 * complete tasks, finish study sessions, or claim Mystery Focus Sparks.
 */
object RewardFeedbackPlayer {

    fun playCelebration(context: Context, isGrandReward: Boolean = false) {
        triggerHapticCelebration(context, isGrandReward)
        playHarmonicChime(isGrandReward)
    }

    fun playMicroWinPulse(context: Context) {
        runCatching {
            val vibrator = getVibrator(context) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(26L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(26L)
            }
        }
    }

    private fun triggerHapticCelebration(context: Context, isGrandReward: Boolean) {
        runCatching {
            val vibrator = getVibrator(context) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = if (isGrandReward) {
                    longArrayOf(0L, 40L, 60L, 55L, 65L, 95L)
                } else {
                    longArrayOf(0L, 35L, 55L, 65L)
                }
                val amplitudes = if (isGrandReward) {
                    intArrayOf(0, 140, 0, 190, 0, 255)
                } else {
                    intArrayOf(0, 130, 0, 210)
                }
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(if (isGrandReward) 120L else 60L)
            }
        }
    }

    private fun playHarmonicChime(isGrandReward: Boolean) {
        thread(name = "MonolithRewardChime", isDaemon = true) {
            runCatching {
                val sampleRate = 44100
                // Warm ascending major-9th arpeggio (C5, E5, G5, B5, D6)
                val notesHz = if (isGrandReward) {
                    doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1174.66)
                } else {
                    doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
                }
                val noteOffsetSec = 0.085
                val totalDurationSec = (notesHz.size * noteOffsetSec) + 0.42
                val totalSamples = (sampleRate * totalDurationSec).toInt()
                val pcm = ShortArray(totalSamples)

                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate.toDouble()
                    var mixed = 0.0
                    for (n in notesHz.indices) {
                        val noteStart = n * noteOffsetSec
                        if (t >= noteStart) {
                            val localT = t - noteStart
                            val attack = (localT / 0.012).coerceAtMost(1.0)
                            val decay = exp(-localT * 5.8)
                            val env = attack * decay
                            val freq = notesHz[n]
                            // Warm bell-like fundamental + gentle octave overtone
                            val wave = sin(2.0 * PI * freq * localT) * 0.78 +
                                sin(2.0 * PI * (freq * 2.0) * localT) * 0.22
                            mixed += wave * env * 0.24
                        }
                    }
                    val clamped = mixed.coerceIn(-0.95, 0.95)
                    pcm[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
                }

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((totalDurationSec * 1000).toLong() + 80L)
                track.stop()
                track.release()
            }
        }
    }

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
