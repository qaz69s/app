package com.tianse.weather.data

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

object Astro {
    data class Moon(val name: String, val age: Double, val illum: Int)

    private const val SYNODIC = 29.530588853
    private val MOON_NAMES = listOf("新月", "蛾眉月", "上弦月", "盈凸月", "满月", "亏凸月", "下弦月", "残月", "新月")

    fun moonPhase(ms: Long): Moon {
        val ref = 947182440000L // Date.UTC(2000,0,6,18,14)
        val a = (((ms - ref) / 864e5) % SYNODIC + SYNODIC) % SYNODIC
        val f = jsRound((1 - cos(2 * PI * a / SYNODIC)) / 2 * 100)
        return Moon(MOON_NAMES[floor(a / SYNODIC * 8 + 0.5).toInt().coerceIn(0, 8)], Math.round(a * 10) / 10.0, f)
    }

    private val LUNAR_DAYS = listOf(
        "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
        "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
        "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十",
    )
    private val LUNAR_MONTHS = listOf("正月", "二月", "三月", "四月", "五月", "六月", "七月", "八月", "九月", "十月", "十一月", "十二月")

    /** 农历月日（Android ICU ChineseCalendar，API 24+）；失败返回空串。 */
    fun lunarDate(ms: Long): String = try {
        val cal = android.icu.util.ChineseCalendar(android.icu.util.TimeZone.getTimeZone("Asia/Shanghai"))
        cal.timeInMillis = ms
        val m = cal.get(android.icu.util.Calendar.MONTH) // 0-based
        val d = cal.get(android.icu.util.Calendar.DAY_OF_MONTH)
        val leap = cal.get(android.icu.util.ChineseCalendar.IS_LEAP_MONTH) == 1
        if (m in 0..11 && d in 1..30) (if (leap) "闰" else "") + LUNAR_MONTHS[m] + LUNAR_DAYS[d - 1] else ""
    } catch (t: Throwable) {
        ""
    }

    private val SOLAR_TERMS = listOf(
        "春分", "清明", "谷雨", "立夏", "小满", "芒种", "夏至", "小暑", "大暑", "立秋", "处暑", "白露",
        "秋分", "寒露", "霜降", "立冬", "小雪", "大雪", "冬至", "小寒", "大寒", "立春", "雨水", "惊蛰",
    )

    private val TERM_NOTES = mapOf(
        "立春" to "东风解冻,一年之始", "雨水" to "降水渐多,早晚仍凉", "惊蛰" to "春雷始鸣,乍暖还寒",
        "春分" to "昼夜平分,踏青正好", "清明" to "气清景明,宜出游", "谷雨" to "雨生百谷,注意防潮",
        "立夏" to "万物繁茂,渐入炎热", "小满" to "雨水增多,麦粒渐满", "芒种" to "梅雨将至,闷热潮湿",
        "夏至" to "白昼最长,注意防晒", "小暑" to "温风至,开始入伏", "大暑" to "一年最热,防暑降温",
        "立秋" to "暑热未消,早晚转凉", "处暑" to "暑气渐止,秋燥渐起", "白露" to "露凝而白,昼夜温差大",
        "秋分" to "昼夜再平分,秋高气爽", "寒露" to "露气寒冷,注意添衣", "霜降" to "初霜将至,深秋保暖",
        "立冬" to "冬季开始,进补时节", "小雪" to "气温渐低,北方初雪", "大雪" to "雪量渐大,注意防寒",
        "冬至" to "白昼最短,吃饺子汤圆", "小寒" to "开始数九,寒意渐浓", "大寒" to "一年最冷,岁末将至",
    )

    private fun sunLongitude(ms: Double): Double {
        val u = ms / 864e5 + 2440587.5 - 2451545
        val a = 280.46 + 0.9856474 * u
        val f = (357.528 + 0.9856003 * u) * PI / 180
        return ((a + 1.915 * sin(f) + 0.02 * sin(2 * f)) % 360 + 360) % 360
    }

    data class Term(val name: String, val inDays: Int, val note: String)

    fun nextSolarTerm(ms: Long): Term? {
        val a = floor((ms + 288e5) / 864e5) * 864e5 - 288e5
        for (f in 0 until 20) {
            val d = sunLongitude(a + f * 864e5)
            val h = sunLongitude(a + (f + 1) * 864e5)
            val y = floor(d / 15).toInt(); val g = floor(h / 15).toInt()
            if (y != g) {
                val name = SOLAR_TERMS[g % 24]
                return Term(name, f, TERM_NOTES[name] ?: "")
            }
        }
        return null
    }

    data class DateLine(val text: String, val term: Term?)

    /** localIso: 当地时间 "YYYY-MM-DDTHH:MM" */
    fun dateLine(localIso: String): DateLine? = try {
        val y = localIso.substring(0, 4).toInt(); val m = localIso.substring(5, 7).toInt(); val d = localIso.substring(8, 10).toInt()
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.clear(); cal.set(y, m - 1, d, 4, 0)
        val ms = cal.timeInMillis
        val wd = WEEKDAYS[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1]
        val lunar = lunarDate(ms)
        DateLine("${m}月${d}日 $wd" + (if (lunar.isNotEmpty()) " · 农历$lunar" else ""), nextSolarTerm(ms))
    } catch (e: Exception) {
        null
    }
}
