package com.tianse.weather

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Calendar

/** 降雨提醒：约每 30 分钟检查一次主城市未来 2 小时降水，23:00~7:00 免打扰。 */
class RainReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        if (ACTION != intent.action) return
        val pr = goAsync()
        Thread {
            try {
                val s = WeatherFetcher.fetch(app)
                WeatherWidget.renderAll(app, s, false)
                check(app, s, false)
            } catch (_: Exception) {
            } finally {
                pr.finish()
            }
        }.start()
    }

    companion object {
        const val ACTION = "com.tianse.weather.RAIN_CHECK"
        const val CHANNEL = "rain"
        private const val START_MM = 0.2
        private const val NOTIFY_ID = 1002

        /** 返回提示文案（无雨返回 null）。force=true 时只计算不发通知（用于“现在检查一次”）。 */
        fun check(c: Context, s: WeatherFetcher.Snapshot, force: Boolean): String? {
            val r = s.rain15
            if (r.isEmpty()) return null
            val p = WeatherFetcher.prefs(c)
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val rainingNow = r[0] >= START_MM
            if (!force && !rainingNow && !s.radar && s.pop2h < 40) return null
            val start = r.indexOfFirst { it >= START_MM }
            if (start < 0) {
                p.edit().putBoolean("rainOn", false).apply()
                return null
            }
            var end = start
            var peak = 0.0
            while (end < r.size && r[end] >= 0.05) {
                peak = maxOf(peak, r[end]); end++
            }
            val strength = if (peak * 4 >= 8) "大雨" else if (peak * 4 >= 2.5) "中雨" else "小雨"
            val timeAt = { i: Int -> s.rain15Time.getOrNull(i) ?: "" }
            val msg = if (rainingNow) {
                if (end >= r.size) "正在下$strength,未来 2 小时内不会停。" else "正在下$strength,预计 ${timeAt(end)} 前后停。"
            } else {
                val mins = start * 15
                val dur = if (end >= r.size) "持续 2 小时以上" else "约持续 ${(end - start) * 15} 分钟"
                (if (mins <= 15) "15 分钟内" else "约 $mins 分钟后(${timeAt(start)})") + "开始下$strength,$dur。出门记得带伞。"
            }
            if (force) return msg
            val already = p.getBoolean("rainOn", false)
            p.edit().putBoolean("rainOn", true).apply()
            if (!already && hour in 7..22) post(c, "${s.name} · 降雨提醒", msg)
            return msg
        }

        fun post(c: Context, title: String, msg: String) {
            Notifications.ensureChannel(c, CHANNEL, "降雨提醒", NotificationManager.IMPORTANCE_HIGH)
            val b = NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_weather)
                .setContentTitle(title)
                .setContentText(msg)
                .setStyle(NotificationCompat.BigTextStyle().bigText(msg))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(Notifications.openApp(c, 3))
                .setAutoCancel(true)
            try {
                NotificationManagerCompat.from(c).notify(NOTIFY_ID, b.build())
            } catch (_: SecurityException) {
            }
        }

        private fun alarmIntent(c: Context): PendingIntent =
            PendingIntent.getBroadcast(c, 4, Intent(c, RainReceiver::class.java).setAction(ACTION), Notifications.FLAGS_IMMUTABLE_UPDATE)

        fun schedule(c: Context) {
            val am = c.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = alarmIntent(c)
            am.cancel(pi)
            if (WeatherFetcher.prefs(c).getBoolean("rainAlert", false)) {
                am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 60_000, 1_800_000L, pi)
            }
        }
    }
}
