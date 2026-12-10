package com.example.putttempo.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/**
 * Wraps the Wear OS accelerometer / linear-acceleration sensor and feeds samples
 * into [StrokeAnalyzer] to report real-time putting stroke tempo & ratio.
 */
class StrokeDetector(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val linearAccelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val rawAccelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val analyzer = StrokeAnalyzer()
    private val gravity = FloatArray(3)
    private var gravityInitialized = false
    private var usingRawAccel = false
    private var isListening = false

    private var onStateChanged: ((DetectorState) -> Unit)? = null
    private var onStrokeDetected: ((StrokeMeasurement) -> Unit)? = null

    val isAvailable: Boolean
        get() = linearAccelSensor != null || rawAccelSensor != null

    fun start(
        onStateChanged: (DetectorState) -> Unit,
        onStrokeDetected: (StrokeMeasurement) -> Unit
    ) {
        if (isListening) return
        val sensor = linearAccelSensor ?: rawAccelSensor ?: return
        usingRawAccel = (sensor.type == Sensor.TYPE_ACCELEROMETER)
        gravityInitialized = false
        analyzer.reset()

        this.onStateChanged = onStateChanged
        this.onStrokeDetected = onStrokeDetected
        isListening = sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
        onStateChanged(analyzer.state)
    }

    fun stop() {
        if (!isListening) return
        sensorManager.unregisterListener(this)
        isListening = false
        analyzer.reset()
        onStateChanged?.invoke(DetectorState.IDLE)
        onStateChanged = null
        onStrokeDetected = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        val ax: Float
        val ay: Float
        val az: Float

        if (usingRawAccel) {
            // Simple low-pass filter to isolate and remove gravity
            val alpha = 0.8f
            if (!gravityInitialized) {
                gravity[0] = event.values[0]
                gravity[1] = event.values[1]
                gravity[2] = event.values[2]
                gravityInitialized = true
            } else {
                gravity[0] = alpha * gravity[0] + (1f - alpha) * event.values[0]
                gravity[1] = alpha * gravity[1] + (1f - alpha) * event.values[1]
                gravity[2] = alpha * gravity[2] + (1f - alpha) * event.values[2]
            }
            ax = event.values[0] - gravity[0]
            ay = event.values[1] - gravity[1]
            az = event.values[2] - gravity[2]
        } else {
            ax = event.values[0]
            ay = event.values[1]
            az = event.values[2]
        }

        val previousState = analyzer.state
        val measurement = analyzer.onSample(ax, ay, az, event.timestamp)
        if (analyzer.state != previousState) {
            onStateChanged?.invoke(analyzer.state)
        }
        if (measurement != null) {
            onStrokeDetected?.invoke(measurement)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
