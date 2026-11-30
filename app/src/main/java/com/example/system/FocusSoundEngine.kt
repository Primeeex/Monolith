package com.example.system

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.SoundscapeType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Real-time procedural ambient noise player using Android AudioTrack.
 * Generates smooth White Noise, steady Rain, and Forest sounds (rustling breeze
 * with soft distant woodland bird calls) with zero network dependency.
 *
 * When [batterySaver] is enabled:
 * - Drops sample rate from 22,050 Hz stereo to 11,025 Hz mono (4x fewer samples/sec)
 * - Uses 4x larger PCM chunks (4096 frames ≈ 371ms/write) to reduce CPU wake-ups by ~8x
 * - Uses an intermittent Eco Pulse cadence (18s gentle soundscape + soft fade + 10s DAC rest)
 *   so the audio pipeline sleeps periodically during marathon study sessions.
 */
class FocusSoundEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null
    @Volatile
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var currentType: SoundscapeType = SoundscapeType.OFF

    @Volatile
    private var currentBatterySaver: Boolean = false

    @Volatile
    private var gain: Float = 0.55f

    fun setGain(level: Float) {
        gain = level.coerceIn(0.05f, 1f)
    }

    fun start(type: SoundscapeType, batterySaver: Boolean = false) {
        if (type == SoundscapeType.OFF) {
            stop()
            return
        }
        if (currentType == type && currentBatterySaver == batterySaver && playbackJob?.isActive == true) {
            return
        }
        stop()
        currentType = type
        currentBatterySaver = batterySaver

        playbackJob = scope.launch {
            val sampleRate = if (batterySaver) 11025 else 22050
            val channelMask = if (batterySaver) {
                AudioFormat.CHANNEL_OUT_MONO
            } else {
                AudioFormat.CHANNEL_OUT_STEREO
            }
            val channelCount = if (batterySaver) 1 else 2
            val minBuffer = AudioTrack.getMinBufferSize(
                sampleRate,
                channelMask,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(if (batterySaver) 8192 else 4096)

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
                            .setChannelMask(channelMask)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuffer * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            audioTrack = track
            val bufferFrames = if (batterySaver) 4096 else 1024
            val pcm = ShortArray(bufferFrames * channelCount)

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

            // Eco Pulse cadence: 18s active ambient wave (with smooth 1.2s fade-in/out), then 10s sleep
            val ecoActiveTotalSamples = sampleRate * 18
            val ecoFadeSamples = (sampleRate * 1.2).toInt().coerceAtLeast(1)
            var ecoCycleSample = 0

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
                        if (fadeRamp < 1.0) fadeRamp = (fadeRamp + 0.0008).coerceAtMost(1.0)

                        val ecoEnvelope = if (batterySaver) {
                            val remainingInPulse = ecoActiveTotalSamples - ecoCycleSample
                            val env = when {
                                ecoCycleSample < ecoFadeSamples ->
                                    ecoCycleSample.toDouble() / ecoFadeSamples.toDouble()
                                remainingInPulse <= ecoFadeSamples ->
                                    (remainingInPulse.coerceAtLeast(0)).toDouble() / ecoFadeSamples.toDouble()
                                else -> 1.0
                            }
                            ecoCycleSample++
                            env.coerceIn(0.0, 1.0)
                        } else {
                            1.0
                        }

                        var left = 0.0
                        var right = 0.0

                        when (type) {
                            SoundscapeType.WHITE_NOISE -> {
                                // Gentle 1-pole smoothed studio white noise so high frequencies stay warm
                                val rawL = Random.nextDouble(-1.0, 1.0)
                                smoothWhiteL = smoothWhiteL * 0.42 + rawL * 0.58
                                left = smoothWhiteL * 0.52
                                if (channelCount == 2) {
                                    val rawR = Random.nextDouble(-1.0, 1.0)
                                    smoothWhiteR = smoothWhiteR * 0.42 + rawR * 0.58
                                    right = smoothWhiteR * 0.52
                                }
                            }

                            SoundscapeType.RAIN -> {
                                // Layered pink rain bed + slow shower swell + soft droplets
                                val white = Random.nextDouble(-1.0, 1.0)
                                pinkB0 = 0.996 * pinkB0 + white * 0.032
                                pinkB1 = 0.982 * pinkB1 + white * 0.036
                                pinkB2 = 0.935 * pinkB2 + white * 0.054
                                val rainBed = (pinkB0 + pinkB1 + pinkB2 + white * 0.04) * 0.85

                                lfoPhase += (2.0 * PI * 0.11) / sampleRate
                                if (lfoPhase > 2.0 * PI) lfoPhase -= 2.0 * PI
                                val rainSwell = 0.76 + 0.24 * sin(lfoPhase)

                                val dropChance = if (batterySaver) 0.00035 else 0.00055
                                if (dropEnv < 0.002 && Random.nextDouble() < dropChance) {
                                    dropEnv = Random.nextDouble(0.16, 0.36)
                                    dropPan = Random.nextDouble(0.15, 0.85)
                                }
                                val dropNoise = Random.nextDouble(-1.0, 1.0) * dropEnv
                                dropEnv *= if (batterySaver) 0.985 else 0.992

                                if (channelCount == 2) {
                                    val stereoDecorrelation = Random.nextDouble(-0.07, 0.07)
                                    left = (rainBed + stereoDecorrelation) * rainSwell + dropNoise * (1.0 - dropPan)
                                    right = (rainBed - stereoDecorrelation) * rainSwell + dropNoise * dropPan
                                } else {
                                    left = rainBed * rainSwell + dropNoise * 0.65
                                }
                            }

                            SoundscapeType.FOREST -> {
                                // Rustling wind through leaves (band-shaped brown/pink breeze) + soft distant chirps
                                val wL = Random.nextDouble(-1.0, 1.0)
                                windL = (windL + 0.045 * wL) / 1.045
                                pinkB0 = 0.992 * pinkB0 + wL * 0.024

                                gustPhase += (2.0 * PI * 0.07) / sampleRate
                                lfoPhase += (2.0 * PI * 0.17) / sampleRate
                                if (gustPhase > 2.0 * PI) gustPhase -= 2.0 * PI
                                if (lfoPhase > 2.0 * PI) lfoPhase -= 2.0 * PI

                                val breezeEnvL = 0.55 + 0.45 * sin(gustPhase)
                                val foliageL = (windL * 2.0 + pinkB0 * 0.65) * breezeEnvL

                                var chirpSample = 0.0
                                if (chirpDurationSamples > 0) {
                                    val t = chirpAgeSamples.toDouble() / chirpDurationSamples.toDouble()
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

                                if (channelCount == 2) {
                                    val wR = Random.nextDouble(-1.0, 1.0)
                                    windR = (windR + 0.045 * wR) / 1.045
                                    val breezeEnvR = 0.55 + 0.45 * sin(gustPhase + 0.9)
                                    val foliageR = (windR * 2.0 + pinkB0 * 0.65) * breezeEnvR
                                    left = foliageL + chirpSample * (1.0 - chirpPan)
                                    right = foliageR + chirpSample * chirpPan
                                } else {
                                    left = foliageL + chirpSample * 0.65
                                }
                            }

                            SoundscapeType.OFF -> Unit
                        }

                        val masterScale = activeGain * fadeRamp * ecoEnvelope * 0.58
                        val scaledL = (left * masterScale).coerceIn(-0.95, 0.95)
                        if (channelCount == 2) {
                            val scaledR = (right * masterScale).coerceIn(-0.95, 0.95)
                            pcm[i * 2] = (scaledL * Short.MAX_VALUE).toInt().toShort()
                            pcm[i * 2 + 1] = (scaledR * Short.MAX_VALUE).toInt().toShort()
                        } else {
                            pcm[i] = (scaledL * Short.MAX_VALUE).toInt().toShort()
                        }
                    }

                    val written = runCatching { track.write(pcm, 0, pcm.size) }.getOrDefault(-1)
                    if (written < 0) break

                    // Battery Saver Eco Pulse rest pause: pause AudioTrack & sleep 10s to conserve CPU + DAC power
                    if (batterySaver && ecoCycleSample >= ecoActiveTotalSamples) {
                        ecoCycleSample = 0
                        runCatching {
                            track.pause()
                            track.flush()
                        }
                        delay(ECO_REST_INTERVAL_MILLIS)
                        if (!isActive) break
                        runCatching { track.play() }
                    }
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

    companion object {
        private const val ECO_REST_INTERVAL_MILLIS = 10_000L
    }
}
