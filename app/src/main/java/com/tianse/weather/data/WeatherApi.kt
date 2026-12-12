package com.tianse.weather.data

import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot

/** 所有网络接口（阻塞调用，需在 IO 线程）。 */
object WeatherApi {
    const val FORECAST_API = "https://api.open-meteo.com/v1/forecast"
    const val AIR_QUALITY_API = "https://air-quality-api.open-meteo.com/v1/air-quality"

    fun forecastUrl(lat: Double, lon: Double) =
        "$FORECAST_API?latitude=${c(lat)}&longitude=${c(lon)}&timezone=auto&forecast_days=15&past_days=1" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,is_day,weather_code,wind_speed_10m,wind_direction_10m,wind_gusts_10m,visibility,pressure_msl,dew_point_2m,cloud_cover,precipitation" +
            "&hourly=temperature_2m,apparent_temperature,relative_humidity_2m,precipitation,weather_code,is_day,wind_speed_10m,wind_direction_10m,precipitation_probability,visibility,uv_index,pressure_msl,cloud_cover,cloud_cover_low,cloud_cover_mid,cloud_cover_high" +
            "&minutely_15=precipitation&past_minutely_15=1&forecast_minutely_15=9" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,daylight_duration,uv_index_max,precipitation_probability_max,precipitation_sum,snowfall_sum,wind_speed_10m_max,wind_direction_10m_dominant"

    fun airUrl(lat: Double, lon: Double) =
        "$AIR_QUALITY_API?latitude=${c(lat)}&longitude=${c(lon)}&timezone=auto&forecast_days=5" +
            "&current=pm2_5,pm10,ozone,nitrogen_dioxide,sulphur_dioxide,carbon_monoxide" +
            "&hourly=pm2_5,pm10,ozone,nitrogen_dioxide,sulphur_dioxide,carbon_monoxide"

    private fun c(x: Double) = String.format(Locale.US, "%.4f", x)
    private fun c2(x: Double) = String.format(Locale.US, "%.2f", x)

    fun cleanHost(host: String) = host.trim().replace(Regex("^https?://"), "").replace(Regex("/+$"), "")

    fun fetchForecast(lat: Double, lon: Double): String = Http.get(forecastUrl(lat, lon))

    fun fetchAir(lat: Double, lon: Double): String? = try { Http.get(airUrl(lat, lon)) } catch (e: Exception) { null }

    /** 和风预警原始 JSON；失败返回 null（不影响主数据）。 */
    fun fetchQwAlertsRaw(lat: Double, lon: Double, host: String, key: String): String? = try {
        Http.get(
            "https://${cleanHost(host)}/weatheralert/v1/current/${c2(lat)}/${c2(lon)}?localTime=true&lang=zh",
            mapOf("X-QW-Api-Key" to key.trim()), 10000,
        )
    } catch (e: Exception) {
        null
    }

    /** 和风分钟级降水原始 JSON；失败返回 null。 */
    fun fetchQwMinutelyRaw(lat: Double, lon: Double, host: String, key: String): String? = try {
        Http.get(
            "https://${cleanHost(host)}/v7/minutely/5m?location=${c2(lon)},${c2(lat)}&lang=zh",
            mapOf("X-QW-Api-Key" to key.trim()), 10000,
        )
    } catch (e: Exception) {
        null
    }

    fun fetchCurrentBatch(cities: List<City>): Map<String, Brief> {
        if (cities.isEmpty()) return emptyMap()
        val lats = cities.joinToString(",") { c(it.lat) }
        val lons = cities.joinToString(",") { c(it.lon) }
        val body = Http.get("$FORECAST_API?latitude=$lats&longitude=$lons&current=temperature_2m,weather_code,is_day,wind_speed_10m,wind_gusts_10m&timezone=auto")
        return WeatherParser.parseBatch(body, cities.map { it.id })
    }

    /** Open-Meteo 城市搜索 */
    fun searchCities(q: String): List<City> {
        val u = q.trim()
        if (u.isEmpty()) return emptyList()
        val body = Http.get("https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(u, "UTF-8")}&count=12&language=zh&format=json", timeoutMs = 10000)
        return parseSearch(body)
    }

    fun parseSearch(body: String): List<City> {
        val arr = JSONObject(body).optJSONArray("results") ?: return emptyList()
        val out = ArrayList<City>()
        for (i in 0 until arr.length()) {
            val f = arr.optJSONObject(i) ?: continue
            val name = f.str("name") ?: continue
            val lat = f.num("latitude") ?: continue
            val lon = f.num("longitude") ?: continue
            val parts = listOfNotNull(f.str("admin1"), f.str("country")).filter { it.isNotEmpty() && it != name }.distinct()
            out.add(City("g${f.opt("id")}", name, parts.joinToString(" · ").ifEmpty { f.str("country") ?: "" }, lat, lon))
        }
        return out
    }

    data class Place(val name: String, val district: String)

    /** BigDataCloud 逆地理编码；失败返回坐标。 */
    fun reverseGeocode(lat: Double, lon: Double): Place = try {
        val a = JSONObject(Http.get("https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=$lat&longitude=$lon&localityLanguage=zh", timeoutMs = 8000))
        val city = a.str("city")?.takeIf { it.isNotEmpty() }
        val locality = a.str("locality")?.takeIf { it.isNotEmpty() }
        val sub = a.str("principalSubdivision")?.takeIf { it.isNotEmpty() }
        val f = city ?: locality ?: sub ?: "当前位置"
        val d = listOfNotNull(locality?.takeIf { it != f }, sub?.takeIf { it != f }).joinToString(" · ")
            .ifEmpty { a.str("countryName") ?: "" }
        Place(f, d)
    } catch (e: Exception) {
        Place("当前位置", "${c2(lat)}, ${c2(lon)}")
    }

    fun distanceKm(aLat: Double, aLon: Double, bLat: Double, bLon: Double) =
        hypot(aLat - bLat, (aLon - bLon) * cos(aLat * Math.PI / 180)) * 111
}
