package com.tianse.weather

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.widget.RemoteViews
import com.tianse.weather.data.Sky

/** 2×2 小组件；Wide(4×1) 与 Large(4×2, 12 小时曲线) 继承它，共用渲染逻辑。 */
open class WeatherWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        val pr = goAsync()
        val app = context.applicationContext
        WeatherFetcher.cached(app)?.let { renderAll(app, it, false) }
        Thread {
            try {
                renderAll(app, WeatherFetcher.fetch(app), false)
            } catch (_: Exception) {
                WeatherFetcher.cached(app)?.let { renderAll(app, it, true) }
            } finally {
                pr.finish()
            }
        }.start()
    }

    companion object {
        private val ALL = arrayOf(WeatherWidget::class.java, WeatherWidgetWide::class.java, WeatherWidgetLarge::class.java)

        /** 触发所有已放置小组件的 onUpdate（联网刷新）。 */
        fun refreshAll(context: Context) {
            val app = context.applicationContext
            val mgr = AppWidgetManager.getInstance(app) ?: return
            for (k in ALL) {
                val ids = try { mgr.getAppWidgetIds(ComponentName(app, k)) } catch (_: Exception) { IntArray(0) }
                if (ids.isNotEmpty()) {
                    app.sendBroadcast(Intent(app, k).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
                }
            }
        }

        fun renderAll(c: Context, s: WeatherFetcher.Snapshot, stale: Boolean) {
            val mgr = AppWidgetManager.getInstance(c) ?: return
            render(c, mgr, WeatherWidget::class.java, R.layout.widget_weather, s, stale)
            render(c, mgr, WeatherWidgetWide::class.java, R.layout.widget_wide, s, stale)
            render(c, mgr, WeatherWidgetLarge::class.java, R.layout.widget_large, s, stale)
        }

        private fun render(c: Context, mgr: AppWidgetManager, k: Class<*>, layout: Int, s: WeatherFetcher.Snapshot, stale: Boolean) {
            val ids = try { mgr.getAppWidgetIds(ComponentName(c, k)) } catch (_: Exception) { return }
            if (ids.isEmpty()) return
            val v = RemoteViews(c.packageName, layout)
            v.setTextViewText(R.id.w_city, s.name)
            v.setTextViewText(R.id.w_temp, "${s.temp}°")
            v.setTextViewText(R.id.w_cond, WeatherFetcher.cond(s.code))
            v.setTextViewText(R.id.w_range, if (layout == R.layout.widget_large) "最高 ${s.hi}° · 最低 ${s.lo}°" else "${s.lo}°/${s.hi}°")
            v.setTextViewText(R.id.w_time, (if (stale) "离线 · " else "") + s.time + " 更新")
            v.setImageViewResource(R.id.w_icon, WeatherFetcher.icon(s.code, s.day))
            v.setTextViewText(R.id.w_extra, extra(s, layout != R.layout.widget_weather, layout == R.layout.widget_wide))
            if (layout == R.layout.widget_large) {
                val slots = intArrayOf(R.id.h0, R.id.h1, R.id.h2, R.id.h3, R.id.h4, R.id.h5)
                val icons = intArrayOf(R.id.hi0, R.id.hi1, R.id.hi2, R.id.hi3, R.id.hi4, R.id.hi5)
                val temps = intArrayOf(R.id.ht0, R.id.ht1, R.id.ht2, R.id.ht3, R.id.ht4, R.id.ht5)
                for (i in 0 until 6) {
                    val idx = i * 2 + 1
                    if (idx < s.hTemp.size) {
                        v.setTextViewText(slots[i], s.hTime[idx])
                        v.setTextViewText(temps[i], "${s.hTemp[idx]}°")
                        v.setImageViewResource(icons[i], WeatherFetcher.icon(s.hCode[idx], s.hDay[idx] == 1))
                    }
                }
                if (s.hTemp.size >= 13) v.setImageViewBitmap(R.id.w_curve, curve(s.hTemp))
            }
            v.setOnClickPendingIntent(R.id.w_root, Notifications.openApp(c, 0))
            try {
                mgr.updateAppWidget(ids, v)
            } catch (_: Exception) {
            }
        }

        /** 只显示一条值得看的信息：空气轻度污染以上、或好看的朝晚霞；都没有就显示城市名。 */
        private fun extra(s: WeatherFetcher.Snapshot, roomy: Boolean, showName: Boolean): CharSequence {
            val b = SpannableStringBuilder()
            if (s.aqi > 100) {
                b.append("●")
                b.setSpan(ForegroundColorSpan(WeatherFetcher.aqiColor(s.aqi)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                b.append(" 空气").append(WeatherFetcher.aqiLabel(s.aqi)).append(" ").append(s.aqi.toString())
            } else if (roomy && s.glow >= 60 && s.glowTime.isNotEmpty()) {
                b.append(if (s.glowDusk) "晚霞 " else "朝霞 ").append(s.glowTime).append(" ").append(Sky.glowLabel(s.glow))
            } else if (showName) {
                b.append(s.name)
            }
            return b
        }

        private fun curve(t: IntArray): Bitmap {
            val w = 600
            val h = 90
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val cv = Canvas(b)
            val n = minOf(t.size, 13)
            var mn = Int.MAX_VALUE
            var mx = Int.MIN_VALUE
            for (i in 0 until n) { mn = minOf(mn, t[i]); mx = maxOf(mx, t[i]) }
            val span = maxOf(mx - mn, 1).toFloat()
            val pad = 50f
            val xs = FloatArray(n) { pad + it * (w - pad * 2) / (n - 1) }
            val ys = FloatArray(n) { (1f - (t[it] - mn) / span) * (h - 28) + 14f }
            val line = Path().apply {
                moveTo(xs[0], ys[0])
                for (i in 1 until n) {
                    val cx = (xs[i - 1] + xs[i]) / 2f
                    cubicTo(cx, ys[i - 1], cx, ys[i], xs[i], ys[i])
                }
            }
            val area = Path().apply {
                addPath(line)
                lineTo(xs[n - 1], h.toFloat())
                lineTo(xs[0], h.toFloat())
                close()
            }
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.argb(90, 246, 180, 74), Color.argb(0, 246, 180, 74), Shader.TileMode.CLAMP)
            }
            cv.drawPath(area, fill)
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 5f
                strokeCap = Paint.Cap.ROUND
                color = Color.rgb(246, 180, 74)
            }
            cv.drawPath(line, st)
            return b
        }
    }
}

/** 4×1 横条 */
class WeatherWidgetWide : WeatherWidget()

/** 4×2 带 12 小时曲线 */
class WeatherWidgetLarge : WeatherWidget()
