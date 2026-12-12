package com.tianse.almanac

import android.content.Context
import com.nlf.calendar.util.HolidayUtil
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

/**
 * 法定节假日（休 / 班）。优先用 NateScarlet/holiday-cn 的最新数据（每周更新一次，缓存在本机），
 * 某年没有在线数据时退回 lunar 内置的 HolidayUtil。
 */
object Holidays {
    data class H(val name: String, val work: Boolean)
    private class YearData(val at: Long, val days: Map<String, H>)

    private const val PREFS = "tianse_almanac"
    private const val KEY = "holiday-v1"
    private val SOURCES = listOf(
        { y: Int -> "https://cdn.jsdelivr.net/gh/NateScarlet/holiday-cn@master/$y.json" },
        { y: Int -> "https://raw.githubusercontent.com/NateScarlet/holiday-cn/master/$y.json" },
    )

    @Volatile private var cache: Map<Int, YearData> = emptyMap()
    @Volatile private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        cache = try {
            val o = JSONObject(ctx.getSharedPreferences(PREFS, 0).getString(KEY, null) ?: "{}")
            o.keys().asSequence().associate { y ->
                val e = o.getJSONObject(y)
                val ds = e.getJSONObject("days")
                y.toInt() to YearData(e.optLong("at"), ds.keys().asSequence().associateWith { k ->
                    val a = ds.getJSONArray(k); H(a.getString(0), a.getBoolean(1))
                })
            }
        } catch (_: Exception) { emptyMap() }
        loaded = true
    }

    fun get(y: Int, m: Int, d: Int): H? {
        val yd = cache[y]
        if (yd != null && yd.days.isNotEmpty()) return yd.days[Almanac.key(y, m, d)]
        return try { HolidayUtil.getHoliday(y, m, d)?.let { H(it.name, it.isWork) } } catch (_: Exception) { null }
    }

    private fun fetch(y: Int): YearData? {
        for (src in SOURCES) {
            try {
                val c = URL(src(y)).openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000; c.useCaches = false
                if (c.responseCode !in 200..299) { c.disconnect(); continue }
                val body = c.inputStream.bufferedReader().use { it.readText() }
                c.disconnect()
                val arr = JSONObject(body).optJSONArray("days") ?: continue
                val days = LinkedHashMap<String, H>()
                for (i in 0 until arr.length()) {
                    val b = arr.optJSONObject(i) ?: continue
                    val date = b.optString("date"); val name = b.optString("name")
                    if (date.isNotEmpty() && name.isNotEmpty()) days[date] = H(name, !b.optBoolean("isOffDay"))
                }
                return YearData(System.currentTimeMillis(), days)
            } catch (_: Exception) {}
        }
        return null
    }

    /** 需要时联网更新今年和明年的数据；有变化返回 true。阻塞调用，请在后台线程执行。 */
    fun refresh(ctx: Context): Boolean {
        load(ctx)
        val now = Calendar.getInstance().get(Calendar.YEAR)
        val next = HashMap(cache)
        var changed = false
        var fetched = false
        for (y in listOf(now, now + 1)) {
            val cur = next[y]
            val empty = cur == null || cur.days.isEmpty()
            if (cur != null && System.currentTimeMillis() - cur.at < (if (empty) 86_400_000L else 7 * 86_400_000L)) continue
            val r = fetch(y) ?: continue
            fetched = true
            if (r.days != cur?.days) changed = true
            next[y] = r
        }
        if (fetched) {
            cache = next
            try {
                val o = JSONObject()
                for ((y, yd) in next) {
                    val ds = JSONObject()
                    for ((k, h) in yd.days) ds.put(k, JSONArray().put(h.name).put(h.work))
                    o.put(y.toString(), JSONObject().put("at", yd.at).put("days", ds))
                }
                ctx.getSharedPreferences(PREFS, 0).edit().putString(KEY, o.toString()).apply()
            } catch (_: Exception) {}
        }
        return changed
    }
}
