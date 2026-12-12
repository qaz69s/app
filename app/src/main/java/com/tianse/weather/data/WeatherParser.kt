package com.tianse.weather.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * 把 Open-Meteo / 和风 的原始 JSON 组装成界面数据。
 * 逐行对照原 Web 版 src/weather/api.js 的 fetchWeather 移植，所有字段容错。
 */
object WeatherParser {

    /** 当地时间 "YYYY-MM-DDTHH:MM" + UTC 偏移(秒) -> epoch ms */
    fun localIsoToMs(iso: String, utcOffsetSec: Int): Long {
        return try {
            val c = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            c.clear()
            c.set(
                iso.substring(0, 4).toInt(), iso.substring(5, 7).toInt() - 1, iso.substring(8, 10).toInt(),
                iso.substring(11, 13).toInt(), iso.substring(14, 16).toInt(),
            )
            c.timeInMillis - utcOffsetSec * 1000L
        } catch (e: Exception) {
            System.currentTimeMillis()
        }
    }

    private fun minsOf(iso: String): Int = try {
        iso.substring(11, 13).toInt() * 60 + iso.substring(14, 16).toInt()
    } catch (e: Exception) {
        0
    }

    // ---------------- 和风 ----------------

    private val LEVEL_NAMES = mapOf(
        "white" to "白色", "gray" to "灰色", "green" to "绿色", "blue" to "蓝色", "yellow" to "黄色",
        "amber" to "琥珀色", "orange" to "橙色", "red" to "红色", "purple" to "紫色", "black" to "黑色",
    )

