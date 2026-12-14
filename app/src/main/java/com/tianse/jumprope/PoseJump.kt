package com.tianse.jumprope

import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseLandmark
import kotlin.math.abs
import kotlin.math.max

/**
 * 摄像头计数：取肩髋中点高度，以躯干长度归一化（远近无关），
 * 慢基线 + 自适应滞回阈值，一起一落计一次。
 */
class PoseJump {
    var visible = false
        private set
    private var s = Float.NaN
    private var base = Float.NaN
    private var up = false
    private var peak = 0f
    private var amp = 0f
    private var last = 0L

    fun reset() {
        s = Float.NaN; base = Float.NaN; up = false; peak = 0f; amp = 0f; last = 0L
    }

    /** 返回 true 表示完成一次跳跃 */
    fun feed(pose: Pose, tMs: Long): Boolean {
        val pts = listOf(
            PoseLandmark.LEFT_SHOULDER, PoseLandmark.RIGHT_SHOULDER,
            PoseLandmark.LEFT_HIP, PoseLandmark.RIGHT_HIP,
        ).map { pose.getPoseLandmark(it) }
        if (pts.any { it == null || it.inFrameLikelihood < 0.5f }) {
            visible = false; return false
        }
        visible = true
        val sy = (pts[0]!!.position.y + pts[1]!!.position.y) / 2
        val hy = (pts[2]!!.position.y + pts[3]!!.position.y) / 2
        val torso = max(abs(hy - sy), 1f)
        val y = (sy + hy) / 2 / torso

        if (s.isNaN()) { s = y; base = y; return false }
        s += (y - s) * 0.6f
        base += (s - base) * 0.02f
        val d = base - s                       // 向上为正
        val thr = max(0.025f, amp * 0.35f)

        if (!up) {
            if (d > thr) { up = true; peak = d }
        } else {
            if (d > peak) peak = d
            if (d < thr * 0.3f) {
                up = false
                if (tMs - last > JumpSensor.MIN_GAP_MS) {
                    last = tMs
                    amp = if (amp == 0f) peak else amp * 0.8f + peak * 0.2f
                    return true
                }
            }
        }
        return false
    }
}
