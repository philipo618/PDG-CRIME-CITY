package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.SoundPool
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Hybrid native game audio engine combining:
 * 1) Real sampled OGG vehicle SFX via Android SoundPool (crashes, tire skids, air brakes, horns,
 *    door slam, engine startup/shutoff, gear shifts, turbo blowoff, acceleration).
 * 2) Real-time procedural PCM AudioTrack synthesizer (22,050 Hz mono) for continuous pitch-scaled
 *    RPM harmonics, on-foot footsteps, police siren, and coastal city ambient synth groove controlled
 *    by Settings.musicVolume.
 * 3) Clean Android AudioManager AudioFocus lifecycle.
 */
class PdgAudioEngine(
    private val appContext: Context? = null
) {
    companion object {
        private const val SAMPLE_RATE = 22050
        private const val CHUNK_SAMPLES = 512
        private const val SFX_BASE_PATH = "game/audio/sfx/"
    }

    @Volatile private var soundEnabled = true
    @Volatile private var engineVolume = 0.8f
    @Volatile private var sfxVolume = 0.85f
    @Volatile private var musicVolume = 0.0f
    @Volatile private var focusGainMultiplier = 1.0f
    @Volatile private var isPaused = true
    @Volatile private var isReleased = false

    @Volatile private var targetRpm = 0.16f
    @Volatile private var targetThrottle = 0f
    @Volatile private var targetDrifting = false
    @Volatile private var targetNitro = false
    @Volatile private var targetOnFoot = false
    @Volatile private var targetFootSpeedMs = 0f
    @Volatile private var targetSirenActive = false
    @Volatile private var isBodaBoda = false

    @Volatile private var impactBurst = 0f
    @Volatile private var actionPulseSamples = 0
    @Volatile private var chimeSamplesRemaining = 0
    @Volatile private var chimeFreq = 880f

    private var lastDriftOggMs = 0L
    private var prevOnFootState: Boolean? = null
    private var prevNitroState = false
    private var prevRpmBand = 0

    private val trackLock = Any()
    private var workerThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    private var soundPool: SoundPool? = null
    private val loadedSampleIds = mutableMapOf<String, Int>()
    @Volatile private var soundPoolInitStarted = false

    private val audioManager: AudioManager? =
        appContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> focusGainMultiplier = 1.0f
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> focusGainMultiplier = 0.25f
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, AudioManager.AUDIOFOCUS_LOSS -> focusGainMultiplier = 0.0f
        }
    }

    private fun ensureSoundPoolInitialized() {
        val ctx = appContext ?: return
        if (soundPoolInitStarted || isReleased) return
        synchronized(trackLock) {
            if (soundPoolInitStarted || isReleased) return
            soundPoolInitStarted = true
            thread(start = true, isDaemon = true, name = "pdg-sfx-loader") {
                runCatching {
                    val pool = SoundPool.Builder()
                        .setMaxStreams(10)
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .build()

                    val sfxNames = listOf(
                        "car_crash_01.ogg",
                        "car_crash_02.ogg",
                        "tire_skid_01.ogg",
                        "tire_skid_02.ogg",
                        "air_brake_01.ogg",
                        "horn_01.ogg",
                        "truck_horn_01.ogg",
                        "door_close_01.ogg",
                        "start_up_01.ogg",
                        "shut_off_01.ogg",
                        "gear_shift_01.ogg",
                        "turbo_blowoff_01.ogg",
                        "accelerate_01.ogg",
                        "rev_01.ogg",
                        "motorbike_rev_01.ogg"
                    )
                    val loaded = LinkedHashMap<String, Int>(sfxNames.size)
                    for (name in sfxNames) {
                        if (isReleased) break
                        runCatching {
                            ctx.assets.openFd("$SFX_BASE_PATH$name").use { fd ->
                                val id = pool.load(fd, 1)
                                if (id > 0) loaded[name] = id
                            }
                        }
                    }
                    synchronized(trackLock) {
                        if (isReleased) {
                            pool.release()
                        } else {
                            loadedSampleIds.clear()
                            loadedSampleIds.putAll(loaded)
                            soundPool = pool
                        }
                    }
                }
            }
        }
    }

    private fun playOgg(name: String, vol: Float, rate: Float = 1.0f): Boolean {
        if (!soundEnabled || isPaused || isReleased) return false
        val pool = soundPool ?: return false
        val sampleId = loadedSampleIds[name] ?: return false
        val finalVol = (vol * sfxVolume * focusGainMultiplier).coerceIn(0.02f, 1.0f)
        return runCatching {
            pool.play(sampleId, finalVol, finalVol, 1, 0, rate.coerceIn(0.6f, 1.6f)) > 0
        }.getOrDefault(false)
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        if (focusRequest == null) {
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(focusListener)
                .build()
        }
        focusRequest?.let { req ->
            runCatching {
                val res = am.requestAudioFocus(req)
                if (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                    focusGainMultiplier = 1.0f
                }
            }
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        focusRequest?.let { req ->
            runCatching { am.abandonAudioFocusRequest(req) }
        }
    }

    fun applyVolumeSettings(
        enabled: Boolean,
        engineVol: Float,
        sfxVol: Float,
        musicVol: Float = musicVolume
    ) {
        soundEnabled = enabled
        engineVolume = engineVol.coerceIn(0f, 1f)
        sfxVolume = sfxVol.coerceIn(0f, 1f)
        musicVolume = musicVol.coerceIn(0f, 1f)
    }

    fun startLoop() {
        ensureSoundPoolInitialized()
        synchronized(trackLock) {
            if (isReleased) return
            isPaused = false
            requestAudioFocus()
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
                    var bassPhase = 0.0
                    var padPhaseA = 0.0
                    var padPhaseB = 0.0
                    var musicSampleCounter = 0L
                    var stepAccumSamples = 0
                    var footBurst = 0f
                    var smoothedRpm = 0.16f

                    // Coastal Dar city bass progression (F2 - Ab2 - Bb2 - C3, 96 BPM -> 1 bar = ~2.5s)
                    val bassNotes = doubleArrayOf(87.31, 103.83, 116.54, 130.81)
                    val padNotesA = doubleArrayOf(174.61, 207.65, 233.08, 261.63)
                    val padNotesB = doubleArrayOf(261.63, 311.13, 349.23, 392.00)

                    try {
                        while (!isReleased) {
                            if (isPaused || !soundEnabled) {
                                Thread.sleep(25)
                                continue
                            }

                            smoothedRpm += (targetRpm - smoothedRpm) * 0.12f
                            val focus = focusGainMultiplier
                            val baseFreq = (if (isBodaBoda) 68.0 else 52.0) + smoothedRpm * 168.0
                            val engGain = if (targetOnFoot) 0f else engineVolume * (0.14f + targetThrottle * 0.12f) * focus
                            val sfxGain = sfxVolume * focus
                            val musGain = musicVolume * focus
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

                                if (musGain > 0.01f) {
                                    // Warm coastal synthwave/afrobeats instrumental loop (96 BPM)
                                    val barLen = SAMPLE_RATE * 2
                                    val barIdx = ((musicSampleCounter / barLen) % 4).toInt()
                                    val beatPos = (musicSampleCounter % (SAMPLE_RATE / 2)).toDouble() / (SAMPLE_RATE / 2)
                                    val bassEnv = exp(-beatPos * 3.2)
                                    val bf = bassNotes[barIdx]
                                    bassPhase = (bassPhase + (2.0 * PI * bf) / SAMPLE_RATE) % (2.0 * PI)
                                    padPhaseA = (padPhaseA + (2.0 * PI * padNotesA[barIdx]) / SAMPLE_RATE) % (2.0 * PI)
                                    padPhaseB = (padPhaseB + (2.0 * PI * padNotesB[barIdx]) / SAMPLE_RATE) % (2.0 * PI)
                                    val bassSig = sin(bassPhase) * 0.42 * bassEnv
                                    val padSig = (sin(padPhaseA) * 0.22 + sin(padPhaseB) * 0.16)
                                    val shakerEnv = if (beatPos > 0.48 && beatPos < 0.56) 0.06 else 0.0
                                    val shaker = (Random.nextFloat() * 2f - 1f) * shakerEnv
                                    sample += (bassSig + padSig + shaker) * musGain * 0.40
                                    musicSampleCounter++
                                }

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
                                    sample += (Random.nextFloat() * 2f - 1f) * 0.07f * sfxGain
                                }
                                if (targetNitro) {
                                    sample += (Random.nextFloat() * 2f - 1f) * 0.11f * sfxGain
                                }
                                if (impactBurst > 0.01f) {
                                    sample += (Random.nextFloat() * 2f - 1f) * impactBurst * 0.28f * sfxGain
                                    impactBurst *= 0.996f
                                }
                                if (actionPulseSamples > 0) {
                                    val progress = actionPulseSamples / (SAMPLE_RATE * 0.08f)
                                    sample += (Random.nextFloat() * 2f - 1f) * 0.22f * progress * sfxGain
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
        sirenActive: Boolean = false,
        bodaBodaMode: Boolean = false
    ) {
        val clampedRpm = rpmNorm.coerceIn(0.12f, 1.0f)
        targetRpm = clampedRpm
        targetThrottle = throttle.coerceIn(0f, 1f)
        targetDrifting = isDrifting
        targetNitro = isNitro
        targetOnFoot = isOnFoot
        targetFootSpeedMs = footSpeedMs.coerceAtLeast(0f)
        targetSirenActive = sirenActive
        isBodaBoda = bodaBodaMode

        val prevFoot = prevOnFootState
        if (prevFoot != null && prevFoot != isOnFoot) {
            playOgg("door_close_01.ogg", 0.85f)
            if (!isOnFoot) {
                playOgg("start_up_01.ogg", 0.72f * engineVolume.coerceAtLeast(0.4f))
            } else {
                playOgg("shut_off_01.ogg", 0.65f * engineVolume.coerceAtLeast(0.4f))
            }
        }
        prevOnFootState = isOnFoot

        if (!isOnFoot) {
            val nowMs = System.currentTimeMillis()
            if (isDrifting && nowMs - lastDriftOggMs > 680L) {
                lastDriftOggMs = nowMs
                val skidName = if ((nowMs / 700L) % 2L == 0L) "tire_skid_01.ogg" else "tire_skid_02.ogg"
                playOgg(skidName, 0.72f, rate = 0.95f + clampedRpm * 0.2f)
            }
            if (isNitro && !prevNitroState) {
                playOgg("accelerate_01.ogg", 0.80f, rate = 1.1f)
            } else if (!isNitro && prevNitroState) {
                playOgg("turbo_blowoff_01.ogg", 0.70f)
            }
            prevNitroState = isNitro

            val rpmBand = (clampedRpm * 4.5f).toInt().coerceIn(0, 4)
            if (rpmBand > prevRpmBand && throttle > 0.5f && rpmBand >= 2) {
                playOgg("gear_shift_01.ogg", 0.55f * engineVolume.coerceAtLeast(0.4f))
            }
            prevRpmBand = rpmBand
        } else {
            prevNitroState = false
            prevRpmBand = 0
        }
    }

    fun playCollision(intensity: Float) {
        if (!soundEnabled) return
        val clamped = intensity.coerceIn(0.15f, 1.0f)
        impactBurst = clamped * 0.65f
        val name = if (clamped > 0.55f) "car_crash_02.ogg" else "car_crash_01.ogg"
        playOgg(name, clamped, rate = 0.92f + clamped * 0.16f)
    }

    fun playActionPulse() {
        if (!soundEnabled) return
        if (!targetOnFoot) {
            if (!playOgg("horn_01.ogg", 0.85f)) {
                actionPulseSamples = (SAMPLE_RATE * 0.08).toInt()
            }
        } else {
            actionPulseSamples = (SAMPLE_RATE * 0.08).toInt()
        }
    }

    fun playInteractPulse() {
        if (!soundEnabled) return
        if (!targetOnFoot) {
            playOgg("door_close_01.ogg", 0.75f)
        }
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
            abandonAudioFocus()
        }
    }

    fun release() {
        synchronized(trackLock) {
            if (isReleased) return
            isReleased = true
            isPaused = true
            workerThread?.interrupt()
            abandonAudioFocus()
            runCatching {
                soundPool?.release()
            }
            soundPool = null
            loadedSampleIds.clear()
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
