package com.tuapp.pasosapp

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import kotlin.math.sqrt

class StepDetector(
    private val onStep: () -> Unit,
    private val threshold: Float = 1.2f
) : SensorEventListener {

    private var gravityEstimate = SensorManagerConst.GRAVITY_EARTH
    private var lastStepTime = 0L

    private val minStepIntervalMs = 300L

    private var isAboveThreshold = false

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val magnitude = sqrt(x * x + y * y + z * z)

        val alpha = 0.1f
        gravityEstimate = alpha * magnitude + (1 - alpha) * gravityEstimate
        val delta = magnitude - gravityEstimate

        val now = System.currentTimeMillis()

        if (delta > threshold && !isAboveThreshold) {
            if (now - lastStepTime > minStepIntervalMs) {
                lastStepTime = now
                onStep()
            }
            isAboveThreshold = true
        } else if (delta < threshold * 0.5f) {
            isAboveThreshold = false
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

object SensorManagerConst {
    const val GRAVITY_EARTH = 9.81f
}
