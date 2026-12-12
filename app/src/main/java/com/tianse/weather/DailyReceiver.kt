package com.tianse.weather

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Calendar

/** 每日天气推送：开机/升级后重新排期；到点联网取数并发通知。 */
class DailyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                schedule(app)
                RainReceiver.schedule(app)
            }
            ACTION -> {
                val pr = goAsync()
                Thread {
                    try {
                        notify(app, WeatherFetcher.fetch(app))
                        WeatherWidget.refreshAll(app)
                    } catch (_: Exception) {
                    } finally {
                        schedule(app)
                        pr.finish()
                    }
                }.start()
            }
        }
    }

    companion object {
        const val ACTION = "com.tianse.weather.DAILY"
        const val CHANNEL = "daily"
        private const val NOTIFY_ID = 1001

        fun notify(c: Context, s: WeatherFetcher.Snapshot) {
            val evening = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) >= 17
            val lo = if (evening) s.loTomorrow else s.lo
            val hi = if (evening) s.hiTomorrow else s.hi
            val code = if (evening) s.codeTomorrow else s.code
            val pop = if (evening) s.popTomorrow else s.pop
            val body = StringBuilder()
            body.append(if (evening) "明天" else "今天").append(" ").append(WeatherFetcher.cond(code))
                .append(",").append(lo).append("° ~ ").append(hi).append("°")
            if (pop >= 30) body.append(",降水概率 ").append(pop).append("%")
            body.append("。")
            body.append(
                when {
                    WeatherFetcher.wet(code) || pop >= 50 -> "出门记得带伞。"
                    WeatherFetcher.snowy(code) -> "路面可能结冰,注意防滑。"
                    lo <= 5 -> "早晚很冷,多穿一件。"
                    hi - lo >= 10 -> "早晚温差大,带件外套。"
                    else -> "适合出门。"
                }
            )
            Notifications.ensureChannel(c, CHANNEL, "每日天气", NotificationManager.IMPORTANCE_DEFAULT)
            val b = NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_weather)
                .setContentTitle("${s.name} · 此刻 ${s.temp}° ${WeatherFetcher.cond(s.code)}")
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(Notifications.openApp(c, 1))
                .setAutoCancel(true)
            try {
                NotificationManagerCompat.from(c).notify(NOTIFY_ID, b.build())
            } catch (_: SecurityException) {
            }
        }

        private fun alarmIntent(c: Context): PendingIntent =
            PendingIntent.getBroadcast(c, 2, Intent(c, DailyReceiver::class.java).setAction(ACTION), Notifications.FLAGS_IMMUTABLE_UPDATE)

        fun schedule(c: Context) {
            val p = WeatherFetcher.prefs(c)
            val am = c.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = alarmIntent(c)
            am.cancel(pi)
            if (p.getBoolean("notify", false)) {
                val t = Calendar.getInstance()
                t.set(Calendar.HOUR_OF_DAY, p.getInt("hour", 7))
                t.set(Calendar.MINUTE, p.getInt("minute", 30))
                t.set(Calendar.SECOND, 0)
                t.set(Calendar.MILLISECOND, 0)
                if (t.timeInMillis <= System.currentTimeMillis() + 60_000) t.add(Calendar.DAY_OF_YEAR, 1)
                // 非精确闹钟（10 分钟窗口），无需 SCHEDULE_EXACT_ALARM 权限
                am.setWindow(AlarmManager.RTC_WAKEUP, t.timeInMillis, 600_000L, pi)
            }
        }
    }
}
