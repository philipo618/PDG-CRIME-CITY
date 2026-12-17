package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Real-time procedural PCM audio synthesizer built on Android AudioTrack (22,050 Hz mono).
 * Generates continuous engine idle/accel/decel RPM harmonics, tire screech, nitro whoosh,
 * collision thud, and checkpoint/mission chimes without requiring pre-recorded WAV/OGG files.
 * Music tracks remain unimplemented until licensed .ogg assets are bundled.
 */
class PdgAudioEngine {
    companion object {
        private const val SAMPLE_RATE = 22050
        private const val CHUNK_SAMPLES = 512
    }

    @Volatile private var soundEnabled = true
    @Volatile private var engineVolume = 0.8f
    @Volatile private var sfxVolume = 0.85f
    @Volatile private var isPaused = true
    @Volatile private var isReleased = false

    @Volatile private var targetRpm = 0.16f
    @Volatile private var targetThrottle = 0f
    @Volatile private var targetDrifting = false
    @Volatile private var targetNitro = false
    @Volatile private var targetOnFoot = false
    @Volatile private var targetFootSpeedMs = 0f
    @Volatile private var targetSirenActive = false

    @Volatile private var impactBurst = 0f
    @Volatile private var actionPulseSamples = 0
    @Volatile private var chimeSamplesRemaining = 0
    @Volatile private var chimeFreq = 880f

    private val trackLock = Any()
    private var workerThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    fun applyVolumeSettings(enabled: Boolean, engineVol: Float, sfxVol: Float) {
        soundEnabled = enabled
        engineVolume = engineVol.coerceIn(0f, 1f)
        sfxVolume = sfxVol.coerceIn(0f, 1f)
    }

