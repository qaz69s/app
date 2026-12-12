package com.tianse.weather.data

/** 收藏的城市。loc=true 表示“当前位置”。 */
data class City(
    val id: String,
    val name: String,
    val district: String,
    val lat: Double,
    val lon: Double,
    val loc: Boolean = false,
)

/** 设置（键名与原 Web 版 tianse-settings-v1 一致）。 */
data class Settings(
    val fx: Boolean = true,
    val notify: Boolean = false,
    val notifyTime: String = "07:30",
    val rainAlert: Boolean = false,
    val qwHost: String = "",
    val qwKey: String = "",
    val rainSrc: String = "qw",
    val dynIcon: Boolean = false,
) {
    val hasQw: Boolean get() = qwHost.isNotBlank() && qwKey.isNotBlank()
}

data class HourDetail(
    val cond: String,
    val feels: Int,
    val pop: Int,
    val mm: Double,
    val wind: String,
    val hum: Int,
    val uv: Int?,
    val aqi: Int?,
)

data class HourItem(
    val label: String,
    val temp: Int,
    val icon: String,
    val extra: String?,
    val pop: Int,
    val sun: String?,
    val sky: String,
    val d: HourDetail,
)

data class Period(val name: String, val temp: Int, val icon: String)

data class DayItem(
    val name: String,
    val date: String,
    val icon: String,
    val cond: String,
    val lo: Int,
    val hi: Int,
    val pop: Int,
    val mm: Double,
    val wind: String,
    val uv: Int?,
    val rise: String?,
    val set: String?,
    val hum: Int?,
    val aqi: Int?,
    val periods: List<Period>,
)

data class Stat(val label: String, val value: String, val note: String)

data class AqiHour(val label: String, val aqi: Int)

data class AqiDetail(
    val pm25: Int?, val pm10: Int?, val o3: Int?, val no2: Int?, val so2: Int?, val co: Double?,
    val primary: String,
    val hourly: List<AqiHour>,
)

data class WeatherAlert(
    val id: String,
    val title: String,
    val type: String,
    val color: Long,
    val level: String,
    val text: String,
    val sender: String,
    val expire: String,
)

data class Gust(val level: String, val dir: String, val speed: String, val angle: Double)

data class SunInfo(
    val rise: String, val set: String, val dayLen: String, val progress: Double,
    val uv: Double, val uvLabel: String,
    val moonName: String, val moonAge: Double, val moonIllum: Int,
)

data class Glow(val score: Int, val label: String, val time: String)

data class SkyInfo(
    val alt: Double,
    val phase: String,
    val blueAm: String?, val goldenAm: String?, val goldenPm: String?, val bluePm: String?,
    val dawn: Glow?, val dusk: Glow?,
    val strip: List<Pair<String, String>>,
)

data class LifeItem(val key: String, val name: String, val level: String, val good: Int, val detail: String)

/** 和风分钟级降水解析结果 */
data class QwMinutely(val summary: String, val precip: List<Double>, val snow: Boolean)

/** 城市列表里的简要天气 */
data class Brief(val temp: Int, val cond: String, val time: String, val kind: String)

/** 一个城市完整的展示数据（对应 Web 版 fetchWeather 的返回）。 */
data class CityWeather(
    val id: String,
    val name: String,
    val district: String,
    val kind: String,
    val time: String,
    val localIso: String,
    val temp: Int,
    val cond: String,
    val feels: Int,
    val hi: Int,
    val lo: Int,
    val tip: String,
    val tipIcon: String,
    val hours: List<HourItem>,
    val hoursTitle: String,
    val days: List<DayItem>,
    val stats: List<Stat>,
    val vsYesterday: String?,
    val aqi: Int? = null,
    val aqiLabel: String? = null,
    val aqiDetail: AqiDetail? = null,
    val rainBars: List<Int>? = null,
    val rainText: String? = null,
    val rainSrc: String? = null,
    val rainSlots: Int? = null,
    val gust: Gust? = null,
    val sun: SunInfo? = null,
    val sky: SkyInfo? = null,
    val life: List<LifeItem> = emptyList(),
    val alerts: List<WeatherAlert> = emptyList(),
    /** 当前 WMO 天气代码与昼夜，用于背景动画（云层 / 雷暴） */
    val code: Int = -1,
    val isDay: Boolean = true,
)
