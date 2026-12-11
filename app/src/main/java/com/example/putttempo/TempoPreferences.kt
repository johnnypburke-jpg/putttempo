package com.example.putttempo

import android.content.Context
import androidx.wear.tiles.TileService
import com.example.putttempo.tile.PuttTempoTileService
import com.example.putttempo.wind.DistanceUnit
import com.example.putttempo.wind.WeatherSnapshot
import com.example.putttempo.wind.WindCaddieSettings
import com.example.putttempo.wind.WindCalculator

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

    fun loadWindSettings(): WindCaddieSettings {
        val targetYards = prefs.getInt(KEY_WIND_TARGET_YARDS, 150)
            .coerceIn(WindCalculator.MIN_TARGET_YARDS, WindCalculator.MAX_TARGET_YARDS)
        val unit = runCatching {
            DistanceUnit.valueOf(prefs.getString(KEY_WIND_UNIT, DistanceUnit.IMPERIAL.name)!!)
        }.getOrDefault(DistanceUnit.IMPERIAL)
        return WindCaddieSettings(targetYards = targetYards, unit = unit)
    }

    fun saveWindSettings(settings: WindCaddieSettings) {
        prefs.edit()
            .putInt(KEY_WIND_TARGET_YARDS, settings.targetYards)
            .putString(KEY_WIND_UNIT, settings.unit.name)
            .apply()
    }

    fun loadCachedWeather(): WeatherSnapshot? {
        val fetchedAt = prefs.getLong(KEY_WEATHER_FETCHED_AT, 0L)
        if (fetchedAt <= 0L) return null
        return WeatherSnapshot(
            windSpeedMph = prefs.getFloat(KEY_WEATHER_WIND_MPH, 0f).toDouble(),
            windGustMph = prefs.getFloat(KEY_WEATHER_GUST_MPH, 0f).toDouble(),
            windFromDeg = prefs.getFloat(KEY_WEATHER_WIND_DEG, 0f).toDouble(),
            temperatureF = prefs.getFloat(KEY_WEATHER_TEMP_F, 70f).toDouble(),
            elevationMeters = prefs.getFloat(KEY_WEATHER_ELEV_M, 0f).toDouble(),
            latitude = prefs.getFloat(KEY_WEATHER_LAT, 0f).toDouble(),
            longitude = prefs.getFloat(KEY_WEATHER_LON, 0f).toDouble(),
            fetchedAtMillis = fetchedAt
        )
    }

    fun saveCachedWeather(snapshot: WeatherSnapshot) {
        prefs.edit()
            .putFloat(KEY_WEATHER_WIND_MPH, snapshot.windSpeedMph.toFloat())
            .putFloat(KEY_WEATHER_GUST_MPH, snapshot.windGustMph.toFloat())
            .putFloat(KEY_WEATHER_WIND_DEG, snapshot.windFromDeg.toFloat())
            .putFloat(KEY_WEATHER_TEMP_F, snapshot.temperatureF.toFloat())
            .putFloat(KEY_WEATHER_ELEV_M, snapshot.elevationMeters.toFloat())
            .putFloat(KEY_WEATHER_LAT, snapshot.latitude.toFloat())
            .putFloat(KEY_WEATHER_LON, snapshot.longitude.toFloat())
            .putLong(KEY_WEATHER_FETCHED_AT, snapshot.fetchedAtMillis)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "putt_tempo_prefs"
        private const val KEY_BPM_IDX = "bpm_idx"
        private const val KEY_RATIO_IDX = "ratio_idx"
        private const val KEY_MODE = "mode"
        private const val KEY_FEEDBACK = "feedback"
        private const val KEY_STROKE_DETECTION = "stroke_detection"

        private const val KEY_WIND_TARGET_YARDS = "wind_target_yards"
        private const val KEY_WIND_UNIT = "wind_unit"
        private const val KEY_WEATHER_WIND_MPH = "weather_wind_mph"
        private const val KEY_WEATHER_GUST_MPH = "weather_gust_mph"
        private const val KEY_WEATHER_WIND_DEG = "weather_wind_deg"
        private const val KEY_WEATHER_TEMP_F = "weather_temp_f"
        private const val KEY_WEATHER_ELEV_M = "weather_elev_m"
        private const val KEY_WEATHER_LAT = "weather_lat"
        private const val KEY_WEATHER_LON = "weather_lon"
        private const val KEY_WEATHER_FETCHED_AT = "weather_fetched_at"
    }
}
