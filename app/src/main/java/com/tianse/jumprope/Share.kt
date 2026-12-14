package com.tianse.jumprope

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/** 生成成绩卡片并调起系统分享 */
object Share {
    fun record(ctx: Context, r: Record, today: Int) {
        val bmp = card(r, today)
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "jump.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".share", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text(r))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, "分享成绩"))
    }

    fun text(r: Record) =
        "我刚跳绳 ${r.count} 次，用时 ${mmss(r.sec)}，平均 ${r.pace} 次/分，约消耗 ${"%.0f".format(r.kcal)} 千卡。—— 天色跳绳"

    private fun card(r: Record, today: Int): Bitmap {
        val w = 1080; val h = 1350
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val bg = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(),
                Color.parseColor("#1B2660"), Color.parseColor("#0F1530"), Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)

        val gold = Color.parseColor("#FFD58A")
        val ink = Color.parseColor("#F2EEE4")
        val dim = Color.parseColor("#9AA3C7")
        fun p(size: Float, color: Int, bold: Boolean = false, center: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size; this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            if (center) textAlign = Paint.Align.CENTER
        }

        c.drawText("天色跳绳", 90f, 170f, p(56f, gold, true))
        c.drawText(SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA).format(r.time), 90f, 235f, p(36f, dim))

        val cx = w / 2f
        c.drawText(r.count.toString(), cx, 600f, p(300f, ink, true, true))
        c.drawText("次", cx, 690f, p(52f, gold, center = true))

        val items = listOf(
            "用时" to mmss(r.sec),
            "平均" to "${r.pace}/分",
            "最快" to "${r.best}/分",
            "消耗" to "${"%.0f".format(r.kcal)}千卡",
        )
        val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#22FFFFFF") }
        val bw = (w - 180f - 30f) / 2; val bh = 170f
        items.forEachIndexed { i, (k, v) ->
            val x = 90f + (i % 2) * (bw + 30f); val y = 790f + (i / 2) * (bh + 30f)
            c.drawRoundRect(RectF(x, y, x + bw, y + bh), 28f, 28f, box)
            c.drawText(k, x + 40f, y + 62f, p(34f, dim))
            c.drawText(v, x + 40f, y + 135f, p(56f, ink, true))
        }
        c.drawText("今日累计 $today 次", cx, 1270f, p(38f, gold, center = true))
        return b
    }
}

fun mmss(sec: Int) = "%d:%02d".format(sec / 60, sec % 60)
