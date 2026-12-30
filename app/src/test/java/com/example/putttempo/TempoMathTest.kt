package com.example.putttempo

import org.junit.Assert.assertEquals
import org.junit.Test

class TempoMathTest {

    @Test
    fun `90 BPM at 2_0 ratio in Stroke mode matches puttronome timing`() {
        val timing = TempoTiming.compute(
            bpm = 90,
            ratio = 2.0,
            mode = PracticeMode.STROKE
        )
        assertEquals(667L, timing.backswingMs)
        assertEquals(334L, timing.throughMs)
        assertEquals(2000L, timing.followThroughPauseMs)
    }

    @Test
    fun `120 BPM at 2_0 ratio in Rhythm mode loops with backswing pause`() {
        val timing = TempoTiming.compute(
            bpm = 120,
            ratio = 2.0,
            mode = PracticeMode.RHYTHM
        )
        assertEquals(500L, timing.backswingMs)
        assertEquals(250L, timing.throughMs)
        assertEquals(500L, timing.followThroughPauseMs)
    }

    @Test
    fun `presets match exact puttronome BPM and ratio sets`() {
        assertEquals(listOf(82, 86, 90, 95, 100, 106, 113, 120, 129), BPM_PRESETS)
        assertEquals(listOf(1.5, 2.0, 2.1, 2.2, 2.3, 2.4), RATIO_PRESETS)
    }

    @Test
    fun `settings coerce out-of-range indices safely`() {
        val low = TempoSettings(bpmIndex = -5, ratioIndex = -1)
        val high = TempoSettings(bpmIndex = 99, ratioIndex = 99)
        assertEquals(82, low.bpm)
        assertEquals(1.5, low.ratio, 0.0001)
        assertEquals(129, high.bpm)
        assertEquals(2.4, high.ratio, 0.0001)
    }
}
