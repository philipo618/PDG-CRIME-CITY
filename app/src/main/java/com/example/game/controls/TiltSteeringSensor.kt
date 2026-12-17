package com.example.game.controls

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs

/**
 * Landscape accelerometer tilt-steering listener with deadzone, smoothing, and lifecycle cleanup.
 */
class TiltSteeringSensor(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    @Volatile
    var steerValue: Float = 0f
        private set

    val isAvailable: Boolean
        get() = accelerometer != null

    private var registered = false

    fun start() {
        if (registered || accelerometer == null) return
        sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        registered = true
    }

    fun stop() {
        if (!registered) return
        sensorManager?.unregisterListener(this)
        registered = false
        steerValue = 0f
    }

    override fun onSensorChanged(event: SensorEvent) {
        // In landscape orientation, event.values[1] tilts left (-) / right (+)
        val rawTilt = event.values.getOrNull(1) ?: return
        val deadzone = 0.65f
        val adjusted = when {
            abs(rawTilt) < deadzone -> 0f
            rawTilt > 0f -> ((rawTilt - deadzone) / 4.2f).coerceIn(0f, 1f)
            else -> ((rawTilt + deadzone) / 4.2f).coerceIn(-1f, 0f)
        }
        steerValue = steerValue * 0.65f + adjusted * 0.35f
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
