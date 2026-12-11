package com.example.putttempo.wind

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tilt-compensated Wear OS compass heading tracker.
 * Prefers [Sensor.TYPE_ROTATION_VECTOR] and falls back to Accelerometer + Magnetometer.
 * Applies circular low-pass smoothing so the wind arrow stays steady across 0°/360°.
 */
class CompassTracker(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val lastAccel = FloatArray(3)
    private val lastMag = FloatArray(3)
    private var hasAccel = false
    private var hasMag = false

    private var smoothedSin = 0.0
    private var smoothedCos = 1.0
    private var hasSmoothed = false

    private var listener: ((Float) -> Unit)? = null
    private var running = false

    val isAvailable: Boolean
        get() = rotationSensor != null || (accelSensor != null && magSensor != null)

    fun start(onHeadingChanged: (Float) -> Unit) {
        listener = onHeadingChanged
        if (running || !isAvailable) return

        hasSmoothed = false
        hasAccel = false
        hasMag = false

        if (rotationSensor != null) {
            sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            accelSensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
            magSensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        }
        running = true
    }

    fun stop() {
        if (running) {
            sensorManager.unregisterListener(this)
            running = false
        }
        listener = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        val rawAzimuthDeg: Double? = when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                Math.toDegrees(orientationAngles[0].toDouble())
            }
            Sensor.TYPE_ACCELEROMETER -> {
                System.arraycopy(event.values, 0, lastAccel, 0, 3)
                hasAccel = true
                computeFallbackAzimuth()
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                System.arraycopy(event.values, 0, lastMag, 0, 3)
                hasMag = true
                computeFallbackAzimuth()
            }
            else -> null
        }

        if (rawAzimuthDeg != null) {
            val normalizedRad = Math.toRadians(WindCalculator.normalizeBearing(rawAzimuthDeg))
            val s = sin(normalizedRad)
            val c = cos(normalizedRad)

            if (!hasSmoothed) {
                smoothedSin = s
                smoothedCos = c
                hasSmoothed = true
            } else {
                smoothedSin = SMOOTHING_ALPHA * s + (1.0 - SMOOTHING_ALPHA) * smoothedSin
                smoothedCos = SMOOTHING_ALPHA * c + (1.0 - SMOOTHING_ALPHA) * smoothedCos
            }

            val smoothedDeg = WindCalculator.normalizeBearing(
                Math.toDegrees(atan2(smoothedSin, smoothedCos))
            ).toFloat()
            listener?.invoke(smoothedDeg)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun computeFallbackAzimuth(): Double? {
        if (!hasAccel || !hasMag) return null
        val ok = SensorManager.getRotationMatrix(rotationMatrix, null, lastAccel, lastMag)
        if (!ok) return null
        SensorManager.getOrientation(rotationMatrix, orientationAngles)
        return Math.toDegrees(orientationAngles[0].toDouble())
    }

    companion object {
        private const val SMOOTHING_ALPHA = 0.22
    }
}
