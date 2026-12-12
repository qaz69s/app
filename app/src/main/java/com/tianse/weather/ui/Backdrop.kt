package com.tianse.weather.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** 天气背景动画：雨丝 / 雪花 / 风线 / 星空+流星 / 晴天光晕 / 雾霾飘带（对应 WeatherBackdrop.jsx）。 */
@Composable
fun WeatherBackdrop(kind: String, modifier: Modifier = Modifier) {
    when (kind) {
        "sun" -> SunBackdrop(modifier)
        "haze" -> HazeBackdrop(modifier)
        "rain", "snow", "wind", "night", "storm" -> ParticleBackdrop(kind, modifier)
        "cloud" -> CloudBackdrop(modifier, 0.16f, 1f)
        "cloud-night" -> CloudBackdrop(modifier, 0.09f, 0.7f)
        "cloud-sun" -> {
            SunBackdrop(modifier)
            CloudBackdrop(modifier, 0.12f, 0.8f)
        }
    }
}

private class Particle(var x: Float, var y: Float, val v: Float, val s: Float, val o: Float)

@Composable
private fun ParticleBackdrop(kind: String, modifier: Modifier) {
    val count = when (kind) { "rain" -> 70; "storm" -> 95; "snow" -> 55; "wind" -> 22; "night" -> 80; else -> 0 }
    val parts = remember(kind) {
        List(count) {
            Particle(
                Random.nextFloat() * 400f,
                Random.nextFloat() * 800f * (if (kind == "night") 0.65f else 1f),
                when (kind) { "rain", "storm" -> 9 + Random.nextFloat() * 6; "snow" -> 0.6f + Random.nextFloat() * 1.2f; else -> 6 + Random.nextFloat() * 5 },
                when (kind) { "snow" -> 1.2f + Random.nextFloat() * 2.2f; "rain", "storm" -> 10 + Random.nextFloat() * 10; else -> 40 + Random.nextFloat() * 60 },
                0.25f + Random.nextFloat() * 0.45f,
            )
        }
    }
    var frame by remember { mutableLongStateOf(0L) }
    var t by remember { mutableFloatStateOf(0f) }
    // 每帧步长按 60fps 归一化，120Hz 下速度不变
    val step = remember { floatArrayOf(1f) }
    // 流星
    // 闪电：x 位置, 剩余亮度, 距下次的秒数, 随机种子
    val bolt = remember { floatArrayOf(0f, 0f, 2f + Random.nextFloat() * 4f, 0f) }
    val meteor = remember { floatArrayOf(0f, 0f, 0f, 4f + Random.nextFloat() * 6f) } // x, y, life, next
    LaunchedEffect(kind) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                step[0] = dt / 0.016f
                t += 0.02f * step[0]
                frame = now
            }
        }
    }
    Canvas(modifier.fillMaxSize().graphicsLayer()) {
        val f = step[0]
        @Suppress("UNUSED_EXPRESSION") frame
        val w = size.width / density
        val h = size.height / density
        val k = density
        if (kind == "night") {
            for (p in parts) {
                if (p.x > w) p.x = Random.nextFloat() * w
                val a = p.o * (0.45f + 0.55f * sin(t * (0.6f + p.v / 12f) + p.s * 7f))
                drawCircle(Color(238, 240, 248).copy(alpha = max(0f, a).coerceAtMost(1f)), (0.5f + (p.s % 1.2f)) * k, Offset(p.x * k, (p.y % (h * 0.65f)) * k))
            }
            meteor[3] -= 0.016f * f
            if (meteor[3] <= 0 && meteor[2] <= 0) {
                meteor[0] = w * (0.3f + Random.nextFloat() * 0.7f); meteor[1] = h * Random.nextFloat() * 0.3f
                meteor[2] = 1f; meteor[3] = 7f + Random.nextFloat() * 9f
            }
            if (meteor[2] > 0) {
                val x = meteor[0] * k; val y = meteor[1] * k
                drawLine(
                    Brush.linearGradient(listOf(Color(255, 240, 210).copy(alpha = meteor[2]), Color.Transparent), Offset(x, y), Offset(x + 90 * k, y - 40.5f * k)),
                    Offset(x, y), Offset(x + 90 * k, y - 40.5f * k), 1.6f * k,
                )
                meteor[0] -= 9f * f; meteor[1] += 4f * f; meteor[2] -= 0.025f * f
            }
            return@Canvas
        }
        if (kind == "storm") {
            bolt[2] -= 0.016f * f
            if (bolt[2] <= 0f) {
                bolt[0] = w * (0.15f + Random.nextFloat() * 0.7f); bolt[1] = 1f
                bolt[2] = 3f + Random.nextFloat() * 6f; bolt[3] = Random.nextFloat() * 1000f
            }
            if (bolt[1] > 0f) {
                // 两次闪烁的衰减
                val a = bolt[1].let { if (it > 0.75f) it else if (it > 0.55f) it * 0.25f else it * 0.8f }
                drawRect(Color(200, 215, 255).copy(alpha = 0.22f * a))
                val r = Random(bolt[3].toInt())
                val path = Path()
                var x = bolt[0]; var y = 0f
                path.moveTo(x * k, y)
                while (y < h * 0.55f) {
                    x += (r.nextFloat() - 0.5f) * 36f; y += 18f + r.nextFloat() * 22f
                    path.lineTo(x * k, y * k)
                }
                drawPath(path, Color(235, 240, 255).copy(alpha = a.coerceAtMost(1f)), style = Stroke(1.8f * k))
                drawPath(path, Color(170, 190, 255).copy(alpha = 0.35f * a), style = Stroke(6f * k))
                bolt[1] -= 0.045f * f
            }
        }
        for (p in parts) {
            when (kind) {
                "rain", "storm" -> {
                    drawLine(Color(190, 225, 240).copy(alpha = p.o), Offset(p.x * k, p.y * k), Offset((p.x - 2) * k, (p.y + p.s) * k), 1.1f * k)
                    p.y += p.v * f; p.x -= 0.6f * f
                }
                "snow" -> {
                    drawCircle(Color(90, 130, 180).copy(alpha = (p.o + 0.15f).coerceAtMost(1f)), p.s * k, Offset((p.x + sin(t + p.y / 40f) * 8f) * k, p.y * k))
                    p.y += p.v * f
                }
                "wind" -> {
                    val path = Path().apply { moveTo(p.x * k, p.y * k); quadraticBezierTo((p.x + p.s / 2) * k, (p.y - 6) * k, (p.x + p.s) * k, p.y * k) }
                    drawPath(path, Color(160, 235, 215).copy(alpha = p.o * 0.7f), style = Stroke(1.3f * k))
                    p.x += p.v * f
                }
            }
            if (p.y > h + 20) { p.y = -20f; p.x = Random.nextFloat() * w }
            if (p.x > w + 120) { p.x = -120f; p.y = Random.nextFloat() * h }
            if (p.x < -20 && (kind == "rain" || kind == "storm")) p.x = w + 10
        }
    }
}

