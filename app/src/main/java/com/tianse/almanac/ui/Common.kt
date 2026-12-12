package com.tianse.almanac.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianse.almanac.Palette

val Serif = FontFamily.Serif
val EaseOutBack = CubicBezierEasing(.2f, .8f, .2f, 1f)

/** 设置：动画效果 / 周一为每周第一天 / 显示休班 */
data class Prefs(val fx: Boolean, val monFirst: Boolean, val holiday: Boolean) {
    fun save(ctx: Context) = ctx.getSharedPreferences(FILE, 0).edit()
        .putBoolean("fx", fx).putBoolean("monFirst", monFirst).putBoolean("holiday", holiday).apply()

    companion object {
        private const val FILE = "tianse-hl-settings-v1"
        fun load(ctx: Context): Prefs {
            // 与原版一样：系统开启"减少动画"时默认关闭动画效果
            val reduced = try {
                Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            } catch (_: Exception) { false }
            val p = ctx.getSharedPreferences(FILE, 0)
            return Prefs(p.getBoolean("fx", !reduced), p.getBoolean("monFirst", true), p.getBoolean("holiday", true))
        }
    }
}

/** 按下时轻微缩小（原版 .ts-press） */
fun Modifier.pressable(fx: Boolean, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (fx && pressed) .94f else 1f, tween(120), label = "press")
    this.graphicsLayer { scaleX = s; scaleY = s }.clickable(src, null, onClick = onClick)
}

/** 无水波纹的点击 */
fun Modifier.tap(onClick: () -> Unit): Modifier = composed {
    clickable(remember { MutableInteractionSource() }, null, onClick = onClick)
}

/** 出现时上浮淡入（原版 .ts-pop） */
@Composable
fun Rise(fx: Boolean, key: Any?, content: @Composable ColumnScope.() -> Unit) {
    val a = remember(key) { Animatable(if (fx) 0f else 1f) }
    LaunchedEffect(key) { if (fx) a.animateTo(1f, tween(300)) else a.snapTo(1f) }
    Column(Modifier.graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 14.dp.toPx() }, content = content)
}

@Composable
fun Card(t: Palette, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(t.cardC)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        content = content,
    )
}

@Composable
fun SectionTitle(t: Palette, title: String) {
    Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = t.muC, modifier = Modifier.padding(bottom = 10.dp))
}

@Composable
fun Divider(t: Palette, top: Dp = 12.dp) {
    Spacer(Modifier.padding(top = top).fillMaxWidth().height(1.dp).background(t.lnC))
}

@Composable
fun PlusIcon(color: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 24f
        val w = 1.9f * u
        drawLine(color, Offset(12 * u, 5 * u), Offset(12 * u, 19 * u), w, StrokeCap.Round)
        drawLine(color, Offset(5 * u, 12 * u), Offset(19 * u, 12 * u), w, StrokeCap.Round)
    }
}

@Composable
fun MoreIcon(color: Color, size: Dp = 20.dp) {
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 24f
        for (x in listOf(5f, 12f, 19f)) drawCircle(color, 1.9f * u, Offset(x * u, 12 * u))
    }
}

/** 圆形开关（原版设置页样式） */
@Composable
fun Switch(t: Palette, on: Boolean, label: String, onClick: () -> Unit) {
    Box(
        Modifier.width(46.dp).height(26.dp).clip(RoundedCornerShape(13.dp)).background(if (on) t.acC else t.lnC)
            .tap(onClick).semantics { contentDescription = label; role = Role.Switch }.padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.size(20.dp).clip(CircleShape).background(Color.White)) }
}

/** 顶部标题 + "完成"（查日子 / 设置 两个全屏弹层共用） */
@Composable
fun OverlayHeader(t: Palette, title: String, onDone: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = t.txC, modifier = Modifier.weight(1f))
        Text("完成", fontSize = 14.sp, color = t.acC, modifier = Modifier.tap(onDone).padding(6.dp))
    }
}
