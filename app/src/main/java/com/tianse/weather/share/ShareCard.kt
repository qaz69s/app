package com.tianse.weather.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.tianse.weather.data.CityWeather
import com.tianse.weather.ui.Palette
import com.tianse.weather.ui.WeatherIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

/** 生成 1080×1440 分享图并调起系统分享（对应 share.js renderShareCard）。 */
object ShareCard {

    suspend fun share(ctx: Context, c: CityWeather, t: Palette): Boolean = try {
        val file = withContext(Dispatchers.Default) {
            val bmp = render(c, t)
            val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
            val f = File(dir, "tianse-weather.png")
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
            f
        }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
        val text = "${c.name} ${c.cond} ${c.temp}°,${c.lo}°~${c.hi}°。${c.tip}"
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, "分享天气").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Throwable) {
        false
    }

    private fun drawIcon(cv: Canvas, name: String, color: Int, x: Float, y: Float, size: Float) {
        val s = size / 24f
        val m = Matrix().apply { setScale(s, s); postTranslate(x, y) }
        for ((p, w) in WeatherIcons.paths(name)) {
            val ap = android.graphics.Path(p.asAndroidPath()).apply { transform(m) }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; this.color = color; strokeWidth = (w ?: 1.7f) * s
                strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            }
            cv.drawPath(ap, paint)
        }
    }

    private fun wrap(p: Paint, text: String, maxW: Float): List<String> {
        val out = ArrayList<String>()
        var line = ""
        for (ch in text) {
            if (p.measureText(line + ch) > maxW && line.isNotEmpty()) { out.add(line); line = ch.toString() } else line += ch
        }
        if (line.isNotEmpty()) out.add(line)
        return out
    }

    fun render(o: CityWeather, u: Palette): Bitmap {
        val W = 1080; val H = 1440
        val b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val g = Canvas(b)
        val tx = u.tx.toArgb(); val mu = u.mu.toArgb(); val ac = u.ac.toArgb(); val ln = u.ln.toArgb()
        val bgP = Paint().apply { shader = LinearGradient(0f, 0f, 0f, H.toFloat(), u.bg1.toArgb(), u.bg2.toArgb(), Shader.TileMode.CLAMP) }
        g.drawRect(0f, 0f, W.toFloat(), H.toFloat(), bgP)
        val glow = Paint().apply { shader = RadialGradient(960f, 140f, 520f, intArrayOf(0x59FFF0C8, 0x00FFF0C8), null, Shader.TileMode.CLAMP) }
        g.drawRect(0f, 0f, W.toFloat(), H.toFloat(), glow)

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        fun font(weight: Int, size: Float, color: Int) {
            p.textSize = size; p.color = color
            p.typeface = if (android.os.Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, weight, false)
            else if (weight >= 600) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            p.textAlign = Paint.Align.LEFT
        }
        font(500, 36f, mu)
        g.drawText(if (o.district.isNotEmpty()) "${o.name} · ${o.district}" else o.name, 84f, 150f, p)
        val now = Calendar.getInstance()
        val wd = listOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")[now.get(Calendar.DAY_OF_WEEK) - 1]
        font(400, 30f, mu)
        g.drawText("${now.get(Calendar.MONTH) + 1}月${now.get(Calendar.DAY_OF_MONTH)}日 $wd ${o.time}", 84f, 200f, p)
        font(200, 300f, tx)
        g.drawText(o.temp.toString(), 72f, 500f, p)
        val tw = p.measureText(o.temp.toString())
        font(300, 110f, ac)
        g.drawText("°", 84f + tw - 4f, 400f, p)
        drawIcon(g, o.tipIcon, ac, 776f, 260f, 220f)
        font(600, 56f, tx)
        g.drawText(o.cond, 84f, 590f, p)
        font(400, 34f, mu)
        g.drawText("体感 ${o.feels}° · 最高 ${o.hi}° · 最低 ${o.lo}°", 84f, 645f, p)
        font(400, 34f, tx)
        val lines = wrap(p, o.tip, 912f).take(3)
        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ln; strokeWidth = 2f }
        g.drawLine(84f, 700f, 996f, 700f, lp)
        lines.forEachIndexed { i, l -> g.drawText(l, 84f, 760f + i * 50, p) }
        var y = 760f + lines.size * 50 + 10
        g.drawLine(84f, y, 996f, y, lp)
        y += 70
        val step = if (o.hours.size > 12) 2 else 1
        val hours = o.hours.filterIndexed { i, _ -> i % step == 0 }.take(6)
        if (hours.isNotEmpty()) {
            val colW = 912f / hours.size
            hours.forEachIndexed { i, h ->
                val cx = 84 + colW * i + colW / 2
                font(400, 28f, mu); p.textAlign = Paint.Align.CENTER
                g.drawText(if (h.label == "明天") "0时" else h.label, cx, y, p)
                drawIcon(g, h.icon, tx, cx - 26, y + 20, 52f)
                font(500, 36f, tx); p.textAlign = Paint.Align.CENTER
                g.drawText("${h.temp}°", cx, y + 120, p)
            }
        }
        y += 170
        val days = o.days.take(5)
        if (days.isNotEmpty()) {
            val mn = days.minOf { it.lo }; val mx = days.maxOf { it.hi }; val span = maxOf(mx - mn, 1).toFloat()
            val barX = 314f; val barW = 482f
            days.forEachIndexed { i, d ->
                val yy = y + i * 68
                font(if (i == 0) 600 else 400, 34f, if (i == 0) ac else tx)
                g.drawText(d.name, 84f, yy, p)
                drawIcon(g, d.icon, tx, 204f, yy - 36, 44f)
                val rp = Paint().apply { color = ln }
                g.drawRect(barX, yy - 16, barX + barW, yy - 8, rp)
                rp.color = ac
                val l = barX + (d.lo - mn) / span * barW
                g.drawRect(l, yy - 16, l + maxOf((d.hi - d.lo) / span * barW, 10f), yy - 8, rp)
                font(400, 32f, tx); p.textAlign = Paint.Align.RIGHT
                g.drawText("${d.lo}° / ${d.hi}°", 996f, yy, p)
            }
        }
        font(400, 26f, mu)
        g.drawText("天色天气 · 数据 Open-Meteo", 84f, 1380f, p)
        return b
    }
}
