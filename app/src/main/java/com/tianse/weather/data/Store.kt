package com.tianse.weather.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** 本地存储：收藏城市、设置、每城市原始数据缓存（重启后离线可看上次数据）。 */
class Store(context: Context) {
    private val p: SharedPreferences = context.getSharedPreferences("tianse_app", Context.MODE_PRIVATE)
    private val legacy: SharedPreferences = context.getSharedPreferences("tianse_native", Context.MODE_PRIVATE)

    // ---- 收藏 ----
    fun loadFavs(): List<City> {
        val raw = p.getString(FAVS, null)
        if (raw != null) {
            try {
                val a = JSONArray(raw)
                val list = (0 until a.length()).mapNotNull { i ->
                    val o = a.optJSONObject(i) ?: return@mapNotNull null
                    val id = o.str("id") ?: return@mapNotNull null
                    val lat = o.num("lat") ?: return@mapNotNull null
                    val lon = o.num("lon") ?: return@mapNotNull null
                    City(id, o.str("name") ?: "", o.str("district") ?: "", lat, lon, o.optBoolean("loc", false))
                }
                if (list.isNotEmpty()) return list
            } catch (_: Exception) {
            }
        }
        // 从旧版（WebView 版）原生偏好迁移主城市，避免升级后城市列表为空
        if (legacy.contains("name") && legacy.contains("lat")) {
            return try {
                val lat = java.lang.Double.longBitsToDouble(legacy.getLong("lat", 0))
                val lon = java.lang.Double.longBitsToDouble(legacy.getLong("lon", 0))
                if (lat == 0.0 && lon == 0.0) emptyList()
                else listOf(City("legacy", legacy.getString("name", "我的城市") ?: "我的城市", "", lat, lon)).also { saveFavs(it) }
            } catch (_: Exception) {
                emptyList()
            }
        }
        return emptyList()
    }

    fun saveFavs(list: List<City>) {
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("id", it.id).put("name", it.name).put("district", it.district)
                .put("lat", it.lat).put("lon", it.lon).put("loc", it.loc))
        }
        p.edit().putString(FAVS, a.toString()).apply()
    }

    var currentId: String?
        get() = p.getString(CUR, null)
        set(v) { p.edit().putString(CUR, v).apply() }

    var weekMode: String
        get() = p.getString(WEEK_MODE, "list") ?: "list"
        set(v) { p.edit().putString(WEEK_MODE, v).apply() }

    // ---- 设置 ----
    fun loadSettings(): Settings {
        val d = Settings()
        val raw = p.getString(SETTINGS, null) ?: return d
        return try {
            val o = JSONObject(raw)
            Settings(
                fx = o.optBoolean("fx", d.fx),
                notify = o.optBoolean("notify", d.notify),
                notifyTime = o.optString("notifyTime", d.notifyTime).takeIf { Regex("\\d{1,2}:\\d{2}").matches(it) } ?: d.notifyTime,
                rainAlert = o.optBoolean("rainAlert", d.rainAlert),
                qwHost = o.optString("qwHost", d.qwHost),
                qwKey = o.optString("qwKey", d.qwKey),
                rainSrc = o.optString("rainSrc", d.rainSrc).takeIf { it == "qw" || it == "om" } ?: "qw",
                dynIcon = o.optBoolean("dynIcon", d.dynIcon),
            )
        } catch (_: Exception) {
            d
        }
    }

    fun saveSettings(s: Settings) {
        val o = JSONObject()
            .put("fx", s.fx).put("notify", s.notify).put("notifyTime", s.notifyTime).put("rainAlert", s.rainAlert)
            .put("qwHost", s.qwHost).put("qwKey", s.qwKey).put("rainSrc", s.rainSrc).put("dynIcon", s.dynIcon)
        p.edit().putString(SETTINGS, o.toString()).apply()
    }

    // ---- 原始数据缓存 ----
    data class RawCache(val at: Long, val fc: String, val aq: String?, val alerts: String?, val qwMin: String?)

    fun saveRaw(id: String, r: RawCache) {
        val o = JSONObject().put("at", r.at).put("fc", r.fc)
        r.aq?.let { o.put("aq", it) }
        r.alerts?.let { o.put("alerts", it) }
        r.qwMin?.let { o.put("qwMin", it) }
        p.edit().putString(CACHE_PREFIX + id, o.toString()).apply()
    }

    fun loadRaw(id: String): RawCache? = try {
        p.getString(CACHE_PREFIX + id, null)?.let {
            val o = JSONObject(it)
            RawCache(o.optLong("at"), o.getString("fc"), o.str("aq"), o.str("alerts"), o.str("qwMin"))
        }
    } catch (_: Exception) {
        null
    }

    fun dropRaw(id: String) { p.edit().remove(CACHE_PREFIX + id).apply() }

    // ---- 城市简报 ----
    fun saveBriefs(map: Map<String, Brief>, at: Long) {
        val o = JSONObject()
        map.forEach { (k, b) -> o.put(k, JSONObject().put("temp", b.temp).put("cond", b.cond).put("time", b.time).put("kind", b.kind)) }
        p.edit().putString(BRIEFS, o.toString()).putLong(BRIEFS_AT, at).apply()
    }

    fun loadBriefs(): Pair<Map<String, Brief>, Long> = try {
        val o = JSONObject(p.getString(BRIEFS, "{}") ?: "{}")
        val m = HashMap<String, Brief>()
        o.keys().forEach { k ->
            val b = o.optJSONObject(k) ?: return@forEach
            m[k] = Brief(b.optInt("temp"), b.optString("cond"), b.optString("time"), b.optString("kind", "night"))
        }
        m to p.getLong(BRIEFS_AT, 0)
    } catch (_: Exception) {
        emptyMap<String, Brief>() to 0L
    }

    companion object {
        private const val FAVS = "favs_v1"
        private const val CUR = "cur"
        private const val WEEK_MODE = "week_mode"
        private const val SETTINGS = "settings_v1"
        private const val CACHE_PREFIX = "raw_"
        private const val BRIEFS = "briefs"
        private const val BRIEFS_AT = "briefs_at"
    }
}
