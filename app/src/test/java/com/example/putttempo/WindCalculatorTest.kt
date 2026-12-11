package com.example.putttempo

import com.example.putttempo.wind.DistanceUnit
import com.example.putttempo.wind.OpenMeteoClient
import com.example.putttempo.wind.WeatherSnapshot
import com.example.putttempo.wind.WindCalculator
import com.example.putttempo.wind.WindEffectCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WindCalculatorTest {

    private fun baselineWeather(
        windSpeedMph: Double = 10.0,
        windGustMph: Double = 10.0,
        windFromDeg: Double = 0.0,
        temperatureF: Double = 70.0,
        elevationMeters: Double = 0.0
    ) = WeatherSnapshot(
        windSpeedMph = windSpeedMph,
        windGustMph = windGustMph,
        windFromDeg = windFromDeg,
        temperatureF = temperatureF,
        elevationMeters = elevationMeters,
        latitude = 33.5,
        longitude = -82.0,
        fetchedAtMillis = 1_700_000_000_000L
    )

    @Test
    fun `pure 10 mph headwind adds 10 percent plays-like distance`() {
        // Aiming North (0°), wind blowing FROM North (0°) => pure headwind
        val result = WindCalculator.calculate(
            targetYards = 150,
            shotBearingDeg = 0.0,
            weather = baselineWeather(windSpeedMph = 10.0, windFromDeg = 0.0)
        )
        assertEquals(165, result.playsLikeYards)
        assertEquals(15, result.deltaYards)
        assertEquals(0, result.aimOffsetYards)
        assertEquals(180f, result.windArrowDeg, 0.01f)
        assertEquals("HURTING", result.windLabel)
        assertEquals(WindEffectCategory.HURTING, result.category)
    }

    @Test
    fun `pure 10 mph tailwind subtracts 5 percent plays-like distance`() {
        // Aiming North (0°), wind blowing FROM South (180°) => pure tailwind
        val result = WindCalculator.calculate(
            targetYards = 200,
            shotBearingDeg = 0.0,
            weather = baselineWeather(windSpeedMph = 10.0, windFromDeg = 180.0)
        )
        assertEquals(190, result.playsLikeYards)
        assertEquals(-10, result.deltaYards)
        assertEquals(0, result.aimOffsetYards)
        assertEquals(0f, result.windArrowDeg, 0.01f)
        assertEquals("HELPING", result.windLabel)
        assertEquals(WindEffectCategory.HELPING, result.category)
    }

    @Test
    fun `right-to-left crosswind recommends aiming right`() {
        // Aiming North (0°), wind FROM East (90°) blows R->L (270° arrow), pushes ball left => aim RIGHT (+)
        val result = WindCalculator.calculate(
            targetYards = 150,
            shotBearingDeg = 0.0,
            weather = baselineWeather(windSpeedMph = 10.0, windFromDeg = 90.0)
        )
        assertEquals(150, result.playsLikeYards)
        assertEquals(8, result.aimOffsetYards) // 150 * 10 * 0.005 = 7.5 -> 8
        assertEquals(270f, result.windArrowDeg, 0.01f)
        assertEquals("CROSS R→L", result.windLabel)
        assertEquals(WindEffectCategory.CROSS, result.category)
    }

    @Test
    fun `left-to-right crosswind recommends aiming left`() {
        // Aiming North (0°), wind FROM West (270°) blows L->R (90° arrow), pushes ball right => aim LEFT (-)
        val result = WindCalculator.calculate(
            targetYards = 150,
            shotBearingDeg = 0.0,
            weather = baselineWeather(windSpeedMph = 10.0, windFromDeg = 270.0)
        )
        assertEquals(150, result.playsLikeYards)
        assertEquals(-8, result.aimOffsetYards)
        assertEquals(90f, result.windArrowDeg, 0.01f)
        assertEquals("CROSS L→R", result.windLabel)
        assertEquals(WindEffectCategory.CROSS, result.category)
    }

    @Test
    fun `high altitude makes ball play significantly shorter`() {
        // ~5,280 ft (1609.34 m) elevation => ~10.6% shorter => 150 * 0.8944 = 134 yds
        val result = WindCalculator.calculate(
            targetYards = 150,
            shotBearingDeg = 0.0,
            weather = baselineWeather(windSpeedMph = 0.0, elevationMeters = 1609.34)
        )
        assertEquals(134, result.playsLikeYards)
        assertEquals("CALM", result.windLabel)
        assertEquals(WindEffectCategory.CALM, result.category)
    }

    @Test
    fun `cold air makes ball play slightly longer`() {
        // 50°F (20°F below 70°F) => +2% => 200 * 1.02 = 204 yds
        val result = WindCalculator.calculate(
            targetYards = 200,
            shotBearingDeg = 0.0,
            weather = baselineWeather(windSpeedMph = 0.0, temperatureF = 50.0)
        )
        assertEquals(204, result.playsLikeYards)
    }

    @Test
    fun `unit conversions format imperial and metric accurately`() {
        assertEquals(150, WindCalculator.formatDistance(150, DistanceUnit.IMPERIAL))
        assertEquals(137, WindCalculator.formatDistance(150, DistanceUnit.METRIC))
        assertEquals(10, WindCalculator.formatWindSpeed(10.0, DistanceUnit.IMPERIAL))
        assertEquals(16, WindCalculator.formatWindSpeed(10.0, DistanceUnit.METRIC))
        assertEquals(68, WindCalculator.formatTemperature(68.0, DistanceUnit.IMPERIAL))
        assertEquals(20, WindCalculator.formatTemperature(68.0, DistanceUnit.METRIC))
        assertEquals(328, WindCalculator.formatElevation(100.0, DistanceUnit.IMPERIAL))
        assertEquals(100, WindCalculator.formatElevation(100.0, DistanceUnit.METRIC))
    }

    @Test
    fun `open-meteo json parser extracts current weather and elevation`() {
        val sampleJson = """
            {
              "latitude": 33.503,
              "longitude": -82.020,
              "elevation": 128.5,
              "current_units": {
                "time": "iso8601",
                "interval": "seconds",
                "temperature_2m": "°F",
                "wind_speed_10m": "mp/h",
                "wind_direction_10m": "°",
                "wind_gusts_10m": "mp/h"
              },
              "current": {
                "time": "2026-12-11T19:30",
                "interval": 900,
                "temperature_2m": 68.4,
                "wind_speed_10m": 12.3,
                "wind_direction_10m": 245,
                "wind_gusts_10m": 19.1
              }
            }
        """.trimIndent()

        val snapshot = OpenMeteoClient.parseOpenMeteoJson(
            json = sampleJson,
            latitude = 33.503,
            longitude = -82.020,
            fetchedAtMillis = 123456789L
        )
        assertEquals(12.3, snapshot.windSpeedMph, 0.001)
        assertEquals(19.1, snapshot.windGustMph, 0.001)
        assertEquals(245.0, snapshot.windFromDeg, 0.001)
        assertEquals(68.4, snapshot.temperatureF, 0.001)
        assertEquals(128.5, snapshot.elevationMeters, 0.001)
        assertTrue(OpenMeteoClient.buildUrl(33.503, -82.020).contains("wind_speed_unit=mph"))
    }
}
