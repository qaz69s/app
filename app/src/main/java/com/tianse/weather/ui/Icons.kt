package com.tianse.weather.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 线条天气图标（与 Web 版 Icon.jsx 的 SVG 路径一致，24×24 视框）。 */
object WeatherIcons {
    /** 每个图标由若干路径组成；Pair.second 为线宽覆盖（null 用默认 1.7）。 */
    val PATHS: Map<String, List<Pair<String, Float?>>> = mapOf(
        "sun" to listOf(
            "M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8z" to null,
            "M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" to null,
        ),
        "cloud" to listOf("M17.5 19a4.5 4.5 0 1 0-1.4-8.8A6 6 0 1 0 6 18.5c.3.3.7.5 1 .5z" to null),
        "cloud-sun" to listOf(
            "M12 2v2M4.9 4.9l1.4 1.4M2 12h2M19.1 4.9l-1.4 1.4" to null,
            "M16 12a4 4 0 0 0-7-2.6" to null,
            "M17.5 20a4 4 0 1 0-.9-7.9A5 5 0 1 0 8 20z" to null,
        ),
        "rain" to listOf(
            "M17 15a4.5 4.5 0 1 0-1.4-8.8A6 6 0 1 0 6 14.5" to null,
            "M8 19v2M12 18v3M16 19v2" to null,
        ),
        "drizzle" to listOf(
            "M17 14a4.5 4.5 0 1 0-1.4-8.8A6 6 0 1 0 6 13.5" to null,
            "M8 17v1M8 21v1M12 16v1M12 20v1M16 17v1M16 21v1" to null,
        ),
        "snow" to listOf(
            "M17 14a4.5 4.5 0 1 0-1.4-8.8A6 6 0 1 0 6 13.5" to null,
            "M8 17h.01M8 21h.01M12 16h.01M12 20h.01M16 17h.01M16 21h.01" to 2.6f,
        ),
        "moon" to listOf("M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z" to null),
        "wind" to listOf(
            "M3 8h10a3 3 0 1 0-3-3" to null,
            "M3 12h15a3 3 0 1 1-3 3" to null,
            "M3 16h7a2.5 2.5 0 1 1-2.5 2.5" to null,
        ),
        "haze" to listOf("M4 8h16M3 12h18M5 16h14M8 20h8" to null),
        "sunset" to listOf("M12 3v3M4.9 8.9l1.4 1.4M19.1 8.9l-1.4 1.4M2 17h20M7 17a5 5 0 0 1 10 0M8 21h8" to null),
        "radar" to listOf(
            "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z" to null,
            "M12 7a5 5 0 1 0 0 10a5 5 0 1 0 0-10z" to null,
            "M12 12l6-6" to null,
        ),
        "plus" to listOf("M12 5v14M5 12h14" to 1.9f),
        "locate" to listOf(
            "M12 5a7 7 0 1 0 0 14a7 7 0 1 0 0-14z" to null,
            "M12 2v3M12 19v3M2 12h3M19 12h3" to null,
        ),
        "chevron" to listOf("M6 9l6 6 6-6" to 2.4f),
        "back" to listOf("M15 6l-6 6 6 6" to 2.2f),
        "search" to listOf("M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14z" to 1.9f, "M16.5 16.5L21 21" to 1.9f),
        "x" to listOf("M7 7l10 10M17 7L7 17" to 2f),
    )

    val LABELS = mapOf(
        "sun" to "晴", "cloud" to "阴", "cloud-sun" to "多云", "rain" to "雨", "drizzle" to "小雨",
        "snow" to "雪", "moon" to "晴夜", "wind" to "大风", "haze" to "霾", "sunset" to "傍晚",
    )

    private val cache = HashMap<String, List<Pair<Path, Float?>>>()

    fun paths(name: String): List<Pair<Path, Float?>> = synchronized(cache) {
        cache.getOrPut(name) {
            (PATHS[name] ?: PATHS["cloud"]!!).map { (d, w) -> PathParser().parsePathString(d).toPath() to w }
        }
    }
}

/** 全局“动画效果”开关 */
val LocalFx = compositionLocalOf { true }

@Composable
fun WIcon(name: String, color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier, animate: Boolean = LocalFx.current) {
    val paths = WeatherIcons.paths(name)
    var rot = 0f
    var dx = 0f
    var dy = 0f
    if (animate && name in setOf("sun", "cloud", "cloud-sun", "haze", "rain", "drizzle", "snow", "moon", "wind")) {
        val tr = rememberInfiniteTransition(label = "icon")
        when (name) {
            "sun" -> rot = tr.animateFloat(0f, 360f, infiniteRepeatable(tween(16000, easing = LinearEasing)), label = "r").value
            "cloud", "cloud-sun", "haze" -> dx = tr.animateFloat(0f, 2f, infiniteRepeatable(tween(2500), RepeatMode.Reverse), label = "x").value
            "wind" -> dx = tr.animateFloat(0f, 2f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "x").value
            else -> dy = tr.animateFloat(0f, -2f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "y").value
        }
    }
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 24f
        translate(dx * s, dy * s) {
            rotate(rot) {
                scale(s, s, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                    for ((p, w) in paths) {
                        drawPath(p, color, style = Stroke(width = w ?: 1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
    }
}
