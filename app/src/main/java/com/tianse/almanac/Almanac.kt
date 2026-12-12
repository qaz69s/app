package com.tianse.almanac

import com.nlf.calendar.Lunar
import com.nlf.calendar.LunarYear
import com.nlf.calendar.Solar
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** 黄历计算：逐字段对应 1.1.3 版里的 lunar-javascript 调用，改用 Java 版 cn.6tail:lunar。 */
object Almanac {
    val WEEK = listOf("日", "一", "二", "三", "四", "五", "六")
    val ZHI = listOf("子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥")

    /** 月历格子里会高亮显示的节日 */
    val HOT_FESTIVALS = setOf(
        "春节", "元宵节", "端午节", "七夕节", "中秋节", "重阳节", "除夕", "腊八节", "元旦节", "劳动节",
        "国庆节", "情人节", "妇女节", "植树节", "儿童节", "青年节", "建党节", "建军节", "教师节", "平安夜",
        "圣诞节", "母亲节", "父亲节", "中元节", "寒衣节", "小年", "龙头节", "清明节",
    )

    fun pad(n: Int) = n.toString().padStart(2, '0')
    fun key(y: Int, m: Int, d: Int) = "$y-${pad(m)}-${pad(d)}"

    data class Ymd(val y: Int, val m: Int, val d: Int) {
        val key get() = key(y, m, d)
        fun plusDays(n: Int): Ymd {
            val c = Calendar.getInstance(); c.clear(); c.set(y, m - 1, d); c.add(Calendar.DAY_OF_MONTH, n)
            return of(c)
        }
        fun dayOfWeek(): Int { // 0=周日
            val c = Calendar.getInstance(); c.clear(); c.set(y, m - 1, d)
            return c.get(Calendar.DAY_OF_WEEK) - 1
        }
        companion object {
            fun of(c: Calendar) = Ymd(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
            fun today() = of(Calendar.getInstance())
            fun parse(s: String): Ymd { val p = s.split("-").map { it.toInt() }; return Ymd(p[0], p[1], p[2]) }
        }
    }

    private fun lunarMD(l: Lunar) = (if (l.month < 0) "闰" else "") + l.monthInChinese + "月" + l.dayInChinese

    // ---------- 月历格子 ----------
    data class Cell(val y: Int, val m: Int, val d: Int, val sub: String, val hot: Boolean, val hol: String?, val other: Boolean = false)

    private fun shortName(s: String) = (if (s.length >= 3) s.removeSuffix("节") else s).take(3)

    fun cell(y: Int, m: Int, d: Int): Cell {
        val s = Solar.fromYmd(y, m, d)
        val l = s.lunar
        val fest = (l.festivals + s.festivals).filter { it in HOT_FESTIVALS || (it + "节") in HOT_FESTIVALS }
        val jq = l.jieQi
        val sub: String
        var hot = false
        when {
            fest.isNotEmpty() -> { sub = shortName(fest[0]); hot = true }
            jq.isNotEmpty() -> { sub = jq; hot = true }
            l.day == 1 -> sub = (if (l.month < 0) "闰" else "") + l.monthInChinese + "月"
            else -> sub = l.dayInChinese
        }
        val h = Holidays.get(y, m, d)
        return Cell(y, m, d, sub, hot, h?.let { if (it.work) "班" else "休" })
    }

    private val gridCache = object : java.util.LinkedHashMap<String, List<Cell>>(64, .75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, List<Cell>>?) = size > 48
    }
    /** 月历格子带缓存：农历/节日计算较重，翻月时先查缓存，邻近月份后台预算好 */
    fun monthGrid(y: Int, m: Int, monFirst: Boolean, hv: Int = 0): List<Cell> {
        val k = "$y-$m-$monFirst-$hv"
        synchronized(gridCache) { gridCache[k] }?.let { return it }
        val g = buildGrid(y, m, monFirst)
        synchronized(gridCache) { gridCache[k] = g }
        return g
    }
    fun hasGrid(y: Int, m: Int, monFirst: Boolean, hv: Int) = synchronized(gridCache) { gridCache.containsKey("$y-$m-$monFirst-$hv") }

