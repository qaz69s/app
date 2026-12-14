package com.tianse.jumprope.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianse.jumprope.Counter
import com.tianse.jumprope.Phase
import kotlin.math.cos
import kotlin.math.sin

/** 主计数环：刻度、渐变进度、光晕、计数弹跳 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Ring(
    c: Counter, limit: Int, manual: Boolean, today: Int,
    onTap: () -> Unit, onLong: () -> Unit, onStart: () -> Unit,
) {
    val running = c.phase == Phase.Running
    val idle = c.phase == Phase.Idle || c.phase == Phase.Done
    val inf = rememberInfiniteTransition(label = "ring")
    val pulse by inf.animateFloat(0.96f, 1.03f,
        infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "pulse")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "spin")

    val bump = remember { Animatable(1f) }
    LaunchedEffect(c.count) {
        if (c.count > 0) {
            bump.snapTo(1.08f)
            bump.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
        }
    }

    val progress = when {
        limit > 0 -> (c.elapsedMs / (limit * 1000f)).coerceIn(0f, 1f)
        running || c.phase == Phase.Paused -> ((c.elapsedMs % 60_000L) / 60_000f)   // 自由模式：每分钟一圈
        else -> 0f
    }

    Box(
        Modifier
            .size(290.dp)
            .scale(if (idle) pulse else 1f)
            .clip(CircleShape)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = (running && manual) || idle,
                onLongClick = { if (running) onLong() },
                onClick = { if (idle) onStart() else onTap() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 16.dp.toPx()
            val inset = 18.dp.toPx()
            val d = size.width - inset * 2
            val o = Offset(inset, inset)
            val sz = Size(d, d)
            val ctr = center
            // 光晕
            drawCircle(Brush.radialGradient(listOf(Gold.copy(alpha = if (running) 0.22f else 0.12f), Color.Transparent),
                center = ctr, radius = size.width / 2), radius = size.width / 2)
            // 内盘
            drawCircle(Brush.radialGradient(listOf(Color(0xFF242C6A), Color(0xFF141A44)), center = ctr, radius = d / 2),
                radius = d / 2 - sw)
            // 轨道
            drawArc(Color.White.copy(alpha = 0.08f), 0f, 360f, false, o, sz, style = Stroke(sw))
            // 刻度
            val r1 = d / 2 - sw - 8.dp.toPx()
            for (i in 0 until 60) {
                val a = Math.toRadians(i * 6.0)
                val len = if (i % 5 == 0) 10.dp.toPx() else 5.dp.toPx()
                val lit = i / 60f < progress
                drawLine(if (lit) Gold.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.15f),
                    Offset(ctr.x + (r1 * sin(a)).toFloat(), ctr.y - (r1 * cos(a)).toFloat()),
                    Offset(ctr.x + ((r1 - len) * sin(a)).toFloat(), ctr.y - ((r1 - len) * cos(a)).toFloat()),
                    strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
            val brush = Brush.sweepGradient(listOf(Gold, Amber, Gold), ctr)
            if (progress > 0f) {
                rotate(-90f) {
                    drawArc(brush, 0f, progress * 360f, false, o, sz, alpha = 0.35f,
                        style = Stroke(sw * 1.8f, cap = StrokeCap.Round))
                    drawArc(brush, 0f, progress * 360f, false, o, sz, style = Stroke(sw, cap = StrokeCap.Round))
                }
            } else if (idle) {
                // 待机：转动的光弧
                rotate(spin) { drawArc(brush, 0f, 70f, false, o, sz, alpha = 0.7f, style = Stroke(sw, cap = StrokeCap.Round)) }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                c.phase == Phase.Ready -> {
                    AnimatedContent(c.ready, transitionSpec = {
                        (scaleIn(initialScale = 1.6f) + fadeIn()) togetherWith fadeOut()
                    }, label = "ready") { n ->
                        Text("$n", color = Gold, fontSize = 110.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("准备", color = Dim, fontSize = 14.sp)
                }
                idle -> {
                    Text("今日", color = Dim, fontSize = 13.sp)
                    Text("$today", color = Ink, fontSize = 64.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Text("点我开始", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                else -> {
                    AnimatedContent(c.count, transitionSpec = {
                        if (targetState > initialState)
                            (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                        else
                            (slideInVertically { -it / 2 } + fadeIn()) togetherWith (slideOutVertically { it / 2 } + fadeOut())
                    }, label = "count") { n ->
                        Text("$n", color = Ink, fontSize = 84.sp, fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace, modifier = Modifier.scale(bump.value))
                    }
                    Text(
                        when {
                            running && manual -> "点击 +1 · 长按 −1"
                            c.phase == Phase.Paused -> "已暂停"
                            else -> "次"
                        },
                        color = if (c.phase == Phase.Paused) Gold else Dim, fontSize = 13.sp,
                    )
                }
            }
        }
    }
}
