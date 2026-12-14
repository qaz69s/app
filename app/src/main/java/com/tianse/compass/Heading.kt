package com.tianse.compass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.sqrt

/** 磁北方位角（平滑）与倾斜 */
class Heading(ctx: Context) : SensorEventListener {
    private val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rot = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val mag = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    val available = mag != null
    val disturbed get() = strength < 22f || strength > 70f

    var azimuth by mutableFloatStateOf(0f)
        private set
    var gx by mutableFloatStateOf(0f)
        private set // 右侧抬起为正
    var gy by mutableFloatStateOf(0f)
        private set // 顶部抬起为正
    var strength by mutableFloatStateOf(45f) // 磁场强度 μT，正常约 25~65
        private set
    var accuracy by mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH)
        private set

    private val r = FloatArray(9)
    private val o = FloatArray(3)
    private var g: FloatArray? = null
    private var m: FloatArray? = null
    private var s = Float.NaN

    fun start() {
        if (rot != null) sm.registerListener(this, rot, SensorManager.SENSOR_DELAY_GAME)
        else acc?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        mag?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() = sm.unregisterListener(this)

    override fun onSensorChanged(e: SensorEvent) {
        when (e.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(r, e.values); update()
            }
            Sensor.TYPE_ACCELEROMETER -> { g = e.values.clone(); fuse() }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                val v = e.values
                strength += (sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]) - strength) * .1f
                if (rot == null) { m = v.clone(); fuse() }
            }
        }
    }

    private fun fuse() {
        val a = g ?: return
        val b = m ?: return
        if (SensorManager.getRotationMatrix(r, null, a, b)) update()
    }

    private fun update() {
        SensorManager.getOrientation(r, o)
        val raw = (Math.toDegrees(o[0].toDouble()).toFloat() + 360f) % 360f
        // 自适应平滑：小抖动强滤波，大幅转动快跟随
        if (s.isNaN()) s = raw
        val d = (raw - s + 540f) % 360f - 180f
        val k = (abs(d) / 40f).coerceIn(.03f, .25f)
        s = (s + d * k + 360f) % 360f
        if (abs((s - azimuth + 540f) % 360f - 180f) > .15f) azimuth = s
        gx += (r[6] - gx) * .15f
        gy += (r[7] - gy) * .15f
    }

    override fun onAccuracyChanged(sensor: Sensor, a: Int) {
        if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD) accuracy = a
    }
}
