package com.tianse.jumprope

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/** 分享卡片所需数据 */
data class ShareInfo(val today: Int, val streak: Int, val week: IntArray, val newBest: Boolean)

/** 成绩卡片：生成、分享、保存 */
object Share {
    const val W = 1080
    const val H = 1440

    fun text(r: Record) =
        "我刚跳绳 ${r.count} 次，用时 ${mmss(r.sec)}，平均 ${r.pace} 次/分，约 ${"%.0f".format(r.kcal)} 千卡。—— 天色跳绳"

    fun send(ctx: Context, bmp: Bitmap, r: Record) {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "jump.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".share", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text(r))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "分享成绩").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** 存到相册 Pictures/天色跳绳（Android 10+） */
    fun save(ctx: Context, bmp: Bitmap): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        return runCatching {
            val v = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "jump_${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/天色跳绳")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)!!
            ctx.contentResolver.openOutputStream(uri)!!.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            true
        }.getOrDefault(false)
    }

    fun card(r: Record, info: ShareInfo): Bitmap {
        val b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val w = W.toFloat(); val h = H.toFloat()
        val gold = Color.parseColor("#FFD58A")
        val amber = Color.parseColor("#FF9A5C")
        val ink = Color.parseColor("#F5F1E8")
        val dim = Color.parseColor("#A3ABD3")
        val mint = Color.parseColor("#7BE0C3")

        // 背景
        c.drawRect(0f, 0f, w, h, Paint().apply {
            shader = LinearGradient(0f, 0f, w * 0.4f, h,
                intArrayOf(Color.parseColor("#2E3486"), Color.parseColor("#151A4A"), Color.parseColor("#0A0D24")),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        })
        fun glow(x: Float, y: Float, r0: Float, col: Int) = c.drawCircle(x, y, r0, Paint().apply {
            shader = RadialGradient(x, y, r0, col, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        glow(w * 0.9f, h * 0.1f, 520f, Color.argb(90, 255, 180, 100))
        glow(w * 0.05f, h * 0.75f, 480f, Color.argb(60, 123, 224, 195))
        // 星点
        val star = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255) }
        val rnd = java.util.Random(r.time)
        repeat(40) { c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.5f, 1.5f + rnd.nextFloat() * 2.5f, star) }

        fun p(size: Float, color: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size; this.color = color; textAlign = align
                typeface = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
            }

        // 顶部
        c.drawText("天色跳绳", 80f, 150f, p(60f, gold, true))
        c.drawText(SimpleDateFormat("yyyy.MM.dd  HH:mm", Locale.CHINA).format(r.time) + "  周" + Stats.weekday(r.time),
            80f, 212f, p(34f, dim))
        if (info.newBest) {
            val bp = p(36f, Color.parseColor("#1A1440"), true, Paint.Align.CENTER)
            val bw = 230f; val x = w - 80f - bw
            c.drawRoundRect(RectF(x, 110f, x + bw, 180f), 35f, 35f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(x, 0f, x + bw, 0f, gold, amber, Shader.TileMode.CLAMP)
            })
            c.drawText("新纪录", x + bw / 2 + 22f, 158f, bp)
            star(c, x + 52f, 145f, 20f, bp.color)
        }

        // 计数环
        val cx = w / 2; val cy = 560f; val rr = 270f; val sw = 34f
        val ring = RectF(cx - rr, cy - rr, cx + rr, cy + rr)
        c.drawArc(ring, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = sw; color = Color.argb(40, 255, 255, 255)
        })
        val sweep = (r.pace / 200f).coerceIn(0.08f, 1f) * 360f
        val sg = SweepGradient(cx, cy, intArrayOf(gold, amber, gold), floatArrayOf(0f, 0.5f, 1f))
        sg.setLocalMatrix(Matrix().apply { setRotate(-90f, cx, cy) })
        val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND; shader = sg
        }
        c.drawArc(ring, -90f, sweep, false, Paint(arc).apply {
            maskFilter = BlurMaskFilter(30f, BlurMaskFilter.Blur.NORMAL); alpha = 150
        })
        c.drawArc(ring, -90f, sweep, false, arc)
        val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60, 255, 255, 255); strokeWidth = 3f }
        for (i in 0 until 60) {
            val a = Math.toRadians(i * 6.0)
            val r1 = rr - sw - 14f; val r2 = r1 - if (i % 5 == 0) 22f else 10f
            c.drawLine(cx + (r1 * sin(a)).toFloat(), cy - (r1 * cos(a)).toFloat(),
                cx + (r2 * sin(a)).toFloat(), cy - (r2 * cos(a)).toFloat(), tick)
        }
        val big = p(if (r.count >= 1000) 170f else 210f, ink, true, Paint.Align.CENTER)
        c.drawText(r.count.toString(), cx, cy + 60f, big)
        c.drawText("次", cx, cy + 135f, p(46f, gold, false, Paint.Align.CENTER))

        // 数据格
        val items = listOf(
            "用时" to mmss(r.sec), "平均" to "${r.pace}/分",
            "最快" to "${r.best}/分", "消耗" to "${"%.0f".format(r.kcal)} 千卡",
        )
        val tile = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(28, 255, 255, 255) }
        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.argb(40, 255, 255, 255)
        }
        val tw = (w - 160f - 30f) / 2; val th = 150f
        items.forEachIndexed { i, (k, v) ->
            val x = 80f + (i % 2) * (tw + 30f); val y = 880f + (i / 2) * (th + 24f)
            val rect = RectF(x, y, x + tw, y + th)
            c.drawRoundRect(rect, 32f, 32f, tile); c.drawRoundRect(rect, 32f, 32f, edge)
            c.drawText(k, x + 36f, y + 56f, p(32f, dim))
            c.drawText(v, x + 36f, y + 120f, p(52f, ink, true))
        }

        // 近 7 天
        val top = 1372f; val bh = 66f
        val mx = (info.week.maxOrNull() ?: 0).coerceAtLeast(1)
        val bw = 40f; val gap = (w - 160f - 7 * bw) / 6
        info.week.forEachIndexed { i, n ->
            val x = 80f + i * (bw + gap)
            val hh = (bh * n / mx).coerceAtLeast(6f)
            c.drawRoundRect(RectF(x, top - hh, x + bw, top), 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (i == 6) gold else Color.argb(if (n > 0) 120 else 40, 255, 213, 138)
            })
        }
        c.drawText("近 7 天", 80f, top - bh - 24f, p(30f, dim))
        c.drawText("连续打卡 ${info.streak} 天 · 今日 ${info.today} 次", w - 80f, top - bh - 24f,
            p(30f, mint, false, Paint.Align.RIGHT))

        c.drawText("每天跳一跳 · 天色跳绳", cx, h - 22f, p(28f, Color.argb(140, 163, 171, 211), false, Paint.Align.CENTER))
        return b
    }
}

/** 五角星 */
private fun star(c: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
    val p = android.graphics.Path()
    for (i in 0 until 10) {
        val rr = if (i % 2 == 0) r else r * 0.45f
        val a = Math.toRadians(-90.0 + i * 36.0)
        val x = cx + (rr * cos(a)).toFloat(); val y = cy + (rr * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; pathEffect = android.graphics.CornerPathEffect(3f) })
}

fun mmss(sec: Int) = "%d:%02d".format(sec / 60, sec % 60)
