package com.example.putttempo

import kotlin.math.roundToLong

val BPM_PRESETS = listOf(82, 86, 90, 95, 100, 106, 113, 120, 129)
val RATIO_PRESETS = listOf(1.5, 2.0, 2.1, 2.2, 2.3, 2.4)

enum class PracticeMode { STROKE, RHYTHM }
enum class FeedbackMode { HAPTIC, AUDIO, BOTH }
enum class BeatPhase { IDLE, START, TOP, IMPACT }

data class TempoSettings(
    val bpmIndex: Int = 2, // 90 BPM
    val ratioIndex: Int = 1, // 2.0:1
    val mode: PracticeMode = PracticeMode.STROKE,
    val feedback: FeedbackMode = FeedbackMode.HAPTIC,
    val strokeDetectionEnabled: Boolean = true
) {
    val bpm: Int get() = BPM_PRESETS[bpmIndex.coerceIn(0, BPM_PRESETS.lastIndex)]
    val ratio: Double get() = RATIO_PRESETS[ratioIndex.coerceIn(0, RATIO_PRESETS.lastIndex)]
}

data class TempoTiming(
    val backswingMs: Long,
    val throughMs: Long,
    val followThroughPauseMs: Long
) {
    companion object {
        const val DEFAULT_RESET_PAUSE_MS = 2000L

        fun compute(
            bpm: Int,
            ratio: Double,
            mode: PracticeMode,
            resetPauseMs: Long = DEFAULT_RESET_PAUSE_MS
        ): TempoTiming {
            require(bpm > 0) { "BPM must be positive" }
            require(ratio > 0.0) { "Ratio must be positive" }
            val backswingMs = (60_000.0 / bpm).roundToLong()
            val throughMs = (backswingMs / ratio).roundToLong()
            val pauseMs = if (mode == PracticeMode.STROKE) resetPauseMs else backswingMs
            return TempoTiming(
                backswingMs = backswingMs,
                throughMs = throughMs,
                followThroughPauseMs = pauseMs
            )
        }
    }
}
