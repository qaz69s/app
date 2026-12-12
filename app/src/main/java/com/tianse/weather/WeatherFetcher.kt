package com.tianse.weather

import android.content.Context
import android.content.SharedPreferences
import com.tianse.weather.data.Aqi
import com.tianse.weather.data.Http
import com.tianse.weather.data.Sky
import com.tianse.weather.data.WeatherApi
import com.tianse.weather.data.isRainCode
import com.tianse.weather.data.isSnowCode
import com.tianse.weather.data.wmoText
import org.json.JSONObject
import java.util.Locale

/**
 * 后台（小组件 / 通知 / 降雨提醒 / 动态图标）使用的轻量天气快照。
 * 偏好文件 "tianse_native" 与旧版保持一致，由 App 内的 NativeSync 写入主城市与开关。
 */
object WeatherFetcher {
    const val PREFS = "tianse_native"

    class Snapshot {
        var name: String = ""
        var temp = 0
        var code = 0
        var day = true
        var nowIso = ""
        var time = ""
        var hi = 0
        var lo = 0
        var pop = 0
        var hiTomorrow = 0
        var loTomorrow = 0
        var codeTomorrow = 0
        var popTomorrow = 0
        var hTime: Array<String> = emptyArray()
        var hTemp = IntArray(0)
        var hCode = IntArray(0)
        var hDay = IntArray(0)
        var rain15 = DoubleArray(0)
        var rain15Time: Array<String> = emptyArray()
        var radar = false
        var pop2h = 100
        var aqi = -1
        var glow = -1
        var glowDusk = false
        var glowTime = ""
    }

    fun prefs(c: Context): SharedPreferences = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun lat(p: SharedPreferences) = java.lang.Double.longBitsToDouble(p.getLong("lat", java.lang.Double.doubleToLongBits(31.2215)))
    fun lon(p: SharedPreferences) = java.lang.Double.longBitsToDouble(p.getLong("lon", java.lang.Double.doubleToLongBits(121.544)))

