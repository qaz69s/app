package com.tianse.jumprope.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 线性图标（24 网格 SVG path） */
object Ic {
    private fun line(name: String, d: String, w: Float = 1.8f) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(d), stroke = SolidColor(Color.White), strokeLineWidth = w,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        .build()

    private fun solid(name: String, d: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(d), fill = SolidColor(Color.White))
        .build()

    val Timer = line("timer", "M12 14m-7.5 0a7.5 7.5 0 1 0 15 0a7.5 7.5 0 1 0 -15 0M12 10.5v3.5l2.2 2.2M9.5 3h5M12 3v3")
    val Bolt = line("bolt", "M13 2.5L5 13.5h6l-1 8 8-11h-6z")
    val Trend = line("trend", "M3.5 17l5.5-5.5 4 4 7.5-7.5M15 8h5.5v5.5")
    val Phone = line("phone", "M8 2.5h8a2 2 0 0 1 2 2v15a2 2 0 0 1 -2 2H8a2 2 0 0 1 -2 -2v-15a2 2 0 0 1 2 -2zM11 18.5h2")
    val Tap = line("tap", "M12 12m-2.5 0a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0M12 12m-6.5 0a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0M12 2v1.5M12 20.5V22M2 12h1.5M20.5 12H22")
    val Camera = line("camera", "M4.5 7.5h3l1.8-2.5h5.4l1.8 2.5h3a1.5 1.5 0 0 1 1.5 1.5v9.5a1.5 1.5 0 0 1 -1.5 1.5h-15A1.5 1.5 0 0 1 3 18.5V9a1.5 1.5 0 0 1 1.5 -1.5zM12 13.5m-3.5 0a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0")
    val Flame = line("flame", "M12 21.5c3.6 0 6.5-2.7 6.5-6.3 0-3.7-2.6-5.6-3.6-8.7-1.2 1.6-2.1 2.6-3.1 2.8 0-2.4-1.1-4.9-3.1-6.8.3 3.9-3.2 6.6-3.2 12.6 0 3.6 2.9 6.4 6.5 6.4zM12 21.5c-1.7 0-3-1.3-3-3 0-2 1.6-3 3-5 1.4 2 3 3 3 5 0 1.7-1.3 3-3 3z")
    val Sun = line("sun", "M12 12m-4 0a4 4 0 1 0 8 0a4 4 0 1 0 -8 0M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4")
    val Calendar = line("calendar", "M5 5h14a1.5 1.5 0 0 1 1.5 1.5v12.5a1.5 1.5 0 0 1 -1.5 1.5H5a1.5 1.5 0 0 1 -1.5 -1.5V6.5A1.5 1.5 0 0 1 5 5zM3.5 10h17M8 3v4M16 3v4")
    val Trophy = line("trophy", "M7 3.5h10v5.5a5 5 0 0 1 -10 0zM7 5.5H4v1.5a3 3 0 0 0 3 3M17 5.5h3v1.5a3 3 0 0 1 -3 3M12 14v4M8 21h8M9.5 18h5")
    val Chart = line("chart", "M5 20v-7M10 20V5M15 20v-10M20 20v-4M3 20h18")
    val Pulse = line("pulse", "M3 12h4l2.5-6.5 5 13 2.5-6.5h4")
    val Pause = line("pause", "M8.5 5.5v13M15.5 5.5v13", 3f)
    val Play = solid("play", "M8 5.2v13.6c0 .8.9 1.3 1.6.9l10.3-6.8c.6-.4.6-1.4 0-1.8L9.6 4.3c-.7-.4-1.6.1-1.6.9z")
    val Check = line("check", "M5 12.5l4.5 4.5L19 7.5", 2.6f)
    val Close = line("close", "M6.5 6.5l11 11M17.5 6.5l-11 11", 2.2f)
    val Star = solid("star", "M12 2.8l2.8 5.8 6.3.9-4.6 4.4 1.1 6.3L12 17.2l-5.6 3 1.1-6.3L2.9 9.5l6.3-.9z")
    val Dot = solid("dot", "M12 12m-4 0a4 4 0 1 0 8 0a4 4 0 1 0 -8 0")
}

@Composable
fun Ico(v: ImageVector, tint: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) =
    Icon(v, null, modifier.size(size), tint = tint)

