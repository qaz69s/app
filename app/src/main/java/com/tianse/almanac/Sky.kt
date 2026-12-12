package com.tianse.almanac

import androidx.compose.ui.graphics.Color
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** 配色随太阳高度变化：白天晴空、黄昏金色、蓝调时刻、夜晚。与 1.1.3 版算法一致（纬度 32°，经度按时区估算）。 */
data class Palette(
    val bg1: String, val bg2: String, val tx: String, val mu: String, val ac: String, val ln: String,
    val good: String = "#3aa06a", val bad: String = "#d9573f",
) {
    val bg1C get() = hex(bg1)
    val bg2C get() = hex(bg2)
    val txC get() = hex(tx)
    val muC get() = hex(mu)
    val acC get() = hex(ac)
    val lnC get() = hex(ln)
    val goodC get() = hex(good)
    val badC get() = hex(bad)
    /** 文字是深色 → 背景是亮色 */
    val light get() = tx.substring(1, 3).toInt(16) < 128
    val cardC get() = if (light) Color(1f, 1f, 1f, .42f) else Color(1f, 1f, 1f, .08f)
}

fun hex(s: String): Color {
    if (s.startsWith("rgba(")) {
        val p = s.removePrefix("rgba(").removeSuffix(")").split(",").map { it.trim() }
        return Color(p[0].toInt(), p[1].toInt(), p[2].toInt(), (p[3].toFloat() * 255).roundToInt())
    }
    return Color(android.graphics.Color.parseColor(s))
}

object Sky {
    val NIGHT = Palette("#1b2550", "#0f1530", "#eef0f8", "#9aa3c7", "#f6b44a", "rgba(238,240,248,.14)")
    val SUNNY = Palette("#6fb6ee", "#d9ecfa", "#10283f", "#3f5d78", "#c9560f", "rgba(16,40,63,.16)")
    private const val RAD = PI / 180

    /** 太阳高度角（度） */
    fun elevation(ms: Long, lat: Double, lon: Double): Double {
        val d = ms / 864e5 + 2440587.5 - 2451545
        val g = (357.529 + 0.98560028 * d) * RAD
        val q = (280.459 + 0.98564736 * d + 1.915 * sin(g) + 0.02 * sin(2 * g)) * RAD
        val e = (23.439 - 36e-8 * d) * RAD
        val dec = asin(sin(e) * sin(q))
        val ra = atan2(cos(e) * sin(q), cos(q)) / RAD
        val ha = ((((18.697374558 + 24.06570982441908 * d) % 24) * 15 + lon - ra) % 360 + 360) % 360 * RAD
        val la = lat * RAD
        return asin(sin(la) * sin(dec) + cos(la) * cos(dec) * cos(ha)) / RAD
    }

    private fun phase(h: Double) = if (h < -6) "night" else if (h < -4) "blue" else if (h < 6) "golden" else "day"

    private fun rgb(s: String) = intArrayOf(s.substring(1, 3).toInt(16), s.substring(3, 5).toInt(16), s.substring(5, 7).toInt(16))
    private fun toHex(a: List<Double>) = "#" + a.joinToString("") { max(0.0, min(255.0, it)).roundToInt().toString(16).padStart(2, '0') }
    private fun mix(a: String, b: String, t: Double): String { val x = rgb(a); val y = rgb(b); return toHex(x.indices.map { x[it] + (y[it] - x[it]) * t }) }

    private val STOPS = listOf(
        -18.0 to "#0a0f24", -10.0 to "#141c42", -6.0 to "#23306a", -4.0 to "#3c4f94", -1.5 to "#b0718a",
        1.0 to "#ea8a5b", 4.0 to "#f2b36c", 8.0 to "#a9cdea", 20.0 to "#76b6ea", 50.0 to "#5aa4e4",
    )

    private fun skyColor(h: Double): String {
        if (h <= STOPS[0].first) return STOPS[0].second
        for (i in 1 until STOPS.size) if (h <= STOPS[i].first) {
            val (a, ca) = STOPS[i - 1]; val (b, cb) = STOPS[i]
            return mix(ca, cb, (h - a) / (b - a))
        }
        return STOPS.last().second
    }

    /** 当前时区推算的经度（与原版一样：-时区偏移分钟 / 4） */
    fun lonFromTz(now: Long = System.currentTimeMillis()) = TimeZone.getDefault().getOffset(now) / 60000.0 / 4

    fun elevationNow(now: Long = System.currentTimeMillis()) = elevation(now, 32.0, lonFromTz(now))

    fun palette(h: Double): Palette {
        val sun = h > -4
        val base = if (sun) SUNNY else NIGHT
        val ph = phase(h)
        val p = when {
            ph == "golden" && h >= -1 -> base.copy(
                bg1 = skyColor(h), bg2 = mix(skyColor(h), "#fbe3c4", 0.55),
                tx = "#2b1c14", mu = "#6a4a36", ac = "#b8430f", ln = "rgba(43,28,20,.16)",
            )
            ph == "golden" || ph == "blue" -> NIGHT.copy(bg1 = skyColor(h), bg2 = "#141a3a")
            else -> base
        }
        val dark = p.tx.substring(1, 3).toInt(16) < 128
        return p.copy(good = if (dark) "#1f7a45" else "#7fd39a", bad = if (dark) "#c0392b" else "#ff8f7a")
    }
}
