package com.mumil23145.angle45

import android.app.Activity
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

/** M1 diagnostic: device orientation only, not camera-ray elevation. */
class MainActivity : Activity(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var rotationVector: Sensor? = null
    private lateinit var statusText: TextView
    private lateinit var pitchText: TextView
    private lateinit var rollText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        rotationVector = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
        }
        root.addView(TextView(this).apply {
            text = "Angle45"
            textSize = 32f
            gravity = Gravity.CENTER
        })
        statusText = TextView(this).apply { textSize = 16f; gravity = Gravity.CENTER }
        pitchText = valueText("Pitch: --°")
        rollText = valueText("Roll: --°")
        root.addView(statusText)
        root.addView(pitchText)
        root.addView(rollText)
        root.addView(TextView(this).apply {
            text = "Sensor diagnostic only. Camera line-of-sight elevation will be added after calibration."
            textSize = 14f
            gravity = Gravity.CENTER
        })
        setContentView(root)

        statusText.text = if (rotationVector == null) {
            "Rotation-vector sensor unavailable"
        } else {
            "Waiting for sensor readings…"
        }
    }

    private fun valueText(initial: String) = TextView(this).apply {
        text = initial
        textSize = 26f
        gravity = Gravity.CENTER
        setPadding(0, 20, 0, 20)
    }

    override fun onResume() {
        super.onResume()
        rotationVector?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onPause() {
        sensorManager.unregisterListener(this)
        super.onPause()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
        val matrix = FloatArray(9)
        val orientation = FloatArray(3)
        SensorManager.getRotationMatrixFromVector(matrix, event.values)
        SensorManager.getOrientation(matrix, orientation)
        val pitch = Math.toDegrees(orientation[1].toDouble())
        val roll = Math.toDegrees(orientation[2].toDouble())
        pitchText.text = String.format(Locale.US, "Pitch: %.1f°", pitch)
        rollText.text = String.format(Locale.US, "Roll: %.1f°", roll)
        statusText.text = "Live sensor readings"
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        if (!::statusText.isInitialized) return
        statusText.text = when (accuracy) {
            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "High sensor accuracy"
            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "Medium sensor accuracy"
            SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "Low sensor accuracy"
            else -> "Sensor accuracy unavailable"
        }
    }
}
