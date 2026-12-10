package com.example.putttempo.sensor

import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class DetectorState {
    IDLE,
    ARMED,
    BACKSWING,
    THROUGH_SWING,
    COOLDOWN
}

data class StrokeMeasurement(
    val backswingMs: Long,
    val throughMs: Long,
    val measuredRatio: Double,
    val measuredBpm: Int
)

/**
 * Pure, orientation-independent putting stroke analyzer.
 *
 * Consumes 3-axis linear acceleration samples (m/s^2, gravity removed) with nanosecond timestamps.
 * Locks onto the initial backswing acceleration axis so it works identically regardless of
 * watch orientation or left/right-handed grip.
 */
class StrokeAnalyzer(
    private val stillThreshold: Float = 0.35f,
    private val stillDurationNs: Long = 350_000_000L,
    private val startThreshold: Float = 0.65f,
    private val minBackswingVelocity: Float = 0.12f,
    private val minForwardVelocity: Float = -0.12f,
    private val minBackswingNs: Long = 250_000_000L,
    private val maxBackswingNs: Long = 1_500_000_000L,
    private val minThroughNs: Long = 100_000_000L,
    private val maxThroughNs: Long = 900_000_000L,
    private val impactDecelThreshold: Float = 0.25f,
    private val cooldownNs: Long = 1_000_000_000L
) {
    var state: DetectorState = DetectorState.IDLE
        private set

    private var lastTimestampNs: Long = 0L
    private var stillStartNs: Long = 0L
    private var backswingStartNs: Long = 0L
    private var transitionNs: Long = 0L
    private var cooldownEndNs: Long = 0L

    // Unit vector along detected backswing direction
    private var axisX = 0f
    private var axisY = 0f
    private var axisZ = 0f

    // Integrated swing-axis velocity (m/s)
    private var velocity = 0f
    private var peakBackswingVelocity = 0f
    private var peakForwardVelocity = 0f

    fun reset() {
        state = DetectorState.IDLE
        lastTimestampNs = 0L
        stillStartNs = 0L
        backswingStartNs = 0L
        transitionNs = 0L
        cooldownEndNs = 0L
        axisX = 0f
        axisY = 0f
        axisZ = 0f
        velocity = 0f
        peakBackswingVelocity = 0f
        peakForwardVelocity = 0f
    }

    /**
     * Feeds a linear acceleration sample (ax, ay, az in m/s^2) at [timestampNs].
     * Returns a [StrokeMeasurement] on the exact sample where impact is detected, or null otherwise.
     */
    fun onSample(ax: Float, ay: Float, az: Float, timestampNs: Long): StrokeMeasurement? {
        val dtSec = if (lastTimestampNs > 0L && timestampNs > lastTimestampNs) {
            ((timestampNs - lastTimestampNs) / 1_000_000_000.0f).coerceAtMost(0.1f)
        } else {
            0f
        }
        lastTimestampNs = timestampNs

        val magnitude = sqrt(ax * ax + ay * ay + az * az)

        when (state) {
            DetectorState.COOLDOWN -> {
                if (timestampNs >= cooldownEndNs) {
                    state = DetectorState.IDLE
                    stillStartNs = 0L
                }
            }

            DetectorState.IDLE -> {
                if (magnitude <= stillThreshold) {
                    if (stillStartNs == 0L) {
                        stillStartNs = timestampNs
                    } else if (timestampNs - stillStartNs >= stillDurationNs) {
                        state = DetectorState.ARMED
                    }
                } else {
                    stillStartNs = 0L
                }
            }

            DetectorState.ARMED -> {
                if (magnitude >= startThreshold) {
                    // Lock onto initial backswing direction
                    axisX = ax / magnitude
                    axisY = ay / magnitude
                    axisZ = az / magnitude
                    backswingStartNs = timestampNs
                    velocity = magnitude * dtSec
                    peakBackswingVelocity = velocity
                    peakForwardVelocity = 0f
                    state = DetectorState.BACKSWING
                }
            }

            DetectorState.BACKSWING -> {
                val elapsed = timestampNs - backswingStartNs
                if (elapsed > maxBackswingNs) {
                    state = DetectorState.IDLE
                    stillStartNs = 0L
                    return null
                }

                val aParallel = ax * axisX + ay * axisY + az * axisZ
                velocity = velocity * 0.995f + aParallel * dtSec
                if (velocity > peakBackswingVelocity) {
                    peakBackswingVelocity = velocity
                }

                // Velocity zero-crossing from positive to <= 0 marks top of backswing
                if (elapsed >= minBackswingNs &&
                    peakBackswingVelocity >= minBackswingVelocity &&
                    velocity <= 0f
                ) {
                    transitionNs = timestampNs
                    peakForwardVelocity = velocity
                    state = DetectorState.THROUGH_SWING
                }
            }

            DetectorState.THROUGH_SWING -> {
                val elapsedThrough = timestampNs - transitionNs
                if (elapsedThrough > maxThroughNs) {
                    state = DetectorState.IDLE
                    stillStartNs = 0L
                    return null
                }

                val aParallel = ax * axisX + ay * axisY + az * axisZ
                velocity = velocity * 0.995f + aParallel * dtSec
                if (velocity < peakForwardVelocity) {
                    peakForwardVelocity = velocity
                }

                // Peak forward velocity reached & deceleration begins -> impact
                if (elapsedThrough >= minThroughNs &&
                    peakForwardVelocity <= minForwardVelocity &&
                    aParallel >= impactDecelThreshold
                ) {
                    val backswingMs = (transitionNs - backswingStartNs) / 1_000_000L
                    val throughMs = (timestampNs - transitionNs) / 1_000_000L
                    state = DetectorState.COOLDOWN
                    cooldownEndNs = timestampNs + cooldownNs

                    if (backswingMs > 0L && throughMs > 0L) {
                        val ratio = backswingMs.toDouble() / throughMs.toDouble()
                        if (ratio in 0.8..5.0) {
                            val bpm = (60_000.0 / backswingMs).roundToInt()
                            return StrokeMeasurement(
                                backswingMs = backswingMs,
                                throughMs = throughMs,
                                measuredRatio = ratio,
                                measuredBpm = bpm
                            )
                        }
                    }
                }
            }
        }

        return null
    }
}
