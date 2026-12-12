package com.tianse.weather.data

/** 生活指数（规则估算）。good: 0 好 / 1 一般 / 2 差 */
object LifeIndex {
    data class Input(
        val feels: Int, val hi: Int, val lo: Int, val hum: Int, val windLv: Int, val uv: Double,
        val vis: Double, val aqi: Int?, val pop12: Int, val wetNow: Boolean, val snow: Boolean,
        val storm: Boolean, val rain3: Boolean,
    )

    fun compute(o: Input): List<LifeItem> {
        val u = ArrayList<LifeItem>()
        val a = o.feels
        val (f, d) = when {
            a >= 28 -> "短袖" to "短袖短裤,注意防暑补水"
            a >= 23 -> "短袖" to "短袖或薄衬衫,早晚可带件薄外套"
            a >= 18 -> "长袖" to "长袖 T 恤、衬衫,或加件薄外套"
            a >= 12 -> "外套" to "夹克、风衣或薄毛衣"
            a >= 5 -> "毛衣" to "毛衣加厚外套,早晚注意保暖"
            a >= -5 -> "棉服" to "棉服或羽绒服,戴围巾"
            else -> "羽绒" to "厚羽绒服、帽子手套,尽量少在户外久留"
        }
        u.add(LifeItem("wear", "穿衣", f, 1,
            "体感 $a°。$d" + (if (o.hi - o.lo >= 10) ";今天温差 ${o.hi - o.lo}°,洋葱式穿搭最稳" else "") + "。"))
        u.add(
            when {
                o.pop12 >= 60 || o.wetNow -> LifeItem("umb", "雨伞", "要带", 2, "未来 12 小时降水概率最高 ${o.pop12}%,出门一定带伞。")
                o.pop12 >= 30 -> LifeItem("umb", "雨伞", "备一把", 1, "未来 12 小时降水概率最高 ${o.pop12}%,包里放把折叠伞。")
                else -> LifeItem("umb", "雨伞", "不用带", 0, "未来 12 小时降水概率不超过 ${o.pop12}%。")
            }
        )
        val aqi = o.aqi ?: 0
        val bad = o.wetNow || o.storm || aqi > 150 || a >= 34 || a <= -8 || o.windLv >= 6
        val meh = aqi > 100 || a >= 30 || a <= 0 || o.windLv >= 4
        u.add(LifeItem("sport", "运动", if (bad) "不宜" else if (meh) "较适宜" else "适宜", if (bad) 2 else if (meh) 1 else 0,
            if (bad) "天气条件不好,建议改在室内运动。" else if (meh) "可以运动,注意强度和防护,别太久。" else "天气条件不错,适合户外跑步、骑行。"))
        val carBad = o.rain3 || o.snow
        val carMeh = aqi > 150 || o.windLv >= 5
        u.add(LifeItem("car", "洗车", if (carBad) "不宜" else if (carMeh) "较不宜" else "适宜", if (carBad) 2 else if (carMeh) 1 else 0,
            when {
                o.rain3 -> "未来三天内有雨,洗了容易白洗。"
                o.snow -> "有雪,路面泥水多。"
                carMeh -> "风大或灰尘多,车很快又会脏。"
                else -> "近三天无雨,适合洗车。"
            }))
        val g = o.wetNow || o.pop12 >= 50 || o.hum >= 88
        val c = !g && o.uv >= 3 && o.hum < 65
        u.add(LifeItem("dry", "晾晒", if (g) "不宜" else if (c) "极适宜" else "适宜", if (g) 2 else if (c) 0 else 1,
            if (g) "湿度大或有降水,衣物不容易干,建议室内晾或烘干。" else if (c) "阳光好、空气干,适合晒被子。" else "可以晾晒,干得会慢一些。"))
        val e = o.hi - o.lo
        val s = if (e >= 10 || a <= 0) 2 else if (e >= 7 || a <= 8) 1 else 0
        u.add(LifeItem("cold", "感冒", listOf("少发", "较易发", "易发")[s], s,
            if (s > 0) (if (e >= 7) "今天温差 $e°," else "") + "体感偏凉,注意增减衣物,多喝热水。" else "天气舒适,感冒风险低。"))
        val n = o.uv
        u.add(LifeItem("uv", "防晒", if (n >= 8) "极强" else if (n >= 6) "强" else if (n >= 3) "中等" else "弱",
            if (n >= 6) 2 else if (n >= 3) 1 else 0,
            if (n >= 6) "紫外线最高 ${jsRound(n)},SPF30+ 防晒,戴帽子墨镜。" else if (n >= 3) "紫外线最高 ${jsRound(n)},户外超过 1 小时涂防晒。" else "紫外线弱,无需特别防晒。"))
        val p = if (o.storm || o.snow || o.vis < 1000) 2 else if (o.wetNow || o.vis < 5000 || o.windLv >= 6) 1 else 0
        u.add(LifeItem("traffic", "交通", listOf("良好", "较差", "很差")[p], p,
            when (p) {
                2 -> "雨雪或低能见度,开车减速、保持车距,尽量错峰出行。"
                1 -> "路面湿滑或视线一般,注意行车安全。"
                else -> "天气对出行影响不大。"
            }))
        return u
    }
}