    fun startLoop() {
        synchronized(trackLock) {
            if (isReleased) return
            isPaused = false
            if (workerThread?.isAlive == true && audioTrack != null) return

            runCatching {
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(CHUNK_SAMPLES * 4)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()
                audioTrack = track

                workerThread = thread(start = true, isDaemon = true, name = "pdg-audio-synth") {
                    val pcm = ShortArray(CHUNK_SAMPLES)
                    var phase1 = 0.0
                    var phase2 = 0.0
                    var phase3 = 0.0
                    var chimePhase = 0.0
                    var sirenPhase = 0.0
                    var sirenLfoPhase = 0.0
                    var stepAccumSamples = 0
                    var footBurst = 0f
                    var smoothedRpm = 0.16f

                    try {
                        while (!isReleased) {
                            if (isPaused || !soundEnabled) {
                                Thread.sleep(25)
                                continue
                            }

                            smoothedRpm += (targetRpm - smoothedRpm) * 0.12f
                            val baseFreq = 52.0 + smoothedRpm * 168.0
                            val engGain = if (targetOnFoot) 0f else engineVolume * (0.14f + targetThrottle * 0.12f)
                            val sfxGain = sfxVolume
                            val footStepInterval = if (targetOnFoot && targetFootSpeedMs > 0.35f) {
                                (SAMPLE_RATE / (1.8f + targetFootSpeedMs * 0.45f)).toInt().coerceIn(3200, 14000)
                            } else 0

                            for (i in pcm.indices) {
                                phase1 = (phase1 + (2.0 * PI * baseFreq) / SAMPLE_RATE) % (2.0 * PI)
                                phase2 = (phase2 + (2.0 * PI * baseFreq * 2.0) / SAMPLE_RATE) % (2.0 * PI)
                                phase3 = (phase3 + (2.0 * PI * baseFreq * 3.0) / SAMPLE_RATE) % (2.0 * PI)

                                var sample = if (engGain > 0.001f) {
                                    (sin(phase1) * 0.55 + sin(phase2) * 0.30 + sin(phase3) * 0.15) * engGain
                                } else 0.0

                                if (footStepInterval > 0) {
                                    stepAccumSamples++
                                    if (stepAccumSamples >= footStepInterval) {
                                        stepAccumSamples = 0
                                        footBurst = 0.36f
                                    }
                                    if (footBurst > 0.005f) {
                                        sample += (Random.nextFloat() * 2f - 1f) * footBurst * 0.30f * sfxGain
                                        footBurst *= 0.985f
                                    }
                                } else {
                                    stepAccumSamples = 0
                                    footBurst = 0f
                                }

                                if (targetSirenActive) {
                                    sirenLfoPhase = (sirenLfoPhase + (2.0 * PI * 1.45) / SAMPLE_RATE) % (2.0 * PI)
                                    val sirenFreq = 690.0 + sin(sirenLfoPhase) * 230.0
                                    sirenPhase = (sirenPhase + (2.0 * PI * sirenFreq) / SAMPLE_RATE) % (2.0 * PI)
                                    sample += sin(sirenPhase) * 0.12f * sfxGain
                                }

                                if (targetDrifting) {
                                    sample += (Random.nextFloat() * 2f - 1f) * 0.11f * sfxGain
                                }
                                if (targetNitro) {
                                    sample += (Random.nextFloat() * 2f - 1f) * 0.14f * sfxGain
                                }
                                if (impactBurst > 0.01f) {
                                    sample += (Random.nextFloat() * 2f - 1f) * impactBurst * 0.45f * sfxGain
                                    impactBurst *= 0.996f
                                }
                                if (actionPulseSamples > 0) {
                                    val progress = actionPulseSamples / (SAMPLE_RATE * 0.08f)
                                    sample += (Random.nextFloat() * 2f - 1f) * 0.24f * progress * sfxGain
                                    actionPulseSamples--
                                }
                                if (chimeSamplesRemaining > 0) {
                                    chimePhase = (chimePhase + (2.0 * PI * chimeFreq) / SAMPLE_RATE) % (2.0 * PI)
                                    sample += sin(chimePhase) * 0.24f * sfxGain
                                    chimeSamplesRemaining--
                                }

                                val clamped = sample.coerceIn(-0.95, 0.95)
                                pcm[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
                            }

                            val written = runCatching { track.write(pcm, 0, pcm.size) }.getOrElse { -1 }
                            if (written < 0) break
                        }
                    } catch (_: InterruptedException) {
                        // Normal shutdown
                    } finally {
                        synchronized(trackLock) {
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
            }
        }
    }

    fun updateTelemetry(
        rpmNorm: Float,
        throttle: Float,
        isDrifting: Boolean,
        isNitro: Boolean,
        isOnFoot: Boolean = false,
        footSpeedMs: Float = 0f,
        sirenActive: Boolean = false
    ) {
        targetRpm = rpmNorm.coerceIn(0.12f, 1.0f)
        targetThrottle = throttle.coerceIn(0f, 1f)
        targetDrifting = isDrifting
        targetNitro = isNitro
        targetOnFoot = isOnFoot
        targetFootSpeedMs = footSpeedMs.coerceAtLeast(0f)
        targetSirenActive = sirenActive
    }

    fun playCollision(intensity: Float) {
        if (!soundEnabled) return
        impactBurst = intensity.coerceIn(0.15f, 1.0f)
    }

    fun playActionPulse() {
        if (!soundEnabled) return
        actionPulseSamples = (SAMPLE_RATE * 0.08).toInt()
    }

    fun playInteractPulse() {
        if (!soundEnabled) return
        chimeFreq = 740.0f
        chimeSamplesRemaining = (SAMPLE_RATE * 0.09).toInt()
    }

    fun playCheckpointCleared() {
        if (!soundEnabled) return
        chimeFreq = 987.77f
        chimeSamplesRemaining = (SAMPLE_RATE * 0.14).toInt()
    }

    fun playMissionFinished(success: Boolean) {
        if (!soundEnabled) return
        chimeFreq = if (success) 1318.5f else 330f
        chimeSamplesRemaining = (SAMPLE_RATE * 0.32).toInt()
    }

    fun pauseLoop() {
        synchronized(trackLock) {
            isPaused = true
            targetDrifting = false
            targetNitro = false
            targetSirenActive = false
        }
    }

    fun release() {
        synchronized(trackLock) {
            if (isReleased) return
            isReleased = true
            isPaused = true
            workerThread?.interrupt()
            runCatching {
                audioTrack?.pause()
                audioTrack?.flush()
                audioTrack?.release()
            }
            audioTrack = null
            workerThread = null
        }
    }
}
