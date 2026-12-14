package com.tianse.jumprope

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.max
import kotlin.math.sqrt

/**
 * 跳绳计数：落地冲击峰值检测
 * - 重力慢跟踪 + 平滑，取动态加速度
 * - 自适应阈值：随近期峰值高度调整，抗手持/口袋差异
 * - 节奏门限：峰间隔需 > 0.55×平均间隔，滤掉落地二次弹跳
 * - 峰顶确认：越过阈值后取到最高点才计数
 */
class JumpSensor(ctx: Context, private val onJump: () -> Unit) : SensorEventListener {
    private val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val acc: Sensor? = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    val available get() = acc != null

    /** 基础阈值 m/s²，越小越灵敏 */
    var threshold = 5f

    private var g = SensorManager.GRAVITY_EARTH
    private var s = 0f
    private var peakAvg = 0f
    private var ivl = 0f
    private var last = 0L
    private var inPeak = false
    private var peak = 0f
    private var peakT = 0L
    private var on = false

    fun start() {
        if (on || acc == null) return
        on = true
        g = SensorManager.GRAVITY_EARTH; s = 0f; peakAvg = 0f; ivl = 0f
        last = 0L; inPeak = false
        sm.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME)
    }

    fun stop() {
        if (!on) return
        on = false
        sm.unregisterListener(this)
    }

    private fun thr() = max(threshold, peakAvg * 0.45f)

    override fun onSensorChanged(e: SensorEvent) {
        val x = e.values[0]; val y = e.values[1]; val z = e.values[2]
        val m = sqrt(x * x + y * y + z * z)
        g += (m - g) * 0.02f
        s += (m - g - s) * 0.5f
        val t = e.timestamp / 1_000_000

        if (!inPeak) {
            if (s > thr()) { inPeak = true; peak = s; peakT = t }
            return
        }
        if (s > peak) { peak = s; peakT = t; return }
        if (s > thr() * 0.3f) return           // 仍在峰内

        // 峰结束，判定
        inPeak = false
        val gap = peakT - last
        if (last != 0L && gap > BREAK_MS) ivl = 0f            // 中断后重新学节奏
        val minGap = if (ivl > 0f) max(MIN_GAP_MS.toFloat(), ivl * 0.55f) else MIN_GAP_MS.toFloat()
        if (last != 0L && gap < minGap) return                  // 二次弹跳
        if (last != 0L && gap <= BREAK_MS) ivl = if (ivl == 0f) gap.toFloat() else ivl * 0.8f + gap * 0.2f
        peakAvg = if (peakAvg == 0f) peak else peakAvg * 0.85f + peak * 0.15f
        last = peakT
        onJump()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    companion object {
        const val MIN_GAP_MS = 200L   // 最快 5 次/秒
        const val BREAK_MS = 1500L    // 超过视为中断
    }
}
