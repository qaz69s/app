package com.tianse.weather.data

import kotlin.math.*

/** 太阳高度、天空颜色、黄金/蓝调时刻、火烧云指数——全部本机推算。 */
object Sky {
    private const val DEG = PI / 180

    /** 某一时刻 (epoch ms) 在 (lat, lon) 的太阳高度角（度）。 */
    fun solarElevation(ms: Long, lat: Double, lon: Double): Double {
        val f = ms / 864e5 + 2440587.5 - 2451545
        val d = (357.529 + 0.98560028 * f) * DEG
        val y = (280.459 + 0.98564736 * f + 1.915 * sin(d) + 0.02 * sin(2 * d)) * DEG
        val g = (23.439 - 36e-8 * f) * DEG
        val c = asin(sin(g) * sin(y))
        val e = atan2(cos(g) * sin(y), cos(y)) / DEG
        val n = (((((18.697374558 + 24.06570982441908 * f) % 24) * 15 + lon - e) % 360 + 360) % 360) * DEG
        val p = lat * DEG
        return asin(sin(p) * sin(c) + cos(p) * cos(c) * cos(n)) / DEG
    }

    fun lightPhase(alt: Double) = when {
        alt < -6 -> "night"; alt < -4 -> "blue"; alt < 6 -> "golden"; else -> "day"
    }

    val PHASE_LABELS = mapOf("night" to "夜", "blue" to "蓝调时刻", "golden" to "黄金时刻", "day" to "白天")

    fun hexToRgb(h: String): IntArray = intArrayOf(
        h.substring(1, 3).toInt(16), h.substring(3, 5).toInt(16), h.substring(5, 7).toInt(16),
    )

    fun rgbToHex(c: DoubleArray): String = "#" + c.joinToString("") {
        Integer.toHexString(Math.round(it.coerceIn(0.0, 255.0)).toInt()).padStart(2, '0')
    }

    fun mix(a: String, b: String, t: Double): String {
        val f = hexToRgb(a); val d = hexToRgb(b)
        return rgbToHex(DoubleArray(3) { f[it] + (d[it] - f[it]) * t })
    }

    private val STOPS = listOf(
        -18.0 to "#0a0f24", -10.0 to "#141c42", -6.0 to "#23306a", -4.0 to "#3c4f94", -1.5 to "#b0718a",
        1.0 to "#ea8a5b", 4.0 to "#f2b36c", 8.0 to "#a9cdea", 20.0 to "#76b6ea", 50.0 to "#5aa4e4",
    )

    fun skyColor(alt: Double): String {
        if (alt <= STOPS[0].first) return STOPS[0].second
        for (u in 1 until STOPS.size) {
            if (alt <= STOPS[u].first) {
                val (a, f) = STOPS[u - 1]; val (d, h) = STOPS[u]
                return mix(f, h, (alt - a) / (d - a))
            }
        }
        return STOPS.last().second
    }

    fun skyColorWithClouds(alt: Double, cloud: Double, wet: Boolean): String {
        var f = skyColor(alt)
        val d = if (alt > 0) "#9aa4ae" else "#2a3040"
        f = mix(f, d, min(cloud, 100.0) / 100 * 0.65)
        if (wet) f = mix(f, "#2b3440", 0.35)
        return f
    }

    data class GoldenBlue(val blueAm: String?, val goldenAm: String?, val goldenPm: String?, val bluePm: String?)

    /** date "YYYY-MM-DD"（当地）、utcOffset 秒。 */
    fun goldenBlueHours(date: String, utcOffsetSec: Int, lat: Double, lon: Double): GoldenBlue {
        val parts = date.split("-").map { it.toInt() }
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.clear(); cal.set(parts[0], parts[1] - 1, parts[2])
        val g = cal.timeInMillis - utcOffsetSec * 1000L
        fun c(z: Int) = String.format(java.util.Locale.US, "%02d:%02d", z / 60, z % 60)
        data class Ev(val min: Int, val th: Int, val up: Boolean)
        val ev = ArrayList<Ev>()
        var prev = solarElevation(g, lat, lon)
        var z = 2
        while (z <= 1440) {
            val cur = solarElevation(g + z * 60000L, lat, lon)
            for (k in intArrayOf(-6, -4, 6)) {
                if (prev < k && cur >= k) ev.add(Ev(z, k, true))
                if (prev >= k && cur < k) ev.add(Ev(z, k, false))
            }
            prev = cur
            z += 2
        }
        fun n(th: Int, up: Boolean) = ev.firstOrNull { it.th == th && it.up == up }?.min
        fun p(a: Int?, b: Int?) = if (a != null && b != null) "${c(a)}–${c(b)}" else null
        return GoldenBlue(
            blueAm = p(n(-6, true), n(-4, true)),
            goldenAm = p(n(-4, true), n(6, true)),
            goldenPm = p(n(6, false), n(-4, false)),
            bluePm = p(n(-4, false), n(-6, false)),
        )
    }

    fun sunsetGlowScore(low: Double, mid: Double, high: Double, pop: Double, vis: Double): Int {
        val h = max(mid, high * 0.9)
        var y = if (h < 15) h * 1.6 else if (h <= 75) 55 + (h - 15) * 0.6 else max(0.0, 91 - (h - 75) * 2.4)
        y -= max(0.0, low - 20) * 0.9
        y -= max(0.0, pop - 20) * 0.8
        if (vis < 8000) y -= (8000 - vis) / 200
        return jsRound(max(0.0, min(100.0, y)))
    }

    fun glowLabel(s: Int) = when {
        s >= 70 -> "大概率火烧云"; s >= 45 -> "有机会"; s >= 25 -> "可能有一点"; else -> "不太可能"
    }
}
