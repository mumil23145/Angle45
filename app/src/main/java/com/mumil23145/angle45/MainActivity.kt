package com.mumil23145.angle45

import android.Manifest
import androidx.activity.ComponentActivity
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Gravity inclinometer. The phone is held upright with its screen facing the user.
 * The displayed plumb line is the gravity vector projected onto the phone's
 * vertical/forward plane (device Y/Z axes).
 */
class MainActivity : ComponentActivity(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var gravitySensor: Sensor? = null
    private var accelerometer: Sensor? = null
    private var stepDetector: Sensor? = null
    private var stepCount = 0
    private var strideLengthMeters = 0.75
    private var measuringDistance = false
    private lateinit var stepsText: TextView
    private lateinit var distanceText: TextView
    private lateinit var gauge: PlumbGaugeView
    private lateinit var angleText: TextView
    private lateinit var stateText: TextView
    private var gravityY = SensorManager.GRAVITY_EARTH
    private var gravityZ = 0f
    private var filtered = false
    private var alarmActive = false
    private var tone: ToneGenerator? = null
    private var vibrator: Vibrator? = null
    private val activityPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startStepMeasurement() else stateText.text = "يلزم إذن النشاط لاستخدام عداد الخطوات"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        gravitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        stepDetector = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        // Alert services are initialized defensively; sensor updates must never crash the activity.
        tone = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70) }.getOrNull()
        vibrator = runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                (getSystemService(VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()

        window.statusBarColor = Color.rgb(12, 18, 28)
        window.navigationBarColor = Color.rgb(12, 18, 28)
        window.decorView.systemUiVisibility = 0

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(22, 24, 22, 20)
            setBackgroundColor(Color.rgb(12, 18, 28))
        }
        root.addView(TextView(this).apply {
            text = "ANGLE45"
            textSize = 18f
            letterSpacing = 0.18f
            setTextColor(Color.rgb(180, 200, 220))
            gravity = Gravity.CENTER
        })
        angleText = TextView(this).apply {
            text = "0.0°"
            textSize = 54f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 0)
        }
        root.addView(angleText)
        stateText = TextView(this).apply {
            text = "ميل الهاتف إلى الأمام"
            textSize = 16f
            setTextColor(Color.rgb(180, 200, 220))
            gravity = Gravity.CENTER
        }
        root.addView(stateText)
        gauge = PlumbGaugeView()
        root.addView(gauge, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(TextView(this).apply {
            text = "أمسك الهاتف عمودياً والشاشة باتجاهك، ثم أمل الحافة العلوية إلى الأمام حتى تصل الكرة إلى 45°."
            textSize = 14f
            setTextColor(Color.rgb(205, 215, 225))
            gravity = Gravity.CENTER
            setPadding(4, 12, 4, 10)
        })
        root.addView(TextView(this).apply {
            text = "الهدف: 45°"
            textSize = 18f
            setTextColor(Color.rgb(80, 220, 160))
            gravity = Gravity.CENTER
        })
        stepsText = TextView(this).apply {
            text = "الخطوات: 0"
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 2)
        }
        distanceText = TextView(this).apply {
            text = "المسافة: 0.00 m"
            textSize = 18f
            setTextColor(Color.rgb(80, 220, 160))
            gravity = Gravity.CENTER
        }
        root.addView(stepsText)
        root.addView(distanceText)
        val strideText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.rgb(180, 200, 220))
            gravity = Gravity.CENTER
        }
        fun refreshStrideText() {
            strideText.text = String.format(Locale.US, "طول الخطوة: %.2f m", strideLengthMeters)
        }
        refreshStrideText()
        root.addView(strideText)
        val strideButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        strideButtons.addView(Button(this).apply {
            text = "− 5 cm"
            setOnClickListener {
                strideLengthMeters = (strideLengthMeters - 0.05).coerceAtLeast(0.30)
                refreshStrideText()
                updateDistanceDisplay()
            }
        })
        strideButtons.addView(Button(this).apply {
            text = "+ 5 cm"
            setOnClickListener {
                strideLengthMeters = (strideLengthMeters + 0.05).coerceAtMost(1.20)
                refreshStrideText()
                updateDistanceDisplay()
            }
        })
        root.addView(strideButtons)
        root.addView(Button(this).apply {
            text = "ابدأ قياس المسافة / تصفير الخطوات"
            setOnClickListener {
                if (android.os.Build.VERSION.SDK_INT >= 29 &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
                    activityPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                } else startStepMeasurement()
            }
        })
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        val sensor = gravitySensor ?: accelerometer
        sensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        if (measuringDistance && stepDetector != null && hasActivityPermission()) {
            sensorManager.registerListener(this, stepDetector, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    override fun onPause() {
        sensorManager.unregisterListener(this)
        super.onPause()
    }

    override fun onDestroy() {
        tone?.release()
        tone = null
        super.onDestroy()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_STEP_DETECTOR) {
            if (measuringDistance) {
                stepCount += 1
                updateDistanceDisplay()
            }
            return
        }
        if (event.sensor.type != Sensor.TYPE_GRAVITY &&
            event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        val y = event.values[1]
        val z = event.values[2]
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            // Low-pass filter removes most hand movement and linear acceleration.
            if (!filtered) {
                gravityY = y
                gravityZ = z
                filtered = true
            } else {
                gravityY = 0.88f * gravityY + 0.12f * y
                gravityZ = 0.88f * gravityZ + 0.12f * z
            }
        } else {
            gravityY = y
            gravityZ = z
        }

        // In portrait with the screen facing the user, upright is |gravityY| ~= g.
        // Tilting the top edge forward produces negative gravityZ on the device axis.
        // Keep the sign so a backward tilt cannot be mistaken for the requested forward tilt.
        val signedAngle = Math.toDegrees(
            atan2(gravityZ.toDouble(), kotlin.math.abs(gravityY).toDouble())
        ).coerceIn(-90.0, 90.0)
        val forwardAngle = signedAngle.coerceAtLeast(0.0)
        angleText.text = String.format(Locale.US, "%.1f°", kotlin.math.abs(signedAngle))
        gauge.setAngle(signedAngle.toFloat())
        stateText.text = when {
            signedAngle >= 44.5 -> "وصلت إلى 45°"
            signedAngle < -1.0 -> "الهاتف مائل إلى الخلف — أمله إلى الأمام"
            else -> "ميل الهاتف إلى الأمام"
        }

        val inTarget = forwardAngle >= 44.5
        if (inTarget && !alarmActive) {
            alarmActive = true
            runCatching { tone?.startTone(ToneGenerator.TONE_PROP_ACK, 350) }
            runCatching {
                vibrator?.let {
                    if (android.os.Build.VERSION.SDK_INT >= 26) {
                        it.vibrate(VibrationEffect.createOneShot(220, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        it.vibrate(220)
                    }
                }
            }
        } else if (forwardAngle < 42.0) {
            alarmActive = false
        }
    }

    private fun hasActivityPermission(): Boolean =
        android.os.Build.VERSION.SDK_INT < 29 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    private fun startStepMeasurement() {
        stepCount = 0
        measuringDistance = true
        updateDistanceDisplay()
        if (stepDetector != null) {
            sensorManager.registerListener(this, stepDetector, SensorManager.SENSOR_DELAY_NORMAL)
            stateText.text = "عداد الخطوات يعمل — امشِ إلى قاعدة المبنى"
        } else {
            stateText.text = "مستشعر عداد الخطوات غير متوفر في هذا الهاتف"
        }
    }

    private fun updateDistanceDisplay() {
        if (!::stepsText.isInitialized) return
        val distance = stepCount * strideLengthMeters
        stepsText.text = "الخطوات: $stepCount"
        distanceText.text = String.format(Locale.US, "المسافة: %.2f m", distance)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private inner class PlumbGaugeView : View(this@MainActivity) {
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = 3f
            style = Paint.Style.STROKE
        }
        private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(155, 175, 195)
            strokeWidth = 2f
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 215, 225)
            textSize = 28f
            textAlign = Paint.Align.CENTER
        }
        private val stringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(70, 220, 165)
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        private val ballPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(245, 75, 85)
            style = Paint.Style.FILL
        }
        private val pivotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        private var angle = 0f

        fun setAngle(value: Float) {
            angle = value
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val pivotY = height * 0.30f
            val radius = (width * 0.40f).coerceAtMost(height * 0.48f)
            val arc = android.graphics.RectF(cx - radius, pivotY, cx + radius, pivotY + radius * 2f)
            canvas.drawArc(arc, 180f, 180f, false, linePaint)

            // Semicircular scale: 0° at bottom centre, 90° at either end.
            for (degree in 0..90 step 5) {
                val a = Math.toRadians(degree.toDouble())
                for (sign in listOf(-1.0, 1.0)) {
                    val xUnit = sign * sin(a)
                    val yUnit = cos(a)
                    val outerX = cx + (radius * xUnit).toFloat()
                    val outerY = pivotY + (radius * yUnit).toFloat()
                    val innerR = if (degree % 15 == 0) radius - 22f else radius - 12f
                    val innerX = cx + (innerR * xUnit).toFloat()
                    val innerY = pivotY + (innerR * yUnit).toFloat()
                    canvas.drawLine(outerX, outerY, innerX, innerY, tickPaint)
                }
            }
            canvas.drawText("0°", cx, pivotY + radius + 42f, textPaint)
            canvas.drawText("45°", cx + radius * 0.76f, pivotY + radius * 0.76f + 48f, textPaint)
            canvas.drawText("90°", cx + radius + 12f, pivotY + 12f, textPaint)
            canvas.drawText("45°", cx - radius * 0.76f, pivotY + radius * 0.76f + 48f, textPaint)

            val a = Math.toRadians(angle.toDouble())
            val ballX = cx + (radius * 0.84f * sin(a)).toFloat()
            val ballY = pivotY + (radius * 0.84f * cos(a)).toFloat()
            canvas.drawLine(cx, pivotY, ballX, ballY, stringPaint)
            canvas.drawCircle(cx, pivotY, 9f, pivotPaint)
            canvas.drawCircle(ballX, ballY, 19f, ballPaint)
            canvas.drawCircle(ballX - 5f, ballY - 6f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88FFFFFF.toInt() })
        }
    }
}
