package com.tianse.almanac

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.util.Calendar

/**
 * 桌面小组件（4×2）：时钟 + 今日农历 / 干支 / 宜忌。
 * 原版要等 App 把 120 天数据同步过来；原生版直接在本机计算当天黄历，装上即可显示。
 * 每天零点（AlarmManager）以及系统改时间 / 改时区 / 开机 / 升级后刷新。
 */
open class AlmanacWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        renderAll(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_MIDNIGHT, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> renderAll(context)
        }
    }

    companion object {
        const val ACTION_MIDNIGHT = "com.tianse.almanac.MIDNIGHT"

        @JvmStatic
        fun renderAll(ctx: Context) {
            val c = ctx.applicationContext
            try {
                Holidays.load(c)
                val mgr = AppWidgetManager.getInstance(c)
                val day = try { Almanac.brief(Almanac.Ymd.today()) } catch (_: Exception) { null }
                render(c, mgr, AlmanacWidget::class.java, R.layout.widget_almanac, day)
                render(c, mgr, AlmanacWidgetSmall::class.java, R.layout.widget_almanac_small, day)
            } catch (_: Exception) {}
            scheduleMidnight(c)
        }

        private fun render(c: Context, mgr: AppWidgetManager, k: Class<*>, layout: Int, d: Almanac.Brief?) {
            val ids = mgr.getAppWidgetIds(ComponentName(c, k))
            if (ids.isEmpty()) return
            val v = RemoteViews(c.packageName, layout)
            if (d != null) {
                v.setTextViewText(R.id.w_lunar, d.l + if (d.f.isEmpty()) "" else "  " + d.f)
                v.setTextViewText(R.id.w_gz, if (layout == R.layout.widget_almanac) d.g + "  " + d.c else d.c)
                v.setTextViewText(R.id.w_yi, "宜  " + d.yi)
                v.setTextViewText(R.id.w_ji, "忌  " + d.ji)
            } else {
                v.setTextViewText(R.id.w_lunar, "天色黄历")
                v.setTextViewText(R.id.w_gz, "")
                v.setTextViewText(R.id.w_yi, "")
                v.setTextViewText(R.id.w_ji, "")
            }
            val open = Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            v.setOnClickPendingIntent(R.id.w_root, pi)
            mgr.updateAppWidget(ids, v)
        }

        private fun scheduleMidnight(c: Context) {
            try {
                val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val i = Intent(c, AlmanacWidget::class.java).setAction(ACTION_MIDNIGHT)
                val pi = PendingIntent.getBroadcast(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val k = Calendar.getInstance()
                k.add(Calendar.DAY_OF_MONTH, 1)
                k.set(Calendar.HOUR_OF_DAY, 0); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 5); k.set(Calendar.MILLISECOND, 0)
                am.set(AlarmManager.RTC, k.timeInMillis, pi)
            } catch (_: Exception) {}
        }
    }
}

/** 小号桌面小组件（2×2） */
class AlmanacWidgetSmall : AlmanacWidget()
