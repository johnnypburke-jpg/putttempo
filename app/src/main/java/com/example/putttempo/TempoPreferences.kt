package com.example.putttempo

import android.content.Context
import androidx.wear.tiles.TileService
import com.example.putttempo.tile.PuttTempoTileService

class TempoPreferences(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): TempoSettings {
        val bpmIdx = prefs.getInt(KEY_BPM_IDX, 2).coerceIn(0, BPM_PRESETS.lastIndex)
        val ratioIdx = prefs.getInt(KEY_RATIO_IDX, 0).coerceIn(0, RATIO_PRESETS.lastIndex)
        val mode = runCatching {
            PracticeMode.valueOf(prefs.getString(KEY_MODE, PracticeMode.STROKE.name)!!)
        }.getOrDefault(PracticeMode.STROKE)
        val feedback = runCatching {
            FeedbackMode.valueOf(prefs.getString(KEY_FEEDBACK, FeedbackMode.HAPTIC.name)!!)
        }.getOrDefault(FeedbackMode.HAPTIC)
        val strokeDetection = prefs.getBoolean(KEY_STROKE_DETECTION, true)

        return TempoSettings(
            bpmIndex = bpmIdx,
            ratioIndex = ratioIdx,
            mode = mode,
            feedback = feedback,
            strokeDetectionEnabled = strokeDetection
        )
    }

    fun save(settings: TempoSettings) {
        prefs.edit()
            .putInt(KEY_BPM_IDX, settings.bpmIndex)
            .putInt(KEY_RATIO_IDX, settings.ratioIndex)
            .putString(KEY_MODE, settings.mode.name)
            .putString(KEY_FEEDBACK, settings.feedback.name)
            .putBoolean(KEY_STROKE_DETECTION, settings.strokeDetectionEnabled)
            .apply()

        // Keep the Wear OS Tile in sync with the latest saved preset
        runCatching {
            TileService.getUpdater(context).requestUpdate(PuttTempoTileService::class.java)
        }
    }

    companion object {
        private const val PREFS_NAME = "putt_tempo_prefs"
        private const val KEY_BPM_IDX = "bpm_idx"
        private const val KEY_RATIO_IDX = "ratio_idx"
        private const val KEY_MODE = "mode"
        private const val KEY_FEEDBACK = "feedback"
        private const val KEY_STROKE_DETECTION = "stroke_detection"
    }
}