    private fun buildGrid(y: Int, m: Int, monFirst: Boolean): List<Cell> {
        val first = Ymd(y, m, 1).dayOfWeek()
        val lead = if (monFirst) (first + 6) % 7 else first
        val start = Ymd(y, m, 1).plusDays(-lead)
        val c = Calendar.getInstance(); c.clear(); c.set(y, m - 1, 1)
        val days = c.getActualMaximum(Calendar.DAY_OF_MONTH)
        // 固定 6 行：翻月时卡片高度不变，下面的内容不会上下跳
        val rows = 6
        return (0 until rows * 7).map { i ->
            val t = start.plusDays(i)
            cell(t.y, t.m, t.d).copy(other = t.m != m)
        }
    }

    // ---------- 当天详情 ----------
    data class TimeInfo(
        val zhi: String, val gz: String, val range: String, val luck: String, val tianshen: String,
        val chong: String, val sha: String, val yi: List<String>, val ji: List<String>,
    )

    data class JQ(val name: String, val ymd: String)

    data class Day(
        val y: Int, val m: Int, val d: Int, val week: String, val lunarMD: String, val lunarYear: String,
        val yearGZ: String, val monthGZ: String, val dayGZ: String, val animal: String,
        val yi: List<String>, val ji: List<String>, val tai: String, val cai: String, val xi: String, val fu: String,
        val yang: String, val yin: String, val chongAnimal: String, val sha: String, val dayNaYin: String,
        val yearNaYin: String, val tianshen: String, val tianshenType: String, val zhixing: String, val xiu: String,
        val xiuLuck: String, val zheng: String, val xiuAnimal: String, val pzGan: String, val pzZhi: String,
        val jishen: List<String>, val xiongsha: List<String>, val jieqi: String, val festivals: List<String>,
        val holiday: Holidays.H?, val prevJQ: JQ, val nextJQ: JQ, val wuhou: String, val hou: String,
        val shujiu: String, val fu3: String, val yuexiang: String, val xingzuo: String, val times: List<TimeInfo>,
    )

    fun day(y: Int, m: Int, d: Int): Day {
        val s = Solar.fromYmd(y, m, d)
        val l = s.lunar
        val prev = l.getPrevJieQi(true)
        val next = l.getNextJieQi(true)
        val times = l.times.take(12).mapIndexed { i, t ->
            TimeInfo(
                zhi = ZHI[i], gz = t.ganZhi,
                range = if (i == 0) "23-01" else "${pad(i * 2 - 1)}-${pad(i * 2 + 1)}",
                luck = t.tianShenLuck, tianshen = t.tianShen, chong = t.chongShengXiao, sha = t.sha,
                yi = t.yi, ji = t.ji,
            )
        }
        return Day(
            y = y, m = m, d = d, week = WEEK[s.week], lunarMD = lunarMD(l),
            lunarYear = "${l.yearInGanZhi}${l.yearShengXiao}年",
            yearGZ = l.yearInGanZhi, monthGZ = l.monthInGanZhi, dayGZ = l.dayInGanZhi, animal = l.yearShengXiao,
            yi = l.dayYi, ji = l.dayJi, tai = l.dayPositionTai,
            cai = l.dayPositionCaiDesc, xi = l.dayPositionXiDesc, fu = l.dayPositionFuDesc,
            yang = l.dayPositionYangGuiDesc, yin = l.dayPositionYinGuiDesc,
            chongAnimal = l.dayChongShengXiao, sha = l.daySha, dayNaYin = l.dayNaYin, yearNaYin = l.yearNaYin,
            tianshen = l.dayTianShen, tianshenType = l.dayTianShenType, zhixing = l.zhiXing,
            xiu = l.xiu, xiuLuck = l.xiuLuck, zheng = l.zheng, xiuAnimal = l.animal,
            pzGan = l.pengZuGan, pzZhi = l.pengZuZhi, jishen = l.dayJiShen, xiongsha = l.dayXiongSha,
            jieqi = l.jieQi,
            festivals = l.festivals + s.festivals + l.otherFestivals + s.otherFestivals,
            holiday = Holidays.get(y, m, d),
            prevJQ = JQ(prev.name, prev.solar.toYmd()), nextJQ = JQ(next.name, next.solar.toYmd()),
            wuhou = l.wuHou, hou = l.hou,
            shujiu = l.shuJiu?.toString() ?: "", fu3 = l.fu?.toString() ?: "",
            yuexiang = l.yueXiang, xingzuo = s.xingZuo + "座", times = times,
        )
    }

