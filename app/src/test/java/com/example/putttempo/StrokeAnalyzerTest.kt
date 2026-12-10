package com.example.putttempo

import com.example.putttempo.sensor.DetectorState
import com.example.putttempo.sensor.StrokeAnalyzer
import com.example.putttempo.sensor.StrokeMeasurement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class StrokeAnalyzerTest {

    @Test
    fun `detects 90 BPM 2_0 ratio stroke along arbitrary 3D axis`() {
        val analyzer = StrokeAnalyzer()
        val dtMs = 20L // 50 Hz
        var nowNs = 0L

        // Arbitrary diagonal unit vector (simulating rotated watch on wrist)
        val invSqrt3 = (1.0 / sqrt(3.0)).toFloat()

        // 1. Address stillness (400 ms)
        repeat(21) {
            assertNull(analyzer.onSample(0.05f, -0.05f, 0.02f, nowNs))
            nowNs += dtMs * 1_000_000L
        }
        assertEquals(DetectorState.ARMED, analyzer.state)

        // 2. Backswing (660 ms = 33 samples): one full sine cycle of accel (pos then neg -> v returns to 0)
        var detected: StrokeMeasurement? = null
        val backswingSteps = 33
        for (i in 0 until backswingSteps) {
            val phase = (i.toDouble() / backswingSteps) * 2.0 * PI
            val a = (2.2 * sin(phase)).toFloat()
            val sample = if (i == 0) 0.9f else a // crisp start above threshold
            detected = analyzer.onSample(sample * invSqrt3, sample * invSqrt3, sample * invSqrt3, nowNs)
            assertNull(detected)
            nowNs += dtMs * 1_000_000L
        }
        assertEquals(DetectorState.THROUGH_SWING, analyzer.state)

        // 3. Through-swing (320 ms = 16 samples): negative accel accelerating toward ball, then impact decel
        for (i in 0 until 15) {
            val a = -2.4f
            detected = analyzer.onSample(a * invSqrt3, a * invSqrt3, a * invSqrt3, nowNs)
            assertNull(detected)
            nowNs += dtMs * 1_000_000L
        }

        // Impact deceleration sample
        detected = analyzer.onSample(1.5f * invSqrt3, 1.5f * invSqrt3, 1.5f * invSqrt3, nowNs)
        assertNotNull("Expected stroke measurement at impact", detected)
        assertEquals(DetectorState.COOLDOWN, analyzer.state)

        val result = detected!!
        assertTrue("Backswing should be ~660ms, was ${result.backswingMs}", result.backswingMs in 580L..740L)
        assertTrue("Through-swing should be ~320ms, was ${result.throughMs}", result.throughMs in 260L..380L)
        assertTrue("Ratio should be near 2.0, was ${result.measuredRatio}", result.measuredRatio in 1.7..2.3)
    }

    @Test
    fun `ignores small jitter while armed`() {
        val analyzer = StrokeAnalyzer()
        var nowNs = 0L
        repeat(25) {
            assertNull(analyzer.onSample(0.05f, 0.05f, 0.05f, nowNs))
            nowNs += 20_000_000L
        }
        assertEquals(DetectorState.ARMED, analyzer.state)

        // Small micro-movements below startThreshold
        repeat(30) {
            assertNull(analyzer.onSample(0.25f, -0.20f, 0.10f, nowNs))
            nowNs += 20_000_000L
        }
        assertEquals(DetectorState.ARMED, analyzer.state)
    }
}
