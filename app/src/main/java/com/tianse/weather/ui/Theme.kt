package com.tianse.weather.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.tianse.weather.data.Sky

/** 对应 Web 版 THEMES：bg1/bg2 渐变、tx 文字、mu 次要文字、ac 强调色、ln 分隔/浅底。 */
data class Palette(
    val bg1: Color,
    val bg2: Color,
    val tx: Color,
    val mu: Color,
    val ac: Color,
    val ln: Color,
    val tag: String,
) {
    /** 文字是深色 => 浅色背景 */
    val isLight: Boolean get() = (tx.red * 255) < 128
    val card: Color get() = if (isLight) Color(1f, 1f, 1f, 0.42f) else Color(1f, 1f, 1f, 0.08f)
}

fun hex(s: String): Color = try {
    val v = s.removePrefix("#").toLong(16)
    Color(0xFF000000 or v)
} catch (e: Exception) {
    Color.Black
}

fun argb(v: Long) = Color(v)

object Themes {
    val night = Palette(hex("#1b2550"), hex("#0f1530"), hex("#eef0f8"), hex("#9aa3c7"), hex("#f6b44a"), Color(238, 240, 248, (0.14 * 255).toInt()), "夜晚")
    val sun = Palette(hex("#6fb6ee"), hex("#d9ecfa"), hex("#10283f"), hex("#3f5d78"), hex("#c9560f"), Color(16, 40, 63, (0.16 * 255).toInt()), "晴天")
    val rain = Palette(hex("#38475a"), hex("#1f2935"), hex("#e8eef5"), hex("#a3b3c4"), hex("#5fc4d9"), Color(232, 238, 245, (0.15 * 255).toInt()), "雨天")
    val snow = Palette(hex("#dfe8f3"), hex("#f6f9fc"), hex("#1d2d44"), hex("#4f6580"), hex("#2f6cc0"), Color(29, 45, 68, (0.16 * 255).toInt()), "雪天")
    val haze = Palette(hex("#b9a58a"), hex("#7c6d5c"), hex("#fbf5ea"), hex("#eadfcc"), hex("#ffd08a"), Color(251, 245, 234, (0.24 * 255).toInt()), "雾霾")
    val wind = Palette(hex("#0e3b43"), hex("#10222b"), hex("#e6f4f2"), hex("#9cc3c0"), hex("#7fe0c4"), Color(230, 244, 242, (0.16 * 255).toInt()), "大风")

    fun of(kind: String) = when (kind) {
        "sun" -> sun; "rain" -> rain; "snow" -> snow; "haze" -> haze; "wind" -> wind; else -> night
    }

    /** 晴天/夜晚时按太阳高度切换黄金时刻、蓝调时刻配色（applyLightTheme）。 */
    fun withLight(kind: String, alt: Double?): Palette {
        val base = of(kind)
        if (alt == null || (kind != "sun" && kind != "night")) return base
        val phase = Sky.lightPhase(alt)
        return if (phase == "golden" && alt >= -1) {
            val sc = Sky.skyColor(alt)
            base.copy(
                bg1 = hex(sc), bg2 = hex(Sky.mix(sc, "#fbe3c4", 0.55)),
                tx = hex("#2b1c14"), mu = hex("#6a4a36"), ac = hex("#b8430f"), ln = Color(43, 28, 20, (0.16 * 255).toInt()),
            )
        } else if (phase == "golden" || phase == "blue") {
            night.copy(bg1 = hex(Sky.skyColor(alt)), bg2 = hex("#141a3a"))
        } else base
    }
}

val LocalPalette = staticCompositionLocalOf { Themes.night }

val RAIN_BLUE = hex("#4fb3e8")
val LIFE_COLORS = listOf(hex("#5fbf8a"), hex("#e2b54a"), hex("#e0675a"))
