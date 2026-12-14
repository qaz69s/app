package com.tianse.jumprope

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Phase { Idle, Ready, Running, Paused, Done }

class Counter {
    var phase by mutableStateOf(Phase.Idle)
    var count by mutableIntStateOf(0)
    var elapsedMs by mutableLongStateOf(0L)
    var ready by mutableIntStateOf(3)

    private var base = 0L
    private var t0 = 0L
    /** 每次计数时的用时(ms) */
    val hits = ArrayList<Long>()

    fun resume() { t0 = SystemClock.elapsedRealtime(); base = elapsedMs }
    fun tick() { if (phase == Phase.Running) elapsedMs = base + SystemClock.elapsedRealtime() - t0 }

    fun jump() {
        if (phase != Phase.Running) return
        tick(); count++; hits.add(elapsedMs)
    }

    fun undo() {
        if (count > 0) { count--; if (hits.isNotEmpty()) hits.removeAt(hits.size - 1) }
    }

    fun reset() {
        count = 0; elapsedMs = 0L; base = 0L; hits.clear(); phase = Phase.Idle
    }

    /** 平均速度 次/分 */
    fun pace(): Int = if (elapsedMs < 3000) 0 else (count * 60_000L / elapsedMs).toInt()

    /** 最快 10 秒窗口折算 次/分 */
    fun best(): Int {
        if (hits.size < 5) return pace()
        var j = 0; var m = 0
        for (i in hits.indices) {
            while (hits[i] - hits[j] > 10_000) j++
            m = maxOf(m, i - j + 1)
        }
        return if (elapsedMs < 10_000) pace() else m * 6
    }

    /** 中断次数（间隔 > 1.5s） */
    fun breaks(): Int = (1 until hits.size).count { hits[it] - hits[it - 1] > JumpSensor.BREAK_MS }

    /** 当前节奏：近 5 秒 次/分 */
    fun live(): Int {
        val n = hits.count { elapsedMs - it <= 5000 }
        return n * 12
    }
}
