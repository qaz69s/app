package com.tianse.weather.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput

val Mono: FontFamily? = null  // 数字用等宽数字特性(tnum)，不再用等宽字体

@Composable
fun T(
    text: String,
    size: TextUnit = 14.sp,
    color: Color = LocalPalette.current.tx,
    weight: FontWeight? = null,
    mono: Boolean = false,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    lineHeight: TextUnit = TextUnit.Unspecified,
) {
    Text(
        text, modifier = modifier, color = color, fontSize = size, fontWeight = weight,
        fontFamily = null, textAlign = align, maxLines = maxLines,
        overflow = TextOverflow.Ellipsis, lineHeight = lineHeight,
        style = if (mono) androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum") else androidx.compose.ui.text.TextStyle.Default,
    )
}

@Composable
fun WCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    var m = modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(horizontal = 14.dp, vertical = 12.dp), content = content)
}

@Composable
fun CardTitle(text: String) {
    T(text, 13.sp, LocalPalette.current.mu, FontWeight.Medium, modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
fun Chip(text: String, bg: Color = Color(0x2E7F7F7F), dot: Color? = null) {
    Box(Modifier.clip(RoundedCornerShape(999.dp)).background(bg).padding(horizontal = 12.dp, vertical = 4.dp)) {
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            if (dot != null) {
                Box(Modifier.padding(end = 6.dp).clip(RoundedCornerShape(50)).background(dot).padding(4.dp))
            }
            T(text, 13.sp)
        }
    }
}

@Composable
fun Modifier.horizontalScrollCompat(): Modifier = this.then(Modifier.horizontalScroll(rememberScrollState()))

/** 把点击位置换算成第几列 */
fun Modifier.clickableColumns(n: Int, onPick: (Int) -> Unit): Modifier = this.then(
    Modifier.pointerInput(n) {
        detectTapGestures { o -> if (n > 0) onPick((o.x / size.width * n).toInt().coerceIn(0, n - 1)) }
    }
)

/** 全屏浮层用：拦住点击不穿透到下层，又不像 clickable(enabled=false) 那样把子项标成禁用、抢焦点。 */
fun Modifier.blockTouches(): Modifier = this.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
