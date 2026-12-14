package com.tianse.jumprope

import java.util.Calendar

/** 统计工具 */
object Stats {
    const val DAY = 86_400_000L

    fun dayStart(t: Long, back: Int = 0): Long = Calendar.getInstance().run {
        timeInMillis = t
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, -back)
        timeInMillis
    }

    /** 第 back 天前的总次数 */
    fun day(records: List<Record>, now: Long, back: Int): Int {
        val s = dayStart(now, back); val e = dayStart(now, back - 1)
        return records.filter { it.time in s until e }.sumOf { it.count }
    }

    /** 近 n 天，旧→新 */
    fun days(records: List<Record>, now: Long, n: Int) = IntArray(n) { day(records, now, n - 1 - it) }

    /** 连续打卡天数（今天没跳则从昨天算） */
    fun streak(records: List<Record>, now: Long): Int {
        var back = if (day(records, now, 0) > 0) 0 else 1
        var n = 0
        while (day(records, now, back) > 0) { n++; back++ }
        return n
    }

    fun best(records: List<Record>) = records.maxOfOrNull { it.count } ?: 0

    /** 本周（周一起） */
    fun week(records: List<Record>, now: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val back = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val s = dayStart(now, back)
        return records.filter { it.time >= s }.sumOf { it.count }
    }

    private val WD = listOf("日", "一", "二", "三", "四", "五", "六")
    fun weekday(t: Long): String = Calendar.getInstance().run { timeInMillis = t; WD[get(Calendar.DAY_OF_WEEK) - 1] }
}
