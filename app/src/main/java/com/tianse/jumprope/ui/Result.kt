package com.tianse.jumprope.ui

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianse.jumprope.Record
import com.tianse.jumprope.Share
import com.tianse.jumprope.ShareInfo
import com.tianse.jumprope.Stats

/** 成绩页：卡片预览 + 分享/保存 */
@Composable
fun ResultSheet(r: Record, newBest: Boolean, records: List<Record>, onClose: () -> Unit, onAgain: () -> Unit) {
    val ctx = LocalContext.current
    val now = System.currentTimeMillis()
    val bmp = remember(r) {
        Share.card(r, ShareInfo(
            today = Stats.day(records, r.time, 0),
            streak = Stats.streak(records, r.time),
            week = Stats.days(records, r.time, 7),
            newBest = newBest,
        ))
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Bg0)
            .clickable(remember { MutableInteractionSource() }, null) {},
    ) {
        Backdrop()
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (newBest) { Ico(Ic.Star, Gold, 22.dp); Spacer(Modifier.width(6.dp)) }
                Text(if (newBest) "新纪录！" else if (r.time > now - 60_000) "完成！" else "成绩卡",
                    color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Ico(Ic.Close, Dim, 40.dp, Modifier.clip(RoundedCornerShape(50)).clickable { onClose() }.padding(8.dp))
            }
            Spacer(Modifier.height(12.dp))
            Image(
                bmp.asImageBitmap(), contentDescription = "成绩卡",
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(Share.W / Share.H.toFloat())
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, Edge, RoundedCornerShape(20.dp)),
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("存相册", false, Modifier.weight(1f)) {
                    val ok = Share.save(ctx, bmp)
                    Toast.makeText(ctx, if (ok) "已保存到 相册/天色跳绳" else "保存失败，请用分享", Toast.LENGTH_SHORT).show()
                }
                Btn("分享", true, Modifier.weight(1f)) { Share.send(ctx, bmp, r) }
            }
            Spacer(Modifier.height(10.dp))
            Btn("再来一组", false, Modifier.fillMaxWidth()) { onAgain() }
        }
    }
}
