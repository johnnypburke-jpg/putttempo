package com.example.putttempo.wind

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object WindCalculator {

    const val MIN_TARGET_YARDS = 30
    const val MAX_TARGET_YARDS = 300
    const val STEP_YARDS = 5

    private const val YARDS_TO_METERS = 0.9144
    private const val MPH_TO_KMH = 1.609344
    private const val METERS_TO_FEET = 3.28084

    private const val CALM_THRESHOLD_MPH = 2.0
    private const val BASELINE_TEMP_F = 70.0

    /**
     * Normalizes an angle in degrees to [0, 360).
     */
    fun normalizeBearing(deg: Double): Double {
        val mod = deg % 360.0
        return if (mod < 0.0) mod + 360.0 else mod
    }

    /**
     * Normalizes an angle in degrees to (-180, 180].
     */
    fun normalizeSignedAngle(deg: Double): Double {
        var angle = normalizeBearing(deg)
        if (angle > 180.0) angle -= 360.0
        return angle
    }

    /**
     * Computes relative wind vector, "Plays Like" distance, and lateral aim offset
     * for a golf shot aimed along [shotBearingDeg] given [weather].
     *
     * Rules of thumb (TrackMan / PGA Tour standard):
     * - Headwind: +1.0% distance per mph
     * - Tailwind: -0.5% distance per mph
     * - Crosswind drift: ~0.5% of shot distance per mph of crosswind
     * - Temperature: +0.1% distance per °F below 70°F (denser air), -0.1% per °F above 70°F
     * - Altitude: -2.0% distance per 1,000 ft of elevation (thinner air)
     */
    fun calculate(
        targetYards: Int,
        shotBearingDeg: Double,
        weather: WeatherSnapshot
    ): PlaysLikeResult {
        val clampedTarget = targetYards.coerceIn(MIN_TARGET_YARDS, MAX_TARGET_YARDS)

        // Meteorological windFromDeg is the direction wind is blowing FROM.
        // relDeg = 0° => wind coming straight from target (pure headwind)
        // relDeg = +90° => wind coming from golfer's right (blowing R->L, pushes ball left)
        // relDeg = -90° => wind coming from golfer's left (blowing L->R, pushes ball right)
        // relDeg = 180° => wind coming from behind golfer (pure tailwind)
        val relDeg = normalizeSignedAngle(weather.windFromDeg - shotBearingDeg)
        val relRad = Math.toRadians(relDeg)

        val headwindMph = weather.windSpeedMph * cos(relRad)
        val crosswindFromRightMph = weather.windSpeedMph * sin(relRad)

        // Arrow points in the direction the wind is blowing TOWARD relative to 12 o'clock (target)
        val windArrowDeg = normalizeBearing(relDeg + 180.0).toFloat()

        // Distance adjustment percentages
        val windPct = if (headwindMph >= 0.0) {
            headwindMph * 0.01
        } else {
            headwindMph * 0.005 // negative -> plays shorter
        }
        val tempPct = (BASELINE_TEMP_F - weather.temperatureF) * 0.001
        val elevationFeet = weather.elevationMeters * METERS_TO_FEET
        val altitudePct = -(elevationFeet / 1000.0) * 0.02

        val totalFactor = (1.0 + windPct + tempPct + altitudePct).coerceAtLeast(0.5)
        val playsLikeYards = (clampedTarget * totalFactor).roundToInt().coerceAtLeast(10)
        val deltaYards = playsLikeYards - clampedTarget

        // Lateral drift: if crosswindFromRightMph > 0 (blowing R->L), ball drifts left, so aim RIGHT (+)
        // Round symmetrically away from zero so L->R and R->L crosswinds produce matching offsets.
        val rawAim = clampedTarget * crosswindFromRightMph * 0.005
        val aimOffsetYards = if (rawAim >= 0.0) rawAim.roundToInt() else -(-rawAim).roundToInt()

        val (label, category) = classifyWind(
            windSpeedMph = weather.windSpeedMph,
            headwindMph = headwindMph,
            crosswindFromRightMph = crosswindFromRightMph
        )

        return PlaysLikeResult(
            targetYards = clampedTarget,
            playsLikeYards = playsLikeYards,
            deltaYards = deltaYards,
            headwindMph = headwindMph,
            crosswindFromRightMph = crosswindFromRightMph,
            aimOffsetYards = aimOffsetYards,
            windArrowDeg = windArrowDeg,
            windLabel = label,
            category = category
        )
    }

    private fun classifyWind(
        windSpeedMph: Double,
        headwindMph: Double,
        crosswindFromRightMph: Double
    ): Pair<String, WindEffectCategory> {
        if (windSpeedMph < CALM_THRESHOLD_MPH) {
            return "CALM" to WindEffectCategory.CALM
        }

        val headRatio = headwindMph / windSpeedMph
        val crossRatio = crosswindFromRightMph / windSpeedMph

        val hasHead = headRatio >= 0.35
        val hasTail = headRatio <= -0.35
        val hasCross = abs(crossRatio) >= 0.35
        val crossDir = if (crosswindFromRightMph > 0.0) "R→L" else "L→R"

        return when {
            hasHead && hasCross -> "HURT $crossDir" to WindEffectCategory.HURTING
            hasHead -> "HURTING" to WindEffectCategory.HURTING
            hasTail && hasCross -> "HELP $crossDir" to WindEffectCategory.HELPING
            hasTail -> "HELPING" to WindEffectCategory.HELPING
            else -> "CROSS $crossDir" to WindEffectCategory.CROSS
        }
    }

    fun formatDistance(yards: Int, unit: DistanceUnit): Int = when (unit) {
        DistanceUnit.IMPERIAL -> yards
        DistanceUnit.METRIC -> (yards * YARDS_TO_METERS).roundToInt()
    }

    fun formatWindSpeed(mph: Double, unit: DistanceUnit): Int = when (unit) {
        DistanceUnit.IMPERIAL -> mph.roundToInt()
        DistanceUnit.METRIC -> (mph * MPH_TO_KMH).roundToInt()
    }

    fun formatTemperature(tempF: Double, unit: DistanceUnit): Int = when (unit) {
        DistanceUnit.IMPERIAL -> tempF.roundToInt()
        DistanceUnit.METRIC -> ((tempF - 32.0) * 5.0 / 9.0).roundToInt()
    }

    fun formatElevation(elevationMeters: Double, unit: DistanceUnit): Int = when (unit) {
        DistanceUnit.IMPERIAL -> (elevationMeters * METERS_TO_FEET).roundToInt()
        DistanceUnit.METRIC -> elevationMeters.roundToInt()
    }

    fun cardinalDirection(bearingDeg: Double): String {
        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val normalized = normalizeBearing(bearingDeg)
        val index = ((normalized + 22.5) / 45.0).toInt() % 8
        return dirs[index]
    }
}