    fun parseQwAlerts(j: JSONObject): List<WeatherAlert> {
        val arr = j.optJSONArray("alerts") ?: return emptyList()
        val out = ArrayList<WeatherAlert>()
        for (i in 0 until arr.length()) {
            val a = arr.optJSONObject(i) ?: continue
            if (a.obj("messageType").str("code") == "cancel") continue
            val evName = a.obj("eventType").str("name")
            val col = a.obj("color")
            val color = if (col != null) {
                val r = (col.num("red") ?: 224.0).toInt().coerceIn(0, 255)
                val g = (col.num("green") ?: 103.0).toInt().coerceIn(0, 255)
                val b = (col.num("blue") ?: 90.0).toInt().coerceIn(0, 255)
                (0xFF000000 or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
            } else 0xFFE0675A
            out.add(
                WeatherAlert(
                    id = a.str("id") ?: "a$i",
                    title = a.str("headline")?.takeIf { it.isNotEmpty() } ?: "${evName ?: ""}预警",
                    type = evName ?: "预警",
                    color = color,
                    level = LEVEL_NAMES[col.str("code")] ?: "",
                    text = listOfNotNull(a.str("description"), a.str("instruction")).filter { it.isNotEmpty() }.joinToString("\n\n"),
                    sender = a.str("senderName") ?: "",
                    expire = a.str("expireTime")?.replace("T", " ")?.take(16) ?: "",
                )
            )
        }
        return out
    }

    fun parseQwMinutely(j: JSONObject): QwMinutely? {
        if (j.optString("code") != "200") return null
        val m = j.optJSONArray("minutely") ?: return null
        if (m.length() == 0) return null
        val precip = ArrayList<Double>()
        var snow = false
        for (i in 0 until m.length()) {
            val o = m.optJSONObject(i) ?: continue
            val p = o.optString("precip", "0").toDoubleOrNull() ?: 0.0
            if (i < 24) precip.add(p)
            if (o.optString("type") == "snow" && p > 0) snow = true
        }
        return QwMinutely(j.optString("summary", ""), precip, snow)
    }

    // ---------------- 城市列表简报 ----------------

    fun parseBatch(body: String, ids: List<String>): Map<String, Brief> {
        val t = body.trim()
        val list: List<JSONObject> = if (t.startsWith("[")) {
            val a = JSONArray(t); List(a.length()) { a.optJSONObject(it) ?: JSONObject() }
        } else listOf(JSONObject(t))
        val out = HashMap<String, Brief>()
        list.forEachIndexed { i, c ->
            if (i >= ids.size) return@forEachIndexed
            val cur = c.obj("current") ?: return@forEachIndexed
            val code = (cur.num("weather_code") ?: 2.0).toInt()
            out[ids[i]] = Brief(
                temp = jsRound(cur.num("temperature_2m") ?: return@forEachIndexed),
                cond = wmoText(code),
                time = hhmm(cur.str("time") ?: ""),
                kind = themeKind(code, cur.num("is_day") == 1.0, cur.num("wind_speed_10m") ?: 0.0, cur.num("wind_gusts_10m") ?: 0.0),
            )
        }
        return out
    }

    // ---------------- 主体 ----------------

    private fun aqValues(src: JSONObject?, idx: Int?): Map<String, Double?> =
        Aqi.POLLUTANT_BREAKS.keys.associateWith { k ->
            if (idx == null) src.num(k) else src.arr(k).num(idx)
        }

    fun build(
        city: City,
        fc: JSONObject,
        aq: JSONObject?,
        alerts: List<WeatherAlert>?,
        qw: QwMinutely?,
        nowMs: Long = System.currentTimeMillis(),
    ): CityWeather {
        val lat = city.lat
        val lon = city.lon
        val P = fc.getJSONObject("current")
        val z = fc.optJSONObject("hourly") ?: JSONObject()
        val dd = fc.optJSONObject("daily") ?: JSONObject()
        val offset = fc.optInt("utc_offset_seconds", 28800)
        val pTime = P.str("time") ?: throw IllegalStateException("no current.time")
        val today = pTime.take(10)

        val dTimes = dd.arr("time").strings()
        var ue = dTimes.indexOf(today)
        if (ue < 0) ue = 0

        // 空气质量
        val aqCur = aq.obj("current")
        val ae: Int? = if (aqCur.num("pm2_5") != null) Aqi.compute(aqValues(aqCur, null)) else null
        val aqHourly = aq.obj("hourly")
        val aqByTime = HashMap<String, Int>()
        aqHourly.arr("time").strings().forEachIndexed { i, t ->
            val v = aqValues(aqHourly, i)
            if (v["pm2_5"] != null) aqByTime[t] = Aqi.compute(v)
        }

        val code = (P.num("weather_code") ?: 2.0).toInt()
        val isDay = P.num("is_day") == 1.0
        val windKmh = P.num("wind_speed_10m") ?: 0.0
        val gustKmh = P.num("wind_gusts_10m") ?: windKmh
        val windDeg = P.num("wind_direction_10m") ?: 0.0
        val curTempD = P.num("temperature_2m") ?: throw IllegalStateException("no temperature")
        val kind = themeKind(code, isDay, windKmh, gustKmh, ae)
        val ee = windScale(windKmh)
        val H = windScale(gustKmh)

        val hTimes = z.arr("time").strings()
        val hIndex = HashMap<String, Int>(hTimes.size * 2).apply { hTimes.forEachIndexed { i, t -> if (!containsKey(t)) put(t, i) } }
        val hTemp = z.arr("temperature_2m")
        val hApp = z.arr("apparent_temperature")
        val hRh = z.arr("relative_humidity_2m")
        val hPrecip = z.arr("precipitation")
        val hCode = z.arr("weather_code")
        val hDay = z.arr("is_day")
        val hWs = z.arr("wind_speed_10m")
        val hWd = z.arr("wind_direction_10m")
        val hPop = z.arr("precipitation_probability")
        val hVis = z.arr("visibility")
        val hUv = z.arr("uv_index")
        val hPress = z.arr("pressure_msl")
        val hCloud = z.arr("cloud_cover")
        val hLow = z.arr("cloud_cover_low")
        val hMid = z.arr("cloud_cover_mid")
        val hHigh = z.arr("cloud_cover_high")

        fun hc(i: Int) = (hCode.num(i) ?: code.toDouble()).toInt()
        fun hpop(i: Int) = (hPop.num(i) ?: 0.0).toInt()

        var oe = hIndex["${pTime.take(13)}:00"] ?: 0

        // 日出日落标注
        val dSunrise = dd.arr("sunrise")
        val dSunset = dd.arr("sunset")
        val sunMarks = HashMap<String, String>()
        for (i in dTimes.indices) {
            dSunrise.str(i)?.takeIf { it.length >= 16 }?.let { sunMarks[it.take(13)] = "日出 ${hhmm(it)}" }
            dSunset.str(i)?.takeIf { it.length >= 16 }?.let { sunMarks[it.take(13)] = "日落 ${hhmm(it)}" }
        }

        fun wet(c: Int) = isRainCode(c) || isSnowCode(c)

        val hours = ArrayList<HourItem>()
        val hourIdx = ArrayList<Int>()
        for (f in 0 until 24) {
            val v = oe + f
            if (v >= hTimes.size) break
            hourIdx.add(v)
            val t = hTimes[v]
            val hr = hourOf(t)
            val elev = Sky.solarElevation(localIsoToMs(t, offset) + 30 * 60000L, lat, lon)
            val tempV = hTemp.num(v) ?: curTempD
            val temp = jsRound(if (f == 0) curTempD else tempV)
            val c = hc(v)
            hours.add(
                HourItem(
                    label = if (f == 0) "现在" else if (hr == 0) "明天" else "${hr}时",
                    temp = temp,
                    icon = wmoIcon(c, hDay.num(v) == 1.0),
                    extra = if (kind == "wind") "${windScale(hWs.num(v) ?: 0.0)}级" else null,
                    pop = hpop(v),
                    sun = sunMarks[t.take(13)],
                    sky = Sky.skyColorWithClouds(elev, hCloud.num(v) ?: 0.0, wet(c)),
                    d = HourDetail(
                        cond = wmoText(c),
                        feels = jsRound(hApp.num(v) ?: tempV),
                        pop = hpop(v),
                        mm = Math.round((hPrecip.num(v) ?: 0.0) * 10) / 10.0,
                        wind = "${windDir(hWd.num(v) ?: 0.0)} ${windScale(hWs.num(v) ?: 0.0)} 级",
                        hum = (hRh.num(v) ?: 0.0).toInt(),
                        uv = hUv.num(v)?.let { jsRound(it) },
                        aqi = aqByTime[t],
                    ),
                )
            )
        }
        if (hours.isEmpty()) oe = 0

        val temps = hours.map { it.temp }
        val warmI = if (temps.isEmpty()) -1 else temps.indexOf(temps.max())
        val coldI = if (temps.isEmpty()) -1 else temps.indexOf(temps.min())
        fun te(i: Int) = if (i == 0) "此刻" else if (hours[i].label == "明天") "0时" else hours[i].label
        val hoursTitle = if (temps.isEmpty()) "未来 24 小时" else
            "未来 24 小时:${te(warmI)}最暖 ${temps[warmI]}°,${te(coldI)}最冷 ${temps[coldI]}°"

        fun hAt(date: String, h: Int) = hIndex["${date}T${h.toString().padStart(2, '0')}:00"] ?: -1

        // 逐日
        val dCode = dd.arr("weather_code")
        val dMax = dd.arr("temperature_2m_max")
        val dMin = dd.arr("temperature_2m_min")
        val dPop = dd.arr("precipitation_probability_max")
        val dSum = dd.arr("precipitation_sum")
        val dSnow = dd.arr("snowfall_sum")
        val dWind = dd.arr("wind_speed_10m_max")
        val dWdir = dd.arr("wind_direction_10m_dominant")
        val dUv = dd.arr("uv_index_max")
        val dDaylight = dd.arr("daylight_duration")

        val days = ArrayList<DayItem>()
        for (f in ue until dTimes.size) {
            val date = dTimes[f]
            if (date.length < 10) continue
            val xe = f - ue
            val periods = listOf("早晨" to 7, "午后" to 14, "傍晚" to 18, "夜间" to 22).mapNotNull { (n, h) ->
                val i = hAt(date, h)
                if (i < 0) null else Period(n, jsRound(hTemp.num(i) ?: curTempD), wmoIcon(hc(i), hDay.num(i) == 1.0))
            }
            var humSum = 0.0
            var humN = 0
            var aqMax = -1
            for (h in 0 until 24) {
                val i = hAt(date, h)
                if (i >= 0) hRh.num(i)?.let { humSum += it; humN++ }
                aqByTime["${date}T${h.toString().padStart(2, '0')}:00"]?.let { aqMax = max(aqMax, it) }
            }
            val dc = (dCode.num(f) ?: code.toDouble()).toInt()
            days.add(
                DayItem(
                    name = if (xe == 0) "今天" else if (xe == 1) "明天" else weekdayOf(date),
                    date = "${date.substring(5, 7).toInt()}/${date.substring(8, 10).toInt()}",
                    icon = wmoIcon(dc, true),
                    cond = wmoText(dc),
                    lo = jsRound(dMin.num(f) ?: curTempD),
                    hi = jsRound(dMax.num(f) ?: curTempD),
                    pop = (dPop.num(f) ?: 0.0).toInt(),
                    mm = Math.round((dSum.num(f) ?: 0.0) * 10) / 10.0,
                    wind = "${windDir(dWdir.num(f) ?: 0.0)} ${windScale(dWind.num(f) ?: 0.0)} 级",
                    uv = dUv.num(f)?.let { jsRound(it) },
                    rise = dSunrise.str(f)?.let { hhmm(it) },
                    set = dSunset.str(f)?.let { hhmm(it) },
                    hum = if (humN > 0) jsRound(humSum / humN) else null,
                    aqi = if (aqMax >= 0) aqMax else null,
                    periods = periods,
                )
            )
        }

        var vsYesterday: String? = null
        if (ue > 0 && days.isNotEmpty()) {
            dMax.num(ue - 1)?.let { y ->
                val d = days[0].hi - jsRound(y)
                vsYesterday = if (Math.abs(d) <= 1) "和昨天差不多" else if (d > 0) "比昨天暖 $d°" else "比昨天冷 ${-d}°"
            }
        }

        val le = dUv.num(ue) ?: 0.0
        val popToday = (dPop.num(ue) ?: 0.0).toInt()
        val snowToday = dSnow.num(ue) ?: 0.0
        val precipToday = dSum.num(ue) ?: 0.0
        val sunsetToday = dSunset.str(ue)?.let { hhmm(it) } ?: "--"
        val hum = (P.num("relative_humidity_2m") ?: hRh.num(oe) ?: 0.0).toInt()
        val vis = P.num("visibility") ?: hVis.num(oe) ?: 10000.0
        val feels = jsRound(P.num("apparent_temperature") ?: curTempD)
        val temp = jsRound(curTempD)
        val press = P.num("pressure_msl") ?: hPress.num(oe)
        val press3h = hPress.num(max(0, oe - 3))
        val cloud = jsRound(P.num("cloud_cover") ?: hCloud.num(oe) ?: 0.0)
        val uvNow = hUv.num(oe) ?: 0.0
        val dew = P.num("dew_point_2m")

        val statMap = mapOf(
            "体感" to Stat("体感", "$feels°", if (feels <= temp - 3) "比实际更冷" else if (feels >= temp + 3) "闷热" else "与实际接近"),
            "湿度" to Stat("湿度", "$hum%", if (dew != null) "露点 ${jsRound(dew)}° · ${humidityNote(hum)}" else humidityNote(hum)),
            "风" to Stat("风", "$ee 级", "${windDir(windDeg)} · 阵风 $H 级"),
            "气压" to Stat(
                "气压", press?.let { "${jsRound(it)}" } ?: "--",
                if (press != null && press3h != null) "hPa · " + (if (press - press3h > 1) "上升" else if (press - press3h < -1) "下降" else "平稳") else "hPa",
            ),
            "能见度" to Stat("能见度", fmtVisibility(vis), visibilityNote(vis)),
            "紫外线" to Stat("紫外线", if (uvNow > 0 && uvNow < 1) fmt1(uvNow) else "${jsRound(uvNow)}", "今日最高 ${jsRound(le)} · ${uvNote(le)}"),
            "降水" to Stat("降水", "${oneDecimal(precipToday)} mm", if (snowToday >= 0.1) "今日 · 降雪 ${fmt1(snowToday)} cm" else "今日 · 概率 $popToday%"),
            "云量" to Stat("云量", "$cloud%", if (cloud < 20) "晴朗" else if (cloud < 60) "少云" else if (cloud < 85) "多云" else "阴天"),
        )
        val order = when (kind) {
            "sun" -> listOf("紫外线", "体感", "湿度", "风", "云量", "能见度", "气压", "降水")
            "night" -> listOf("体感", "湿度", "风", "云量", "能见度", "气压", "降水", "紫外线")
            "rain" -> listOf("降水", "湿度", "风", "能见度", "体感", "气压", "云量", "紫外线")
            "snow" -> listOf("降水", "体感", "风", "能见度", "湿度", "气压", "云量", "紫外线")
            "haze" -> listOf("能见度", "湿度", "风", "体感", "气压", "云量", "降水", "紫外线")
            else -> listOf("风", "体感", "湿度", "能见度", "气压", "云量", "降水", "紫外线")
        }
        val stats = order.mapNotNull { statMap[it] }

        val rainSoon = hourIdx.take(12).firstOrNull { hpop(it) >= 50 && isRainCode(hc(it)) }
        val d0 = days.firstOrNull()
        val (tipBase, tipIcon) = when (kind) {
            "rain" -> "${wmoText(code)}中${if (popToday >= 30) ",今日降水概率 $popToday%" else ""}。出门带伞,通勤多留 15 分钟。" to "rain"
            "snow" -> "${wmoText(code)}${if (snowToday >= 0.1) ",今日预计降雪 ${fmt1(snowToday)} cm" else ""}。路面易结冰,开车减速,步行穿防滑鞋。" to "snow"
            "haze" -> (if (ae != null && ae > 150) "空气${Aqi.label(ae)}(AQI $ae),减少户外活动,出门戴 N95 口罩。"
            else "有雾,能见度 ${fmtVisibility(vis)},开车开雾灯、保持车距。") to "haze"
            "wind" -> "${windDir(windDeg)} $ee 级,阵风 $H 级。阳台物品请收好,避开广告牌和树下。" to "wind"
            "sun" -> {
                val lo0 = d0?.lo ?: temp
                val hi0 = d0?.hi ?: temp
                "今天 $lo0° 到 $hi0°" +
                    (if (le >= 6) ",紫外线${uvNote(le)}(${jsRound(le)}),户外超过 1 小时记得防晒" else "") +
                    (if (rainSoon != null) ";${hourOf(hTimes[rainSoon])} 点前后可能下雨,出门带伞" else if (le >= 6) "" else ",$sunsetToday 日落,适合出门走走") +
                    "。" to "sun"
            }
            else -> (if (coldI >= 0) "${te(coldI)}最冷(${temps[coldI]}°),睡前注意保暖" else "睡前注意保暖") +
                (if (rainSoon != null) ";${hourOf(hTimes[rainSoon])} 点前后可能有雨" else "") + "。" to "moon"
        }
        var tip = tipBase
        if (days.size > 1) {
            val f = days[1].hi - days[0].hi
            val v = days[1].lo - days[0].lo
            val mn = min(f, v)
            if (mn <= -6) tip += "明天降温 ${-mn}°,记得添衣。" else if (max(f, v) >= 6) tip += "明天升温 ${max(f, v)}°。"
        }

        // 空气详情
        var aqiDetail: AqiDetail? = null
        if (ae != null && aqCur != null) {
            var primary = "—"
            var best = 50.0
            for ((k, bp) in Aqi.POLLUTANT_BREAKS) {
                val g = aqCur.num(k) ?: continue
                val s = Aqi.subIndex(bp, if (k == "carbon_monoxide") g / 1000 else g)
                if (s > best) { best = s; primary = Aqi.DISPLAY[k] ?: k }
            }
            aqiDetail = AqiDetail(
                pm25 = aqCur.num("pm2_5")?.let { jsRound(it) },
                pm10 = aqCur.num("pm10")?.let { jsRound(it) },
                o3 = aqCur.num("ozone")?.let { jsRound(it) },
                no2 = aqCur.num("nitrogen_dioxide")?.let { jsRound(it) },
                so2 = aqCur.num("sulphur_dioxide")?.let { jsRound(it) },
                co = aqCur.num("carbon_monoxide")?.let { Math.round(it / 100) / 10.0 },
                primary = primary,
                hourly = hourIdx.mapIndexedNotNull { i, idx ->
                    aqByTime[hTimes[idx]]?.let { AqiHour(hours[i].label, it) }
                },
            )
        }

        // 短时降水
        var rainBars: List<Int>? = null
        var rainText: String? = null
        var rainSrc: String? = null
        var rainSlots: Int? = null
        if (qw != null) {
            val f = qw.precip
            if (f.any { it >= 0.05 }) {
                rainBars = f.map { if (it < 0.02) 4 else jsRound(it / 0.5 * 100).coerceIn(10, 100) }
                rainText = qw.summary.ifEmpty { if (qw.snow) "未来 2 小时有雪" else "未来 2 小时有雨" }
            }
            rainSrc = "和风天气"; rainSlots = 5
        } else {
            val m15 = fc.optJSONObject("minutely_15")
            val mTimes = m15.arr("time").strings()
            val mPrecip = m15.arr("precipitation")
            var v = mTimes.indexOfFirst { it >= pTime.take(16) }
            if (v < 0) v = 0
            val xe = (v until min(v + 8, mTimes.size)).map { mPrecip.num(it) ?: 0.0 }
            val thr = 0.1
            val pop3 = max(0, hourIdx.take(3).maxOfOrNull { hpop(it) } ?: 0)
            val rainingNow = xe.isNotEmpty() && (xe[0] >= thr || (wet(code) && (P.num("precipitation") ?: 0.0) > 0))
            val soon = xe.any { it >= thr }
            if (xe.isNotEmpty() && (rainingNow || (soon && pop3 >= 30))) {
                rainBars = xe.map { if (it < 0.02) 4 else jsRound(it / 1.5 * 100).coerceIn(10, 100) }
                val what = if (isSnowCode(code) || kind == "snow") "雪" else "雨"
                fun strength(x: Double) = if (x * 4 < 2.5) "小" else if (x * 4 < 8) "中" else "大"
                rainText = if (rainingNow) {
                    val stop = xe.indexOfFirst { it < thr }
                    if (stop > 0) "正在下${strength(xe[0])}$what,约 ${stop * 15} 分钟后停" else "正在下${strength(xe[0])}$what,未来 2 小时不会停"
                } else {
                    val start = xe.indexOfFirst { it >= thr }
                    val peak = xe.max()
                    if (pop3 >= 50) "约 ${start * 15} 分钟后开始下${strength(peak)}$what" else "约 ${start * 15} 分钟后可能有${strength(peak)}$what,概率 $pop3%"
                }
                rainSrc = "Open-Meteo"; rainSlots = 15
            }
        }

        val gust = if (kind == "wind") Gust("$ee 级", "${windDir(windDeg)} · 阵风 $H 级", "风速 ${fmt1(windKmh / 3.6)} m/s", windDeg) else null

        // 日出日落 / 月相
        var sun: SunInfo? = null
        val riseS = dSunrise.str(ue)
        val setS = dSunset.str(ue)
        if (riseS != null && setS != null && riseS.length >= 16 && setS.length >= 16) {
            val v = minsOf(riseS)
            val xs = minsOf(setS)
            val re = minsOf(pTime)
            val dl = dDaylight.num(ue) ?: ((xs - v) * 60.0)
            val moon = Astro.moonPhase(nowMs)
            sun = SunInfo(
                rise = hhmm(riseS), set = hhmm(setS),
                dayLen = "${floor(dl / 3600).toInt()} 小时 ${jsRound((dl % 3600) / 60)} 分",
                progress = if (re < v) 0.0 else ((re - v).toDouble() / max(xs - v, 1)).coerceIn(0.0, 1.0),
                uv = Math.round(le * 10) / 10.0, uvLabel = uvNote(le),
                moonName = moon.name, moonAge = moon.age, moonIllum = moon.illum,
            )
        }

        // 天色
        val alt = Sky.solarElevation(nowMs, lat, lon)
        val gb = try { Sky.goldenBlueHours(today, offset, lat, lon) } catch (e: Exception) { Sky.GoldenBlue(null, null, null, null) }
        val nowKey = pTime.take(16)
        fun glowAt(t: String): Glow? {
            val be = hIndex["${t.take(13)}:00"] ?: return null
            val s = Sky.sunsetGlowScore(hLow.num(be) ?: 0.0, hMid.num(be) ?: 0.0, hHigh.num(be) ?: 0.0, hPop.num(be) ?: 0.0, hVis.num(be) ?: 10000.0)
            return Glow(s, Sky.glowLabel(s), "${if (t.take(10) == today) "今天" else "明天"} ${hhmm(t)}")
        }
        fun nextOf(a: JSONArray?) = (ue until ue + 2).mapNotNull { a.str(it) }.firstOrNull { it.isNotEmpty() && it > nowKey }
        val sky = SkyInfo(
            alt = Math.round(alt * 10) / 10.0,
            phase = Sky.PHASE_LABELS[Sky.lightPhase(alt)] ?: "",
            blueAm = gb.blueAm, goldenAm = gb.goldenAm, goldenPm = gb.goldenPm, bluePm = gb.bluePm,
            dawn = nextOf(dSunrise)?.let { glowAt(it) },
            dusk = nextOf(dSunset)?.let { glowAt(it) },
            strip = hours.map { it.label to it.sky },
        )

        val life = LifeIndex.compute(
            LifeIndex.Input(
                feels = feels, hi = d0?.hi ?: temp, lo = d0?.lo ?: temp, hum = hum, windLv = ee, uv = le, vis = vis, aqi = ae,
                pop12 = max(0, hourIdx.take(12).maxOfOrNull { hpop(it) } ?: 0),
                wetNow = wet(code), snow = isSnowCode(code) || snowToday >= 0.5, storm = code >= 95,
                rain3 = days.take(3).any { it.pop >= 50 },
            )
        )

        val al = alerts.orEmpty()
        if (al.isNotEmpty()) tip = "${al[0].title}。$tip"

        return CityWeather(
            id = city.id, name = city.name, district = city.district,
            kind = kind, time = hhmm(pTime), localIso = pTime, temp = temp,
            cond = if (kind == "haze" && ae != null && ae > 150 && !isFogCode(code)) "${wmoText(code)} · ${Aqi.label(ae)}" else wmoText(code),
            feels = feels, hi = d0?.hi ?: temp, lo = d0?.lo ?: temp,
            tip = tip, tipIcon = tipIcon,
            hours = hours, hoursTitle = hoursTitle, days = days, stats = stats, vsYesterday = vsYesterday,
            aqi = ae, aqiLabel = ae?.let { Aqi.label(it) }, aqiDetail = aqiDetail,
            rainBars = rainBars, rainText = rainText, rainSrc = rainSrc, rainSlots = rainSlots,
            gust = gust, sun = sun, sky = sky, life = life, alerts = al,
            code = code, isDay = isDay,
        )
    }
}
