package com.tianse.weather

import com.tianse.weather.data.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class WeatherParserTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()
    private val city = City("bj", "北京", "北京市", 39.9042, 116.4074)

    @Test
    fun buildsFullWeatherFromRealResponse() {
        val w = WeatherParser.build(city, JSONObject(res("forecast_beijing.json")), JSONObject(res("air_beijing.json")), null, null)
        assertEquals("bj", w.id)
        assertTrue(w.kind in setOf("sun", "night", "rain", "snow", "haze", "wind"))
        assertEquals(24, w.hours.size)
        assertEquals("现在", w.hours[0].label)
        assertTrue("days=${w.days.size}", w.days.size in 14..15)
        assertEquals("今天", w.days[0].name)
        assertEquals("明天", w.days[1].name)
        assertEquals(8, w.stats.size)
        assertNotNull(w.aqi)
        assertNotNull(w.aqiDetail)
        assertTrue(w.aqiDetail!!.hourly.isNotEmpty())
        assertNotNull(w.sun)
        assertNotNull(w.sky)
        assertEquals(24, w.sky!!.strip.size)
        assertEquals(8, w.life.size)
        assertTrue(w.tip.isNotEmpty())
        assertTrue(w.hoursTitle.startsWith("未来 24 小时"))
        assertNotNull(w.vsYesterday)
        w.days.forEach { assertTrue(it.lo <= it.hi) }
        println("${w.name} ${w.temp}° ${w.cond} kind=${w.kind} aqi=${w.aqi} tip=${w.tip}")
        println(w.hoursTitle)
        println(w.stats.joinToString { "${it.label}=${it.value}(${it.note})" })
        println(w.days.take(3).joinToString { "${it.name} ${it.date} ${it.lo}~${it.hi} ${it.cond} periods=${it.periods.size}" })
        println("sky=${w.sky}")
    }

    @Test
    fun survivesMissingAirAndNullFields() {
        val j = JSONObject(res("forecast_beijing.json"))
        // 模拟上游缺字段 / null
        j.getJSONObject("current").put("visibility", JSONObject.NULL).remove("pressure_msl")
        j.getJSONObject("hourly").remove("uv_index")
        j.getJSONObject("hourly").getJSONArray("temperature_2m").put(5, JSONObject.NULL)
        j.getJSONObject("daily").remove("sunrise")
        j.remove("minutely_15")
        val w = WeatherParser.build(city, j, null, null, null)
        assertNull(w.aqi)
        assertNull(w.sun)
        assertEquals(24, w.hours.size)
    }

    @Test
    fun minimalResponseDoesNotCrash() {
        val j = JSONObject("""{"current":{"time":"2026-12-12T08:30","temperature_2m":3.4,"weather_code":61,"is_day":1}}""")
        val w = WeatherParser.build(city, j, null, null, null)
        assertEquals(3, w.temp)
        assertEquals("rain", w.kind)
        assertTrue(w.hours.isEmpty())
        assertTrue(w.days.isEmpty())
    }

    @Test(expected = Exception::class)
    fun missingCurrentThrows() {
        WeatherParser.build(city, JSONObject("{}"), null, null, null)
    }

    @Test
    fun qwMinutelyBarsAndAlerts() {
        val qw = WeatherParser.parseQwMinutely(JSONObject("""{"code":"200","summary":"10分钟后开始下小雨","minutely":[{"fxTime":"2026-12-12T08:35+08:00","precip":"0.00","type":"rain"},{"fxTime":"2026-12-12T08:40+08:00","precip":"0.12","type":"rain"},{"fxTime":"2026-12-12T08:45+08:00","precip":"0.30","type":"rain"}]}"""))
        assertNotNull(qw)
        val al = WeatherParser.parseQwAlerts(JSONObject("""{"alerts":[{"id":"x1","headline":"北京市发布大风蓝色预警","eventType":{"name":"大风"},"color":{"code":"blue","red":30,"green":60,"blue":200,"alpha":1},"description":"阵风 7 级","instruction":"注意防范","senderName":"北京市气象台","expireTime":"2026-12-12T20:00+08:00","messageType":{"code":"alert"}},{"id":"x2","messageType":{"code":"cancel"}}]}"""))
        assertEquals(1, al.size)
        assertEquals("蓝色", al[0].level)
        assertEquals("2026-12-12 20:00", al[0].expire)
        val w = WeatherParser.build(city, JSONObject(res("forecast_beijing.json")), null, al, qw)
        assertEquals("和风天气", w.rainSrc)
        assertEquals(listOf(4, 24, 60), w.rainBars)
        assertTrue(w.tip.startsWith("北京市发布大风蓝色预警。"))
    }

    @Test
    fun batchAndSearch() {
        val m = WeatherParser.parseBatch(res("batch.json"), listOf("a", "b"))
        assertEquals(setOf("a", "b"), m.keys)
        val s = WeatherApi.parseSearch(res("search_hangzhou.json"))
        assertTrue(s.isNotEmpty())
        assertEquals("杭州", s[0].name)
        assertTrue(s[0].id.startsWith("g"))
    }

    @Test
    fun formatHelpers() {
        assertEquals(0, windScale(0.5)); assertEquals(3, windScale(15.0)); assertEquals(12, windScale(200.0))
        assertEquals("北风", windDir(359.0)); assertEquals("东风", windDir(90.0))
        assertEquals(-2, jsRound(-2.5)); assertEquals(3, jsRound(2.5))
        assertEquals("1.2", oneDecimal(1.23)); assertEquals("0", oneDecimal(0.0))
        assertEquals(50, Aqi.compute(mapOf("pm2_5" to 35.0)))
        assertEquals("优", Aqi.label(30))
        assertEquals("周六", weekdayOf("2026-12-12"))
        val gb = Sky.goldenBlueHours("2026-06-21", 28800, 39.9, 116.4)
        assertNotNull(gb.goldenPm)
        val e = Sky.solarElevation(WeatherParser.localIsoToMs("2026-06-21T12:15", 28800), 39.9, 116.4)
        assertTrue("noon elevation $e", e > 70)
        assertEquals("夏至", Astro.nextSolarTerm(WeatherParser.localIsoToMs("2026-06-19T12:00", 28800))?.name)
    }

    @Test
    fun backgroundSnapshotParses() {
        val s = WeatherFetcher.parse(JSONObject(res("forecast_beijing.json")), "北京")
        assertEquals("北京", s.name)
        assertEquals(13, s.hTemp.size)
        assertTrue(s.rain15.isNotEmpty())
        assertTrue(WeatherFetcher.aqiOf(res("air_beijing.json")) >= 0)
    }
}
