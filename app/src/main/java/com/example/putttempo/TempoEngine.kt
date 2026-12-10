package com.example.putttempo

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

class TempoEngine(context: Context) {

    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        manager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    // Pre-baked low-latency tones: Start (660 Hz), Transition (880 Hz), Impact (1320 Hz)
    private val toneStart = buildStaticTone(freqHz = 660.0, durationMs = 45)
    private val toneTop = buildStaticTone(freqHz = 880.0, durationMs = 45)
    private val toneImpact = buildStaticTone(freqHz = 1320.0, durationMs = 65)

    // Differentiated haptic pulses
    private val vibStart = VibrationEffect.createOneShot(30, 110)
    private val vibTop = VibrationEffect.createOneShot(40, 180)
    private val vibImpact = VibrationEffect.createOneShot(65, 255)
    private val vibTick = VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)

    private var job: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    fun start(
        bpm: Int,
        ratio: Double,
        mode: PracticeMode,
        feedback: FeedbackMode,
        resetPauseMs: Long = TempoTiming.DEFAULT_RESET_PAUSE_MS,
        onPhaseChange: (BeatPhase) -> Unit
    ) {
        stop()

        val timing = TempoTiming.compute(bpm, ratio, mode, resetPauseMs)

        job = scope.launch {
            var nextTick = SystemClock.elapsedRealtime() + 250L // brief lead-in

            while (isActive) {
                // Beat 1: Start Backswing
                waitUntil(nextTick)
                if (!isActive) break
                triggerCue(BeatPhase.START, feedback)
                withContext(Dispatchers.Main) { onPhaseChange(BeatPhase.START) }
                nextTick += timing.backswingMs

                // Beat 2: Top of Backswing / Transition
                waitUntil(nextTick)
                if (!isActive) break
                triggerCue(BeatPhase.TOP, feedback)
                withContext(Dispatchers.Main) { onPhaseChange(BeatPhase.TOP) }
                nextTick += timing.throughMs

                // Beat 3: Impact
                waitUntil(nextTick)
                if (!isActive) break
                triggerCue(BeatPhase.IMPACT, feedback)
                withContext(Dispatchers.Main) { onPhaseChange(BeatPhase.IMPACT) }

                // Brief visual hold, then reset to IDLE during the pause
                delay(180L)
                if (isActive && mode == PracticeMode.STROKE) {
                    withContext(Dispatchers.Main) { onPhaseChange(BeatPhase.IDLE) }
                }
                nextTick += timing.followThroughPauseMs
            }
        }
    }

    fun vibrateDetent() {
        vibrator.vibrate(vibTick)
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    fun release() {
        stop()
        scope.cancel()
        toneStart.release()
        toneTop.release()
        toneImpact.release()
    }

    private suspend fun waitUntil(targetElapsedMs: Long) {
        val remaining = targetElapsedMs - SystemClock.elapsedRealtime()
        if (remaining > 0) delay(remaining)
    }

    private fun triggerCue(phase: BeatPhase, feedback: FeedbackMode) {
        val doHaptic = feedback == FeedbackMode.HAPTIC || feedback == FeedbackMode.BOTH
        val doAudio = feedback == FeedbackMode.AUDIO || feedback == FeedbackMode.BOTH

        if (doHaptic) {
            val effect = when (phase) {
                BeatPhase.START -> vibStart
                BeatPhase.TOP -> vibTop
                BeatPhase.IMPACT -> vibImpact
                BeatPhase.IDLE -> return
            }
            vibrator.vibrate(effect)
        }

        if (doAudio) {
            val track = when (phase) {
                BeatPhase.START -> toneStart
                BeatPhase.TOP -> toneTop
                BeatPhase.IMPACT -> toneImpact
                BeatPhase.IDLE -> return
            }
            playStaticTrack(track)
        }
    }

    private fun playStaticTrack(track: AudioTrack) {
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
            track.reloadStaticData()
            track.play()
        } catch (_: IllegalStateException) {
            // Ignore rapid restart race conditions
        }
    }

    private fun buildStaticTone(freqHz: Double, durationMs: Int): AudioTrack {
        val sampleRate = 44100
        val numSamples = (sampleRate * durationMs) / 1000
        val samples = ShortArray(numSamples)
        val fadeSamples = (sampleRate * 0.005).toInt().coerceAtMost(numSamples / 2)

        for (i in 0 until numSamples) {
            val env = when {
                i < fadeSamples -> i.toDouble() / fadeSamples
                i > numSamples - fadeSamples -> (numSamples - i).toDouble() / fadeSamples
                else -> 1.0
            }
            val angle = 2.0 * PI * i * freqHz / sampleRate
            samples[i] = (sin(angle) * env * Short.MAX_VALUE * 0.85).toInt().toShort()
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
            .setBufferSizeInBytes(samples.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(samples, 0, samples.size)
        return track
    }
}
