package com.example.system

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.SoundscapeType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Real-time procedural stereo ambient noise player using Android AudioTrack.
 * Generates smooth White Noise, steady Rain, and Forest sounds (rustling breeze
 * with soft distant woodland bird calls) with zero network dependency.
 */
class FocusSoundEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null
    @Volatile
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var currentType: SoundscapeType = SoundscapeType.OFF

    @Volatile
    private var gain: Float = 0.55f

    fun setGain(level: Float) {
        gain = level.coerceIn(0.05f, 1f)
    }

    fun start(type: SoundscapeType) {
        if (type == SoundscapeType.OFF) {
            stop()
            return
        }
        if (currentType == type && playbackJob?.isActive == true) return
        stop()
        currentType = type

        playbackJob = scope.launch {
            val sampleRate = 22050
            val minBuffer = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuffer * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            audioTrack = track
            val bufferFrames = 1024
            val pcm = ShortArray(bufferFrames * 2)

            // Filter & modulation state variables
            var smoothWhiteL = 0.0
            var smoothWhiteR = 0.0
            var pinkB0 = 0.0
            var pinkB1 = 0.0
            var pinkB2 = 0.0
            var windL = 0.0
            var windR = 0.0
            var lfoPhase = 0.0
            var gustPhase = 0.0
            var fadeRamp = 0.0

            // Forest woodland distant chirp synthesizer state
            var chirpCooldownSamples = sampleRate * 2
            var chirpAgeSamples = 0
            var chirpDurationSamples = 0
            var chirpBaseFreq = 2400.0
            var chirpPhase = 0.0
            var chirpPan = 0.5

            // Rain droplet burst state
            var dropEnv = 0.0
            var dropPan = 0.5

            try {
                runCatching { track.play() }

                while (isActive) {
                val activeGain = gain.toDouble()
                for (i in 0 until bufferFrames) {
                    if (fadeRamp < 1.0) fadeRamp = (fadeRamp + 0.0006).coerceAtMost(1.0)

                    var left = 0.0
                    var right = 0.0

                    when (type) {
                        SoundscapeType.WHITE_NOISE -> {
                            // Gentle 1-pole smoothed studio white noise so high frequencies stay warm
                            val rawL = Random.nextDouble(-1.0, 1.0)
                            val rawR = Random.nextDouble(-1.0, 1.0)
                            smoothWhiteL = smoothWhiteL * 0.42 + rawL * 0.58
                            smoothWhiteR = smoothWhiteR * 0.42 + rawR * 0.58
                            left = smoothWhiteL * 0.52
                            right = smoothWhiteR * 0.52
                        }

                        SoundscapeType.RAIN -> {
                            // Layered pink rain bed + slow shower swell + soft stereo droplets
                            val white = Random.nextDouble(-1.0, 1.0)
                            pinkB0 = 0.996 * pinkB0 + white * 0.032
                            pinkB1 = 0.982 * pinkB1 + white * 0.036
                            pinkB2 = 0.935 * pinkB2 + white * 0.054
                            val rainBed = (pinkB0 + pinkB1 + pinkB2 + white * 0.04) * 0.85

                            lfoPhase += (2.0 * PI * 0.11) / sampleRate
                            if (lfoPhase > 2.0 * PI) lfoPhase -= 2.0 * PI
                            val rainSwell = 0.76 + 0.24 * sin(lfoPhase)

                            if (dropEnv < 0.002 && Random.nextDouble() < 0.00055) {
                                dropEnv = Random.nextDouble(0.16, 0.36)
                                dropPan = Random.nextDouble(0.15, 0.85)
                            }
                            val dropNoise = Random.nextDouble(-1.0, 1.0) * dropEnv
                            dropEnv *= 0.992

                            val stereoDecorrelation = Random.nextDouble(-0.07, 0.07)
                            left = (rainBed + stereoDecorrelation) * rainSwell + dropNoise * (1.0 - dropPan)
                            right = (rainBed - stereoDecorrelation) * rainSwell + dropNoise * dropPan
                        }

                        SoundscapeType.FOREST -> {
                            // Rustling wind through leaves (band-shaped brown/pink breeze) + soft distant chirps
                            val wL = Random.nextDouble(-1.0, 1.0)
                            val wR = Random.nextDouble(-1.0, 1.0)
                            windL = (windL + 0.045 * wL) / 1.045
                            windR = (windR + 0.045 * wR) / 1.045
                            pinkB0 = 0.992 * pinkB0 + wL * 0.024

                            gustPhase += (2.0 * PI * 0.07) / sampleRate
                            lfoPhase += (2.0 * PI * 0.17) / sampleRate
                            if (gustPhase > 2.0 * PI) gustPhase -= 2.0 * PI
                            if (lfoPhase > 2.0 * PI) lfoPhase -= 2.0 * PI

                            val breezeEnvL = 0.55 + 0.45 * sin(gustPhase)
                            val breezeEnvR = 0.55 + 0.45 * sin(gustPhase + 0.9)
                            val foliageL = (windL * 2.0 + pinkB0 * 0.65) * breezeEnvL
                            val foliageR = (windR * 2.0 + pinkB0 * 0.65) * breezeEnvR

                            var chirpSample = 0.0
                            if (chirpDurationSamples > 0) {
                                val t = chirpAgeSamples.toDouble() / chirpDurationSamples.toDouble()
                                // Bell-shaped soft chirp envelope with gentle downward pitch glide
                                val env = sin(PI * t) * exp(-1.6 * t)
                                val freq = chirpBaseFreq * (1.0 + 0.14 * sin(PI * 2.0 * t) - 0.12 * t)
                                chirpPhase += (2.0 * PI * freq) / sampleRate
                                chirpSample = sin(chirpPhase) * env * 0.11
                                chirpAgeSamples++
                                if (chirpAgeSamples >= chirpDurationSamples) {
                                    chirpDurationSamples = 0
                                    chirpCooldownSamples = Random.nextInt(sampleRate * 3, sampleRate * 8)
                                }
                            } else {
                                chirpCooldownSamples--
                                if (chirpCooldownSamples <= 0) {
                                    chirpDurationSamples = Random.nextInt(sampleRate / 6, sampleRate / 3)
                                    chirpAgeSamples = 0
                                    chirpPhase = 0.0
                                    chirpBaseFreq = Random.nextDouble(1950.0, 3100.0)
                                    chirpPan = Random.nextDouble(0.15, 0.85)
                                }
                            }

                            left = foliageL + chirpSample * (1.0 - chirpPan)
                            right = foliageR + chirpSample * chirpPan
                        }

                        SoundscapeType.OFF -> Unit
                    }

                    val scaledL = (left * activeGain * fadeRamp * 0.58).coerceIn(-0.95, 0.95)
                    val scaledR = (right * activeGain * fadeRamp * 0.58).coerceIn(-0.95, 0.95)

                    pcm[i * 2] = (scaledL * Short.MAX_VALUE).toInt().toShort()
                    pcm[i * 2 + 1] = (scaledR * Short.MAX_VALUE).toInt().toShort()
                }
                val written = runCatching { track.write(pcm, 0, pcm.size) }.getOrDefault(-1)
                if (written < 0) break
            }

            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.release()
                }
                if (audioTrack === track) {
                    audioTrack = null
                }
            }
        }
    }

    fun stop() {
        currentType = SoundscapeType.OFF
        val trackToStop = audioTrack
        playbackJob?.cancel()
        playbackJob = null
        // Unblock any in-flight AudioTrack.write(); actual release happens exclusively in the coroutine finally block.
        runCatching { trackToStop?.stop() }
    }
}
