package com.tianse.compass

import java.util.Calendar
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

/** 二十四山、八卦、玄空飞星、八宅 */
object FS {
    // 自子起，顺时针，每山 15°
    val MOUNTAINS = listOf(
        "子", "癸", "丑", "艮", "寅", "甲", "卯", "乙", "辰", "巽", "巳", "丙",
        "午", "丁", "未", "坤", "申", "庚", "酉", "辛", "戌", "乾", "亥", "壬",
    )
    // 八宫，自北起顺时针
    val GUA = listOf("坎", "艮", "震", "巽", "离", "坤", "兑", "乾")
    val GUA_SYM = listOf("☵", "☶", "☳", "☴", "☲", "☷", "☱", "☰")
    val DIR = listOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")
    val LOSHU = intArrayOf(1, 8, 3, 4, 9, 2, 7, 6)

    fun norm(d: Float) = ((d % 360f) + 360f) % 360f
    fun mountain(deg: Float) = floor((norm(deg) + 7.5f) / 15f).toInt() % 24
    /** 带 1° 回滞，避免边界来回跳 */
    fun mountain(deg: Float, prev: Int): Int {
        val m = mountain(deg)
        if (prev < 0 || m == prev) return m
        val center = prev * 15f
        val off = abs((norm(deg) - center + 540f) % 360f - 180f)
        return if (off < 8.5f) prev else m
    }

    fun dir8(deg: Float) = floor((norm(deg) + 22.5f) / 45f).toInt() % 8

    /** 山所属宫（0..7） */
    fun palace(m: Int) = ((m + 1) / 3) % 8

    /** 元龙：0 地元，1 天元，2 人元 */
    fun yuan(m: Int) = (m + 1) % 3

    /** 玄空阴阳：奇数宫地元为阳，偶数宫天人元为阳 */
    fun yang(m: Int): Boolean {
        val odd = LOSHU[palace(m)] % 2 == 1
        return if (yuan(m) == 0) odd else !odd
    }

    fun isGan(m: Int) = MOUNTAINS[m] in "甲乙丙丁庚辛壬癸"
    fun isGua(m: Int) = MOUNTAINS[m] in "乾坤艮巽"

    /** 宫号 → 宫位下标 */
    fun palaceOf(loshu: Int) = LOSHU.indexOf(loshu)

    /** 兼向 / 空亡 */
    fun note(deg: Float): String? {
        val d = norm(deg)
        val off = (d + 7.5f) % 15f
        val dist = min(off, 15f - off)
        val m = mountain(d)
        val other = if (off < 7.5f) (m + 23) % 24 else (m + 1) % 24
        return when {
            dist < 1.5f -> if (palace(m) != palace(other)) "大空亡" else "小空亡"
            dist < 4.5f -> "兼" + MOUNTAINS[other]
            else -> null
        }
    }

    // ---------- 玄空飞星 ----------

    fun wrap(n: Int) = ((n - 1) % 9 + 9) % 9 + 1

    /** 下标为宫号 1..9 */
    fun fly(center: Int, forward: Boolean) = IntArray(10) { p ->
        if (p == 0) 0 else wrap(if (forward) center + (p - 5) else center - (p - 5))
    }

    private fun mountainAt(loshu: Int, yuan: Int) = (palaceOf(loshu) * 3 + yuan - 1 + 24) % 24

    /** 立春前算上一年 */
    fun solarYear(c: Calendar = Calendar.getInstance()): Int {
        val y = c.get(Calendar.YEAR)
        val m = c.get(Calendar.MONTH)
        val d = c.get(Calendar.DAY_OF_MONTH)
        return if (m < Calendar.FEBRUARY || (m == Calendar.FEBRUARY && d < 4)) y - 1 else y
    }

    fun period(year: Int) = ((year - 1864) / 20) % 9 + 1
    fun yearStar(year: Int) = wrap(3 - (year - 2024))

    class Chart(
        val period: Int,
        val sit: Int,
        val face: Int,
        val yun: IntArray,
        val shan: IntArray,
        val xiang: IntArray,
        val nian: IntArray,
    ) {
        val sitP get() = LOSHU[palace(sit)]
        val faceP get() = LOSHU[palace(face)]
        val pattern: String
            get() = when {
                shan[sitP] == period && xiang[faceP] == period -> "旺山旺向"
                shan[faceP] == period && xiang[sitP] == period -> "上山下水"
                shan[faceP] == period && xiang[faceP] == period -> "双星到向"
                shan[sitP] == period && xiang[sitP] == period -> "双星到坐"
                else -> ""
            }
    }

    fun chart(faceDeg: Float, year: Int = solarYear()): Chart {
        val per = period(year)
        val face = mountain(faceDeg)
        val sit = (face + 12) % 24
        val yun = fly(per, true)
        val s = yun[LOSHU[palace(sit)]]
        val x = yun[LOSHU[palace(face)]]
        fun fwd(star: Int, m: Int) = if (star == 5) yang(m) else yang(mountainAt(star, yuan(m)))
        return Chart(per, sit, face, yun, fly(s, fwd(s, sit)), fly(x, fwd(x, face)), fly(yearStar(year), true))
    }

    val STAR_NAME = listOf("", "一白", "二黑", "三碧", "四绿", "五黄", "六白", "七赤", "八白", "九紫")
    val STAR_MEAN = listOf("", "桃花·人缘", "病符", "是非", "文昌", "灾煞", "偏财·贵人", "口舌·破财", "正财", "喜庆")

    // ---------- 八宅 ----------

    /** [宅卦][方位] */
    private val BAZHAI = arrayOf(
        arrayOf("伏位", "五鬼", "天医", "生气", "延年", "绝命", "祸害", "六煞"), // 坎
        arrayOf("五鬼", "伏位", "六煞", "绝命", "祸害", "生气", "延年", "天医"), // 艮
        arrayOf("天医", "六煞", "伏位", "延年", "生气", "祸害", "绝命", "五鬼"), // 震
        arrayOf("生气", "绝命", "延年", "伏位", "天医", "五鬼", "六煞", "祸害"), // 巽
        arrayOf("延年", "祸害", "生气", "天医", "伏位", "六煞", "五鬼", "绝命"), // 离
        arrayOf("绝命", "生气", "祸害", "五鬼", "六煞", "伏位", "天医", "延年"), // 坤
        arrayOf("祸害", "延年", "绝命", "六煞", "五鬼", "天医", "伏位", "生气"), // 兑
        arrayOf("六煞", "天医", "五鬼", "祸害", "绝命", "延年", "生气", "伏位"), // 乾
    )
    val BAZHAI_MEAN = mapOf(
        "生气" to "旺财", "天医" to "健康", "延年" to "感情", "伏位" to "安稳",
        "绝命" to "大凶", "五鬼" to "是非", "六煞" to "烂桃花", "祸害" to "病痛",
    )

    fun bazhai(zhai: Int, dir: Int) = BAZHAI[zhai][dir]
    fun good(star: String) = star in setOf("生气", "天医", "延年", "伏位")
    fun eastGroup(zhai: Int) = zhai in setOf(0, 2, 3, 4)
}
