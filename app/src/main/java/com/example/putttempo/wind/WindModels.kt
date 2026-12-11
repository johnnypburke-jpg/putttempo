package com.example.putttempo.wind

enum class DistanceUnit {
    IMPERIAL, // yards, mph, °F, ft
    METRIC    // meters, km/h, °C, m
}

enum class WindEffectCategory {
    CALM,
    HURTING,
    HELPING,
    CROSS
}

data class WeatherSnapshot(
    val windSpeedMph: Double,
    val windGustMph: Double,
    val windFromDeg: Double,
    val temperatureF: Double,
    val elevationMeters: Double,
    val latitude: Double,
    val longitude: Double,
    val fetchedAtMillis: Long
)

data class PlaysLikeResult(
    val targetYards: Int,
    val playsLikeYards: Int,
    val deltaYards: Int,
    val headwindMph: Double,
    val crosswindFromRightMph: Double,
    val aimOffsetYards: Int, // > 0 means aim RIGHT (wind blowing R->L), < 0 means aim LEFT (wind blowing L->R)
    val windArrowDeg: Float, // 0° = up (12 o'clock, tailwind), 180° = down (6 o'clock, headwind), 90° = right (3 o'clock)
    val windLabel: String,
    val category: WindEffectCategory
)

data class WindCaddieSettings(
    val targetYards: Int = 150,
    val unit: DistanceUnit = DistanceUnit.IMPERIAL
)
