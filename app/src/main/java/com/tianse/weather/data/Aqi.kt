package com.tianse.weather.data

/** 国标 HJ 633 空气质量指数换算。 */
object Aqi {
    val BREAKS = doubleArrayOf(0.0, 50.0, 100.0, 150.0, 200.0, 300.0, 400.0, 500.0)

    /** 污染物 key -> 浓度断点；CO 单位 mg/m³（Open-Meteo 给 μg/m³，需 /1000）。 */
    val POLLUTANT_BREAKS: LinkedHashMap<String, DoubleArray> = linkedMapOf(
        "pm2_5" to doubleArrayOf(0.0, 35.0, 75.0, 115.0, 150.0, 250.0, 350.0, 500.0),
        "pm10" to doubleArrayOf(0.0, 50.0, 150.0, 250.0, 350.0, 420.0, 500.0, 600.0),
        "ozone" to doubleArrayOf(0.0, 160.0, 200.0, 300.0, 400.0, 800.0, 1000.0, 1200.0),
        "nitrogen_dioxide" to doubleArrayOf(0.0, 100.0, 200.0, 700.0, 1200.0, 2340.0, 3090.0, 3840.0),
        "sulphur_dioxide" to doubleArrayOf(0.0, 150.0, 500.0, 650.0, 800.0, 1600.0, 2100.0, 2620.0),
        "carbon_monoxide" to doubleArrayOf(0.0, 5.0, 10.0, 35.0, 60.0, 90.0, 120.0, 150.0),
    )

    val DISPLAY = mapOf(
        "pm2_5" to "PM2.5", "pm10" to "PM10", "ozone" to "O₃",
        "nitrogen_dioxide" to "NO₂", "sulphur_dioxide" to "SO₂", "carbon_monoxide" to "CO",
    )

    fun subIndex(bp: DoubleArray, v: Double): Double {
        if (!(v >= 0)) return 0.0
        for (a in 1 until bp.size) {
            if (v <= bp[a]) {
                return (BREAKS[a] - BREAKS[a - 1]) / (bp[a] - bp[a - 1]) * (v - bp[a - 1]) + BREAKS[a - 1]
            }
        }
        return 500.0
    }

    /** values: 污染物 key -> 浓度 (null 表示缺失) */
    fun compute(values: Map<String, Double?>): Int {
        var u = 0.0
        for ((k, bp) in POLLUTANT_BREAKS) {
            var f = values[k] ?: continue
            if (k == "carbon_monoxide") f /= 1000.0
            u = maxOf(u, subIndex(bp, f))
        }
        return jsRound(u)
    }

    fun label(a: Int) = when {
        a <= 50 -> "优"; a <= 100 -> "良"; a <= 150 -> "轻度污染"; a <= 200 -> "中度污染"; a <= 300 -> "重度污染"; else -> "严重污染"
    }

    fun shortLabel(a: Int) = when {
        a <= 50 -> "优"; a <= 100 -> "良"; a <= 150 -> "轻度"; a <= 200 -> "中度"; a <= 300 -> "重度"; else -> "严重"
    }

    val COLORS = longArrayOf(0xFF7ED3A0, 0xFFE8D96B, 0xFFF0A45A, 0xFFE0675A, 0xFFA0508C, 0xFF6B2A40)

    fun colorIndex(a: Int) = when {
        a <= 50 -> 0; a <= 100 -> 1; a <= 150 -> 2; a <= 200 -> 3; a <= 300 -> 4; else -> 5
    }

    fun color(a: Int): Long = COLORS[colorIndex(a)]
}
