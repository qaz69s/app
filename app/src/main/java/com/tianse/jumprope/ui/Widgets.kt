package com.tianse.jumprope.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 背景：渐变 + 光晕 + 星点 */
@Composable
fun Backdrop() {
    Canvas(Modifier.fillMaxSize().background(BgBrush)) {
        drawCircle(Brush.radialGradient(listOf(Gold.copy(alpha = 0.18f), Color.Transparent),
            center = Offset(size.width * 0.95f, size.height * 0.05f), radius = size.width * 0.8f),
            radius = size.width * 0.8f, center = Offset(size.width * 0.95f, size.height * 0.05f))
        drawCircle(Brush.radialGradient(listOf(Mint.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(0f, size.height * 0.7f), radius = size.width * 0.7f),
            radius = size.width * 0.7f, center = Offset(0f, size.height * 0.7f))
        val rnd = java.util.Random(7)
        repeat(36) {
            drawCircle(Color.White.copy(alpha = 0.08f + rnd.nextFloat() * 0.18f), 0.8f + rnd.nextFloat() * 1.8f,
                Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height * 0.45f))
        }
    }
}

/** 玻璃卡片 */
@Composable
fun GlassCard(modifier: Modifier = Modifier, pad: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Glass)
            .border(1.dp, Edge, RoundedCornerShape(20.dp))
            .padding(pad),
        content = content,
    )
}

@Composable
fun SectionTitle(t: String, right: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(4.dp, 14.dp).clip(RoundedCornerShape(2.dp)).background(GoldBrush))
        Spacer(Modifier.width(8.dp))
        androidx.compose.material3.Text(t, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        if (right != null) androidx.compose.material3.Text(right, color = Dim, fontSize = 12.sp)
    }
}

/** 数据小块 */
@Composable
fun StatTile(k: String, v: String, modifier: Modifier = Modifier, accent: Color = Ink, icon: ImageVector? = null) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Glass)
            .border(1.dp, Edge, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { Ico(icon, if (accent == Ink) Dim else accent, 14.dp); Spacer(Modifier.width(5.dp)) }
            androidx.compose.material3.Text(k, color = Dim, fontSize = 12.sp)
        }
        Spacer(Modifier.height(4.dp))
        androidx.compose.material3.Text(v, color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** 渐变主按钮 / 玻璃次按钮 */
@Composable
fun Btn(t: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .height(56.dp)
            .clip(shape)
            .then(if (primary) Modifier.background(GoldBrush) else Modifier.background(Glass).border(1.dp, Edge, shape))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Text(t, color = if (primary) Navy else Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

/** 分段选择 */
@Composable
fun Segmented(items: List<String>, sel: Int, onSel: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x14FFFFFF))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { i, t ->
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .then(if (i == sel) Modifier.background(GoldBrush) else Modifier)
                    .clickable { onSel(i) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Text(t, color = if (i == sel) Navy else Ink, fontSize = 13.sp,
                    fontWeight = if (i == sel) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
            }
        }
    }
}

/** 图标 + 文字的方式卡 */
@Composable
fun MethodCard(icon: ImageVector, t: String, sub: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (on) Gold.copy(alpha = 0.16f) else Color(0x10FFFFFF))
            .border(1.5.dp, if (on) Gold else Edge, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Ico(icon, if (on) Gold else Ink, 24.dp)
        Spacer(Modifier.height(4.dp))
        androidx.compose.material3.Text(t, color = if (on) Gold else Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        androidx.compose.material3.Text(sub, color = Dim, fontSize = 10.sp)
    }
}

/** 圆形图标按钮 */
@Composable
fun RoundBtn(icon: ImageVector, label: String, primary: Boolean, size: Dp = 64.dp, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .then(if (primary) Modifier.background(GoldBrush) else Modifier.background(Glass).border(1.dp, Edge, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            Ico(icon, if (primary) Navy else Ink, 26.dp)
        }
        Spacer(Modifier.height(6.dp))
        androidx.compose.material3.Text(label, color = Dim, fontSize = 12.sp)
    }
}
