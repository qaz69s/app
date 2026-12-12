package com.tianse.weather.data

import java.util.Calendar
import java.util.TimeZone

/** 与 JS Math.round 一致：.5 向正无穷取整。 */
fun jsRound(x: Double): Int = Math.round(x).toInt()

/** "2024-01-01T08:30" -> "08:30" */
fun hhmm(iso: String): String = if (iso.length >= 16) iso.substring(11, 16) else iso

fun hourOf(iso: String): Int = iso.substring(11, 13).toIntOrNull() ?: 0

private val WIND_THRESHOLDS = intArrayOf(1, 6, 12, 20, 29, 39, 50, 62, 75, 89, 103, 118)

/** km/h -> 蒲福风级 */
fun windScale(kmh: Double): Int {
    var a = 0
    while (a < WIND_THRESHOLDS.size && kmh >= WIND_THRESHOLDS[a]) a++
    return a
}

val WIND_DIRS = listOf("北风", "东北风", "东风", "东南风", "南风", "西南风", "西风", "西北风")

fun windDir(deg: Double): String {
    val d = ((deg % 360) + 360) % 360
    return WIND_DIRS[Math.round(d / 45).toInt() % 8]
}

fun isRainCode(c: Int) = (c in 51..67) || (c in 80..82) || c >= 95
fun isSnowCode(c: Int) = (c in 71..77) || c == 85 || c == 86
fun isFogCode(c: Int) = c == 45 || c == 48

private val WMO_TEXT = mapOf(
    0 to "晴", 1 to "晴间多云", 2 to "多云", 3 to "阴", 45 to "雾", 48 to "冻雾",
    51 to "毛毛雨", 53 to "毛毛雨", 55 to "毛毛雨", 56 to "冻毛毛雨", 57 to "冻毛毛雨",
    61 to "小雨", 63 to "中雨", 65 to "大雨", 66 to "冻雨", 67 to "冻雨",
    71 to "小雪", 73 to "中雪", 75 to "大雪", 77 to "雪粒",
    80 to "阵雨", 81 to "阵雨", 82 to "强阵雨", 85 to "阵雪", 86 to "强阵雪",
    95 to "雷阵雨", 96 to "雷阵雨伴冰雹", 99 to "强雷阵雨伴冰雹",
)

fun wmoText(c: Int): String = WMO_TEXT[c] ?: "多云"

/** 图标名：sun / moon / cloud-sun / cloud / rain / drizzle / snow / haze / wind / sunset */
fun wmoIcon(c: Int, day: Boolean): String = when {
    isSnowCode(c) -> "snow"
    c in 51..57 -> "drizzle"
    isRainCode(c) -> "rain"
    isFogCode(c) -> "haze"
    c == 0 -> if (day) "sun" else "moon"
    c <= 2 -> if (day) "cloud-sun" else "moon"
    else -> "cloud"
}

/** 主题类别：sun / night / rain / snow / haze / wind */
fun themeKind(code: Int, day: Boolean, wind: Double, gust: Double, aqi: Int? = null): String = when {
    isSnowCode(code) -> "snow"
    isRainCode(code) -> "rain"
    isFogCode(code) || (aqi != null && aqi > 150) -> "haze"
    wind >= 39 || gust >= 62 -> "wind"
    day -> "sun"
    else -> "night"
}

fun humidityNote(h: Int) = when {
    h < 40 -> "干燥"; h < 70 -> "舒适"; h < 85 -> "偏潮"; else -> "潮湿"
}

fun uvNote(u: Double) = when {
    u < 3 -> "弱"; u < 6 -> "中等"; u < 8 -> "强"; else -> "很强"
}

fun fmtVisibility(m: Double): String =
    if (m >= 10000) "${jsRound(m / 1000)} km" else String.format(java.util.Locale.US, "%.1f km", m / 1000)

fun visibilityNote(m: Double) = when {
    m < 1000 -> "很低"; m < 5000 -> "偏低"; m < 10000 -> "一般"; else -> "良好"
}

val WEEKDAYS = listOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")

/** "2024-03-05" -> 周X */
fun weekdayOf(date: String): String {
    return try {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(date.substring(0, 4).toInt(), date.substring(5, 7).toInt() - 1, date.substring(8, 10).toInt(), 12, 0)
        WEEKDAYS[cal.get(Calendar.DAY_OF_WEEK) - 1]
    } catch (e: Exception) {
        ""
    }
}

fun fmtClock(ms: Long): String {
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    return String.format(java.util.Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
}

fun fmt1(x: Double): String = String.format(java.util.Locale.US, "%.1f", x)

/** 0.1 精度（Math.round(x*10)/10）的显示，去掉多余的 .0 */
fun oneDecimal(x: Double): String {
    val v = Math.round(x * 10) / 10.0
    return if (v == Math.floor(v)) v.toLong().toString() else v.toString()
}

/** 背景动画类别：在主题类别上细分出 storm（雷暴）和 cloud / cloud-night（多云、阴）。 */
fun fxKind(kind: String, code: Int, day: Boolean): String = when {
    kind == "rain" && code >= 95 -> "storm"
    (kind == "sun" || kind == "night") && code == 3 -> if (day) "cloud" else "cloud-night"
    (kind == "sun" || kind == "night") && code == 2 -> if (day) "cloud-sun" else "cloud-night"
    else -> kind
}
