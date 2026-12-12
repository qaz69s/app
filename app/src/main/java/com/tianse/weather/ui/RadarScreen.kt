package com.tianse.weather.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianse.weather.data.Http
import com.tianse.weather.data.fmtClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan
import kotlin.math.cos

/** 瓦片下载与内存缓存 */
object TileCache {
    private val cache = object : LruCache<String, ImageBitmap>(260) {}
    private val failed = HashSet<String>()
    private val gate = Semaphore(6)

    fun peek(url: String): ImageBitmap? = cache.get(url)
    fun hasFailed(url: String) = synchronized(failed) { url in failed }

    suspend fun load(url: String): ImageBitmap? {
        cache.get(url)?.let { return it }
        if (hasFailed(url)) return null
        return gate.withPermit {
            cache.get(url) ?: withContext(Dispatchers.IO) {
                try {
                    val bytes = Http.getBytes(url, 10000)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()?.also { cache.put(url, it) }
                } catch (e: Exception) {
                    null
                } ?: run { synchronized(failed) { failed.add(url) }; null }
            }
        }
    }
}

/** CSS: invert(1) hue-rotate(180deg) brightness(.85) contrast(.9)，把高德浅色底图变成深色 */
private val DARK_MAP_FILTER: ColorFilter by lazy {
    // 依次作用的 4x5 矩阵（偏移量以 0..255 计）
    fun mul(b: FloatArray, a: FloatArray): FloatArray { // 先 a 后 b
        val r = FloatArray(20)
        for (i in 0 until 4) {
            for (j in 0 until 4) {
                var s = 0f
                for (k in 0 until 4) s += b[i * 5 + k] * a[k * 5 + j]
                r[i * 5 + j] = s
            }
            var off = b[i * 5 + 4]
            for (k in 0 until 4) off += b[i * 5 + k] * a[k * 5 + 4]
            r[i * 5 + 4] = off
        }
        return r
    }
    val invert = floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)
    val hue = floatArrayOf(
        -0.574f, 1.430f, 0.144f, 0f, 0f,
        0.426f, 0.430f, 0.144f, 0f, 0f,
        0.426f, 1.430f, -0.856f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    val bright = floatArrayOf(0.85f, 0f, 0f, 0f, 0f, 0f, 0.85f, 0f, 0f, 0f, 0f, 0f, 0.85f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)
    val contrast = floatArrayOf(0.9f, 0f, 0f, 0f, 12.75f, 0f, 0.9f, 0f, 0f, 12.75f, 0f, 0f, 0.9f, 0f, 12.75f, 0f, 0f, 0f, 1f, 0f)
    ColorFilter.colorMatrix(ColorMatrix(mul(contrast, mul(bright, mul(hue, invert)))))
}

private data class Frame(val time: Long, val path: String)
private data class Tile(val x: Int, val y: Int, val left: Float, val top: Float)

@Composable
private fun TileImage(url: String, fallback: String?, filter: ColorFilter?, modifier: Modifier) {
    var bmp by remember(url) { mutableStateOf(TileCache.peek(url)) }
    var useFilter by remember(url) { mutableStateOf(true) }
    LaunchedEffect(url) {
        if (bmp == null) {
            bmp = TileCache.load(url)
            if (bmp == null && fallback != null) {
                bmp = TileCache.load(fallback); useFilter = false
            }
        }
    }
    bmp?.let { Image(it, null, modifier, contentScale = ContentScale.FillBounds, colorFilter = if (useFilter) filter else null) }
}

