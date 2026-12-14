package com.tianse.compass.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.tianse.compass.FS
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** 罗盘盘面：外刻度、二十四山、八卦、天池（水平泡） */
@Composable
fun Dial(deg: Float, gx: Float, gy: Float, locked: Boolean, modifier: Modifier = Modifier) {
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
    }
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f
        val line = Gold.copy(alpha = .35f)
        val w = r * .006f

        drawCircle(Panel, r, c)
        drawCircle(Gold.copy(alpha = .6f), r, c, style = Stroke(w * 2))

        rotate(-deg, c) {
            // 外圈刻度
            for (i in 0 until 360) {
                val len = when {
                    i % 10 == 0 -> r * .06f
                    i % 5 == 0 -> r * .04f
                    else -> r * .02f
                }
                radial(i.toFloat(), r * .97f - len, r * .97f, if (i % 10 == 0) Ink else Muted, w)
            }
            for (i in 0 until 360 step 15) {
                val t = when (i) {
                    0 -> "北"; 90 -> "东"; 180 -> "南"; 270 -> "西"; else -> if (i % 45 == 0) "$i" else null
                }
                t ?: continue
                val col = if (i == 0) Red else if (i % 90 == 0) Ink else Muted
                text(paint, t, i.toFloat(), r * .86f, if (i % 90 == 0) r * .075f else r * .05f, col)
            }

            drawCircle(line, r * .80f, c, style = Stroke(w))
            drawCircle(line, r * .62f, c, style = Stroke(w))
            drawCircle(line, r * .42f, c, style = Stroke(w))

            // 二十四山
            for (k in 0 until 24) {
                val big = FS.palace(k) != FS.palace((k + 1) % 24)
                radial(k * 15f + 7.5f, r * .62f, r * .80f, if (big) Gold.copy(alpha = .7f) else line, if (big) w * 2 else w)
                val col = when {
                    FS.isGua(k) -> Gold
                    FS.isGan(k) -> Muted
                    else -> Ink
                }
                text(paint, FS.MOUNTAINS[k], k * 15f, r * .71f, r * .085f, col)
            }

            // 后天八卦
            for (g in 0 until 8) {
                radial(g * 45f + 22.5f, r * .42f, r * .62f, line, w)
                text(paint, FS.GUA_SYM[g], g * 45f, r * .555f, r * .09f, Gold)
                text(paint, FS.GUA[g], g * 45f, r * .465f, r * .055f, Ink)
            }
        }

        // 天心十道
        val red = Red.copy(alpha = .75f)
        drawLine(red, Offset(c.x, c.y - r), Offset(c.x, c.y + r), w * 1.5f)
        drawLine(red, Offset(c.x - r, c.y), Offset(c.x + r, c.y), w * 1.5f)

        // 指针
        val tip = Path().apply {
            moveTo(c.x, c.y - r * .90f)
            lineTo(c.x - r * .04f, c.y - r * 1.0f)
            lineTo(c.x + r * .04f, c.y - r * 1.0f)
            close()
        }
        drawPath(tip, if (locked) Gold else Red)

        // 天池水平泡
        val ri = r * .36f
        drawCircle(Bg.copy(alpha = .6f), ri, c)
        drawCircle(line, ri * .3f, c, style = Stroke(w))
        var dx = gx * ri * 2.2f
        var dy = -gy * ri * 2.2f
        val d = hypot(dx, dy)
        val max = ri * .82f
        if (d > max) { dx *= max / d; dy *= max / d }
        val level = hypot(gx, gy) < .035f
        drawCircle(if (level) Good.copy(alpha = .85f) else Ink.copy(alpha = .7f), ri * .14f, Offset(c.x + dx, c.y + dy))
    }
}

private fun DrawScope.radial(a: Float, r0: Float, r1: Float, col: Color, w: Float) {
    val t = Math.toRadians(a.toDouble())
    val sx = sin(t).toFloat()
    val sy = -cos(t).toFloat()
    drawLine(col, Offset(center.x + sx * r0, center.y + sy * r0), Offset(center.x + sx * r1, center.y + sy * r1), w)
}

private fun DrawScope.text(p: Paint, s: String, a: Float, rad: Float, sz: Float, col: Color) {
    val nc = drawContext.canvas.nativeCanvas
    p.textSize = sz
    p.color = col.toArgb()
    nc.save()
    nc.rotate(a, center.x, center.y)
    nc.drawText(s, center.x, center.y - rad - (p.ascent() + p.descent()) / 2f, p)
    nc.restore()
}