@Composable
private fun SunBackdrop(modifier: Modifier) {
    val tr = rememberInfiniteTransition(label = "sun")
    val rot by tr.animateFloat(0f, 360f, infiniteRepeatable(tween(60000, easing = LinearEasing)), label = "rot")
    val pulse by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(3000), RepeatMode.Reverse), label = "pulse")
    Canvas(modifier.fillMaxSize()) {
        val k = density
        val c = Offset(size.width + 60 * k, 60 * k)
        val r = 180 * k * (1f + 0.08f * pulse)
        drawCircle(
            Brush.radialGradient(
                0f to Color(255, 236, 170).copy(alpha = 0.55f + 0.3f * pulse),
                0.35f to Color(255, 220, 140).copy(alpha = 0.35f),
                0.7f to Color(255, 220, 140, 0),
                center = c, radius = r,
            ), r, c,
        )
        rotate(rot, c) {
            val rr = 320 * k
            for (i in 0 until 20) {
                val a0 = (i * 18.0) * PI / 180
                val a1 = (i * 18.0 + 4) * PI / 180
                val path = Path().apply {
                    moveTo(c.x, c.y)
                    lineTo(c.x + (rr * cos(a0)).toFloat(), c.y + (rr * sin(a0)).toFloat())
                    lineTo(c.x + (rr * cos(a1)).toFloat(), c.y + (rr * sin(a1)).toFloat())
                    close()
                }
                drawPath(path, Brush.radialGradient(listOf(Color(255, 245, 210, 41), Color(255, 245, 210, 0)), center = c, radius = rr))
            }
        }
    }
}

@Composable
private fun HazeBackdrop(modifier: Modifier) {
    val tr = rememberInfiniteTransition(label = "haze")
    val d = (0 until 3).map { i ->
        tr.animateFloat(-0.12f, 0.12f, infiniteRepeatable(tween(14000 + i * 5000), if (i % 2 == 0) RepeatMode.Reverse else RepeatMode.Reverse), label = "d$i").value
    }
    Canvas(modifier.fillMaxSize()) {
        for (i in 0 until 3) {
            val top = size.height * (0.12f + i * 0.30f)
            val hh = size.height * 0.26f
            val shift = (if (i % 2 == 0) d[i] else -d[i]) * size.width
            drawRect(
                Brush.verticalGradient(
                    listOf(Color(255, 235, 200, 0), Color(255, 235, 200, 26), Color(255, 235, 200, 0)),
                    startY = top, endY = top + hh,
                ),
                topLeft = Offset(-0.2f * size.width + shift, top),
                size = androidx.compose.ui.geometry.Size(size.width * 1.4f, hh),
            )
        }
    }
}

/** 多云 / 阴天：几团柔和的云慢慢向右飘。alpha 控制浓淡，speed 控制速度。 */
@Composable
private fun CloudBackdrop(modifier: Modifier, alpha: Float, speed: Float) {
    val tr = rememberInfiniteTransition(label = "cloud")
    val drift by tr.animateFloat(0f, 1f, infiniteRepeatable(tween((90000 / speed).toInt(), easing = LinearEasing)), label = "drift")
    val clouds = remember {
        val r = Random(7)
        List(6) { floatArrayOf(r.nextFloat(), 0.04f + r.nextFloat() * 0.5f, 0.6f + r.nextFloat() * 0.7f, 0.6f + r.nextFloat() * 0.8f) } // x, y, 大小, 相对速度
    }
    Canvas(modifier.fillMaxSize().graphicsLayer()) {
        val W = size.width; val H = size.height; val k = density
        for (c in clouds) {
            val span = W + 360 * k
            val cx = ((c[0] + drift * c[3]) % 1f) * span - 180 * k
            val cy = c[1] * H
            val s0 = 90 * k * c[2]
            val puffs = arrayOf(floatArrayOf(0f, 0f, 1f), floatArrayOf(-0.8f, 0.25f, 0.7f), floatArrayOf(0.85f, 0.2f, 0.75f), floatArrayOf(0.3f, -0.35f, 0.65f))
            for (pf in puffs) {
                val o = Offset(cx + pf[0] * s0, cy + pf[1] * s0)
                val rr = s0 * pf[2]
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = alpha), Color.White.copy(alpha = 0f)), center = o, radius = rr), rr, o)
            }
        }
    }
}