/** 降雨雷达：RainViewer 过去 2 小时雷达回放 + 高德底图（失败回退 ArcGIS 深色底图）。 */
@Composable
fun RadarScreen(lat: Double, lon: Double, name: String, onClose: () -> Unit) {
    val bg = hex("#0f1530")
    val fg = hex("#eef0f8")
    val chip = Color(15, 21, 48, 191)
    var frames by remember { mutableStateOf<List<Frame>>(emptyList()) }
    var host by remember { mutableStateOf("") }
    var idx by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(true) }
    var zoom by remember { mutableIntStateOf(6) }
    var err by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            val j = withContext(Dispatchers.IO) { JSONObject(Http.get("https://api.rainviewer.com/public/weather-maps.json")) }
            val past = j.optJSONObject("radar")?.optJSONArray("past")
            val all = (0 until (past?.length() ?: 0)).mapNotNull { i ->
                past?.optJSONObject(i)?.let { o -> o.optString("path").takeIf { it.isNotEmpty() }?.let { Frame(o.optLong("time"), it) } }
            }
            // 每隔一帧取一帧（约 20 分钟一帧），保留最新帧
            val picked = all.filterIndexed { i, _ -> (all.size - 1 - i) % 2 == 0 }
            if (picked.isEmpty()) throw IllegalStateException("empty")
            host = j.optString("host", "https://tilecache.rainviewer.com")
            frames = picked
            idx = picked.size - 1
            playing = true
        } catch (e: Exception) {
            err = "雷达数据暂时拿不到,稍后再试"
        }
    }
    LaunchedEffect(playing, frames.size) {
        if (!playing || frames.size < 2) return@LaunchedEffect
        while (true) { delay(800); idx = (idx + 1) % frames.size }
    }

    Column(Modifier.fillMaxSize().background(bg).clickable(enabled = false) {}) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(chip).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                WIcon("back", fg, 18.dp, animate = false)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                T("降雨雷达 · $name", 16.sp, fg, FontWeight.SemiBold, maxLines = 1)
                T("过去 2 小时回放,每 20 分钟一帧", 12.sp, fg.copy(alpha = 0.6f))
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(0.dp))) {
            val wDp = maxWidth.value
            val hDp = maxHeight.value
            val world = 256.0 * 2.0.pow(zoom)
            val cx = (lon + 180) / 360 * world
            val latR = lat * PI / 180
            val cy = (1 - ln(tan(latR) + 1 / cos(latR)) / PI) / 2 * world
            val n = 2.0.pow(zoom).toInt()
            val tiles = remember(zoom, wDp, hDp, lat, lon) {
                val out = ArrayList<Tile>()
                val x0 = floor((cx - wDp / 2) / 256).toInt(); val x1 = floor((cx + wDp / 2) / 256).toInt()
                val y0 = floor((cy - hDp / 2) / 256).toInt(); val y1 = floor((cy + hDp / 2) / 256).toInt()
                for (ty in maxOf(0, y0)..minOf(n - 1, y1)) for (tx in x0..x1) {
                    out.add(Tile(((tx % n) + n) % n, ty, (tx * 256 - (cx - wDp / 2)).toFloat(), (ty * 256 - (cy - hDp / 2)).toFloat()))
                }
                out
            }
            // 预取所有帧，播放更顺
            LaunchedEffect(frames, zoom, tiles) {
                if (host.isEmpty()) return@LaunchedEffect
                frames.reversed().forEach { f -> tiles.forEach { t -> scope.launch { TileCache.load("$host${f.path}/256/$zoom/${t.x}/${t.y}/2/1_1.png") } } }
            }
            for (t in tiles) {
                val m = Modifier.offset(t.left.dp, t.top.dp).size(256.dp)
                TileImage(
                    "https://webrd0${1 + (t.x + t.y) % 4}.is.autonavi.com/appmaptile?lang=zh_cn&size=1&scale=1&style=8&x=${t.x}&y=${t.y}&z=$zoom",
                    "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/$zoom/${t.y}/${t.x}",
                    DARK_MAP_FILTER, m,
                )
            }
            val f = frames.getOrNull(idx)
            if (f != null && host.isNotEmpty()) {
                for (t in tiles) {
                    Box(Modifier.offset(t.left.dp, t.top.dp).size(256.dp)) {
                        TileImage("$host${f.path}/256/$zoom/${t.x}/${t.y}/2/1_1.png", null, null, Modifier.fillMaxSize())
                    }
                }
            }
            // 中心点
            Box(
                Modifier.align(Alignment.Center).size(22.dp).clip(CircleShape).background(hex("#f6b44a").copy(alpha = 0.3f)).padding(5.dp)
                    .clip(CircleShape).background(hex("#f6b44a")).border(2.dp, Color.White, CircleShape)
            )
            Column(Modifier.align(Alignment.TopEnd).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("+" to (zoom < 7), "−" to (zoom > 3)).forEach { (s, en) ->
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(chip)
                            .clickable(enabled = en) { zoom = if (s == "+") minOf(7, zoom + 1) else maxOf(3, zoom - 1) },
                        contentAlignment = Alignment.Center,
                    ) { T(s, 20.sp, fg.copy(alpha = if (en) 1f else 0.35f)) }
                }
            }
            if (err.isNotEmpty()) {
                Box(Modifier.align(Alignment.Center).padding(24.dp).clip(RoundedCornerShape(12.dp)).background(Color(15, 21, 48, 217)).padding(16.dp)) {
                    T(err, 14.sp, fg)
                }
            }
            T("雷达 RainViewer · 底图 © 高德地图", 10.sp, fg.copy(alpha = 0.6f), modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp))
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(hex("#f6b44a")).clickable { playing = !playing }, contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(16.dp)) {
                    val k = size.width / 24f
                    val c = hex("#0f1530")
                    if (playing) {
                        drawRect(c, androidx.compose.ui.geometry.Offset(6 * k, 4 * k), androidx.compose.ui.geometry.Size(4 * k, 16 * k))
                        drawRect(c, androidx.compose.ui.geometry.Offset(14 * k, 4 * k), androidx.compose.ui.geometry.Size(4 * k, 16 * k))
                    } else {
                        drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(7 * k, 4 * k); lineTo(20 * k, 12 * k); lineTo(7 * k, 20 * k); close() }, c)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Slider(
                    value = idx.toFloat(),
                    onValueChange = { playing = false; idx = it.toInt().coerceIn(0, maxOf(0, frames.size - 1)) },
                    valueRange = 0f..maxOf(1, frames.size - 1).toFloat(),
                    steps = maxOf(0, frames.size - 2),
                    enabled = frames.size > 1,
                    colors = SliderDefaults.colors(thumbColor = hex("#f6b44a"), activeTrackColor = hex("#f6b44a"), inactiveTrackColor = fg.copy(alpha = 0.2f), activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
                )
                Row(Modifier.fillMaxWidth()) {
                    T(frames.firstOrNull()?.let { fmtClock(it.time * 1000) } ?: "--", 11.sp, fg.copy(alpha = 0.6f))
                    Spacer(Modifier.weight(1f))
                    T(frames.getOrNull(idx)?.let { fmtClock(it.time * 1000) + if (idx == frames.size - 1) " 最新" else "" } ?: "加载中…", 12.sp, fg, FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    T(frames.lastOrNull()?.let { fmtClock(it.time * 1000) } ?: "--", 11.sp, fg.copy(alpha = 0.6f))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.width(56.dp)) {
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Brush.horizontalGradient(listOf("#88ddee", "#0099cc", "#005588", "#ffee00", "#ff4400").map { hex(it) })))
                Row(Modifier.fillMaxWidth().padding(top = 3.dp)) { T("小", 10.sp, fg.copy(alpha = 0.6f)); Spacer(Modifier.weight(1f)); T("大", 10.sp, fg.copy(alpha = 0.6f)) }
            }
        }
    }
}