    /** 阻塞联网获取；必须在后台线程调用。 */
    @Throws(Exception::class)
    fun fetch(c: Context): Snapshot {
        val p = prefs(c)
        val lat = lat(p)
        val lon = lon(p)
        val url = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&timezone=auto&forecast_days=2" +
                "&current=temperature_2m,weather_code,is_day" +
                "&hourly=temperature_2m,weather_code,is_day,cloud_cover_low,cloud_cover_mid,cloud_cover_high,precipitation_probability,visibility&forecast_hours=30" +
                "&minutely_15=precipitation&forecast_minutely_15=8" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset",
            lat, lon,
        )
        val body = Http.get(url, timeoutMs = 10000)
        val aq: String? = try {
            Http.get(
                String.format(Locale.US, "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=%.4f&longitude=%.4f&timezone=auto&current=pm2_5,pm10,ozone,nitrogen_dioxide,sulphur_dioxide,carbon_monoxide", lat, lon),
                timeoutMs = 10000,
            )
        } catch (_: Exception) {
            null
        }
        val s = parse(JSONObject(body), p.getString("name", "上海") ?: "上海")
        if (aq != null) s.aqi = aqiOf(aq)
        p.edit().putString("snapJson", body).putString("aqJson", aq).apply()
        applyQwMinutely(p, s, lat, lon)
        p.edit().putLong("snapAt", System.currentTimeMillis()).apply()
        if (!MainActivity.foreground) IconSwitcher.apply(c, s)
        return s
    }

    fun cached(c: Context): Snapshot? {
        val p = prefs(c)
        val v = p.getString("snapJson", null) ?: return null
        return try {
            val s = parse(JSONObject(v), p.getString("name", "上海") ?: "上海")
            p.getString("aqJson", null)?.let { s.aqi = aqiOf(it) }
            s
        } catch (_: Exception) {
            null
        }
    }

    fun parse(j: JSONObject, name: String): Snapshot {
        val cur = j.getJSONObject("current")
        val d = j.getJSONObject("daily")
        val s = Snapshot()
        s.name = name
        s.temp = Math.round(cur.getDouble("temperature_2m")).toInt()
        s.code = cur.optInt("weather_code", 2)
        s.day = cur.optInt("is_day", 1) == 1
        s.nowIso = cur.optString("time", "")
        s.time = if (s.nowIso.length >= 16) s.nowIso.substring(11, 16) else s.nowIso
        val mx = d.getJSONArray("temperature_2m_max")
        val mn = d.getJSONArray("temperature_2m_min")
        val dc = d.optJSONArray("weather_code")
        val pp = d.optJSONArray("precipitation_probability_max")
        s.hi = Math.round(mx.optDouble(0, s.temp.toDouble())).toInt()
        s.lo = Math.round(mn.optDouble(0, s.temp.toDouble())).toInt()
        s.pop = pp?.optInt(0, 0) ?: 0
        s.hiTomorrow = Math.round(mx.optDouble(1, s.hi.toDouble())).toInt()
        s.loTomorrow = Math.round(mn.optDouble(1, s.lo.toDouble())).toInt()
        s.codeTomorrow = dc?.optInt(1, s.code) ?: s.code
        s.popTomorrow = pp?.optInt(1, 0) ?: 0

        val h = j.optJSONObject("hourly")
        if (h != null) {
            val ht = h.optJSONArray("time")
            val tt = h.optJSONArray("temperature_2m")
            val cc = h.optJSONArray("weather_code")
            val dd = h.optJSONArray("is_day")
            val lo = h.optJSONArray("cloud_cover_low")
            val mi = h.optJSONArray("cloud_cover_mid")
            val hi = h.optJSONArray("cloud_cover_high")
            val hp = h.optJSONArray("precipitation_probability")
            val hv = h.optJSONArray("visibility")
            if (hp != null) {
                var pmx = 0
                for (i in 0 until minOf(3, hp.length())) pmx = maxOf(pmx, hp.optInt(i, 0))
                s.pop2h = pmx
            }
            // 下一次日出/日落的火烧云指数
            val sr = d.optJSONArray("sunrise")
            val ss = d.optJSONArray("sunset")
            if (ht != null && lo != null && mi != null && hi != null && sr != null && ss != null) {
                var best: String? = null
                var dusk = false
                for (k in 0 until minOf(2, sr.length())) {
                    val a = sr.optString(k, "")
                    val b = ss.optString(k, "")
                    if (a > s.nowIso && (best == null || a < best)) { best = a; dusk = false }
                    if (b > s.nowIso && (best == null || b < best)) { best = b; dusk = true }
                }
                if (best != null && best.length >= 16) {
                    val key = best.substring(0, 13) + ":00"
                    for (i in 0 until ht.length()) {
                        if (key == ht.optString(i)) {
                            s.glow = Sky.sunsetGlowScore(
                                lo.optDouble(i, 0.0), mi.optDouble(i, 0.0), hi.optDouble(i, 0.0),
                                hp?.optDouble(i, 0.0) ?: 0.0, hv?.optDouble(i, 10000.0) ?: 10000.0,
                            )
                            s.glowDusk = dusk
                            s.glowTime = best.substring(11, 16)
                            break
                        }
                    }
                }
            }
            if (ht != null && tt != null) {
                val n = minOf(ht.length(), 13)
                s.hTime = Array(n) { i ->
                    val x = ht.optString(i, "")
                    if (x.length >= 13) "${x.substring(11, 13).toIntOrNull() ?: 0}时" else x
                }
                s.hTemp = IntArray(n) { Math.round(tt.optDouble(it, s.temp.toDouble())).toInt() }
                s.hCode = IntArray(n) { cc?.optInt(it, s.code) ?: s.code }
                s.hDay = IntArray(n) { dd?.optInt(it, 1) ?: 1 }
            }
        }
        val m = j.optJSONObject("minutely_15")
        if (m != null) {
            val mt = m.optJSONArray("time")
            val mp = m.optJSONArray("precipitation")
            if (mt != null && mp != null) {
                val n = mt.length()
                s.rain15 = DoubleArray(n) { mp.optDouble(it, 0.0).let { v -> if (v.isNaN()) 0.0 else v } }
                s.rain15Time = Array(n) { val x = mt.optString(it, ""); if (x.length >= 16) x.substring(11, 16) else x }
            }
        }
        return s
    }

    /** 若配置了和风且数据源为 qw，用 5 分钟级降水（每 3 个合并为 15 分钟）覆盖 rain15。 */
    private fun applyQwMinutely(p: SharedPreferences, s: Snapshot, lat: Double, lon: Double) {
        val host = WeatherApi.cleanHost(p.getString("qwHost", "") ?: "")
        val key = (p.getString("qwKey", "") ?: "").trim()
        if ("qw" != p.getString("rainSrc", "qw") || host.isEmpty() || key.isEmpty()) return
        try {
            val j = JSONObject(
                Http.get(String.format(Locale.US, "https://%s/v7/minutely/5m?location=%.2f,%.2f&lang=zh", host, lon, lat), mapOf("X-QW-Api-Key" to key), 10000)
            )
            val m = j.optJSONArray("minutely")
            if ("200" == j.optString("code") && m != null && m.length() >= 3) {
                val n = minOf(8, m.length() / 3)
                val r = DoubleArray(n)
                val t = Array(n) { "" }
                for (i in 0 until n) {
                    for (k in 0 until 3) r[i] += m.getJSONObject(i * 3 + k).optString("precip", "0").toDoubleOrNull() ?: 0.0
                    val x = m.getJSONObject(i * 3).optString("fxTime", "")
                    t[i] = if (x.length >= 16) x.substring(11, 16) else x
                }
                s.rain15 = r
                s.rain15Time = t
                s.radar = true
            }
        } catch (_: Exception) {
        }
    }

    fun aqiOf(body: String): Int = try {
        val cur = JSONObject(body).getJSONObject("current")
        if (cur.isNull("pm2_5")) -1
        else Aqi.compute(Aqi.POLLUTANT_BREAKS.keys.associateWith { k -> if (cur.isNull(k)) null else cur.optDouble(k).takeIf { !it.isNaN() } })
    } catch (_: Exception) {
        -1
    }

    fun aqiLabel(a: Int) = Aqi.shortLabel(a)
    fun aqiColor(a: Int): Int = Aqi.color(a).toInt()
    fun cond(c: Int) = wmoText(c)
    fun wet(c: Int) = isRainCode(c)
    fun snowy(c: Int) = isSnowCode(c)

    fun icon(c: Int, day: Boolean): Int = when {
        c >= 95 -> R.drawable.ic_w_storm
        snowy(c) -> R.drawable.ic_w_snow
        wet(c) -> R.drawable.ic_w_rain
        c == 45 || c == 48 -> R.drawable.ic_w_fog
        c == 3 -> R.drawable.ic_w_cloud
        c == 1 || c == 2 -> if (day) R.drawable.ic_w_partly else R.drawable.ic_w_cloud
        else -> if (day) R.drawable.ic_w_sun else R.drawable.ic_w_moon
    }
}