    /** 两个 yyyy-MM-dd 之间相差的天数 */
    fun daysBetween(a: String, b: String): Int {
        val x = Ymd.parse(a); val z = Ymd.parse(b)
        val c1 = Calendar.getInstance(); c1.clear(); c1.set(x.y, x.m - 1, x.d)
        val c2 = Calendar.getInstance(); c2.clear(); c2.set(z.y, z.m - 1, z.d)
        return ((c2.timeInMillis - c1.timeInMillis) / 86_400_000.0).roundToInt()
    }

    // ---------- 择吉日 ----------
    /** 显示名 → 黄历用语 */
    val PICKS = listOf(
        "嫁娶" to "嫁娶", "搬家" to "移徙", "入宅" to "入宅", "开业" to "开市", "出行" to "出行", "动土" to "动土",
        "装修" to "修造", "签约" to "交易", "订婚" to "订盟", "安床" to "安床", "祭祀" to "祭祀", "理发" to "理发",
        "求医" to "求医", "纳财" to "纳财", "入学" to "入学", "安葬" to "安葬",
    )

    data class GoodDay(val y: Int, val m: Int, val d: Int, val week: String, val lunar: String, val gz: String, val luck: String, val chong: String)

    fun goodDays(from: Ymd, days: Int, what: String): List<GoodDay> = (0 until days).mapNotNull { i ->
        val t = from.plusDays(i)
        val s = Solar.fromYmd(t.y, t.m, t.d)
        val l = s.lunar
        if (what in l.dayYi) GoodDay(
            s.year, s.month, s.day, WEEK[s.week], "${l.monthInChinese}月${l.dayInChinese}",
            l.dayInGanZhi, l.dayTianShenType, "冲${l.dayChongShengXiao}",
        ) else null
    }

    // ---------- 查日子：年 / 月 / 日 选项 ----------
    private val LUNAR_MONTH = listOf("正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "腊")
    private val NUM = listOf("", "一", "二", "三", "四", "五", "六", "七", "八", "九", "十")
    val LUNAR_DAYS: List<String> = (1..30).map { d ->
        when {
            d <= 10 -> "初" + NUM[d]
            d < 20 -> "十" + NUM[d - 10]
            d == 20 -> "二十"
            d < 30 -> "廿" + NUM[d - 20]
            else -> "三十"
        }
    }

    fun monthOptions(lunar: Boolean, year: Int): List<Pair<Int, String>> =
        if (lunar) LunarYear.fromYear(year).monthsInYear.map {
            it.month to ((if (it.month < 0) "闰" else "") + LUNAR_MONTH[abs(it.month) - 1] + "月")
        } else (1..12).map { it to "${it}月" }

    fun dayCount(lunar: Boolean, year: Int, month: Int): Int =
        if (!lunar) {
            val c = Calendar.getInstance(); c.clear(); c.set(year, month - 1, 1); c.getActualMaximum(Calendar.DAY_OF_MONTH)
        } else LunarYear.fromYear(year).monthsInYear.firstOrNull { it.month == month }?.dayCount ?: 30

    fun solarToLunar(y: Int, m: Int, d: Int): Ymd { val l = Solar.fromYmd(y, m, d).lunar; return Ymd(l.year, l.month, l.day) }
    fun lunarToSolar(y: Int, m: Int, d: Int): Ymd { val s = Lunar.fromYmd(y, m, d).solar; return Ymd(s.year, s.month, s.day) }

    // ---------- 桌面小组件用的当日摘要 ----------
    data class Brief(val l: String, val g: String, val yi: String, val ji: String, val c: String, val f: String)

    fun brief(t: Ymd): Brief {
        val s = Solar.fromYmd(t.y, t.m, t.d)
        val l = s.lunar
        val f = l.jieQi.ifEmpty { (l.festivals + s.festivals).firstOrNull { it in HOT_FESTIVALS } ?: "" }
        return Brief(
            l = lunarMD(l),
            g = "${l.yearInGanZhi}${l.yearShengXiao}年 ${l.monthInGanZhi}月 ${l.dayInGanZhi}日",
            yi = l.dayYi.take(6).joinToString(" "),
            ji = l.dayJi.take(6).joinToString(" "),
            c = "冲${l.dayChongShengXiao} 煞${l.daySha}",
            f = f,
        )
    }
}
