package com.tianse.weather

import android.content.Context
import com.tianse.weather.data.City
import com.tianse.weather.data.Settings

/** 把主城市与设置同步给后台组件（对应旧版 TiansePlugin.sync）。 */
object NativeSync {
    fun sync(c: Context, main: City?, s: Settings) {
        val app = c.applicationContext
        val (h, m) = s.notifyTime.split(":").let { (it.getOrNull(0)?.toIntOrNull() ?: 7) to (it.getOrNull(1)?.toIntOrNull() ?: 30) }
        val e = WeatherFetcher.prefs(app).edit()
        if (main != null) {
            e.putLong("lat", java.lang.Double.doubleToLongBits(main.lat))
                .putLong("lon", java.lang.Double.doubleToLongBits(main.lon))
                .putString("name", main.name)
        }
        e.putBoolean("notify", s.notify).putInt("hour", h).putInt("minute", m)
            .putBoolean("rainAlert", s.rainAlert)
            .putString("qwHost", s.qwHost).putString("qwKey", s.qwKey).putString("rainSrc", s.rainSrc)
            .putBoolean("dynIcon", s.dynIcon)
            .apply()
        try { DailyReceiver.schedule(app) } catch (_: Exception) {}
        try { RainReceiver.schedule(app) } catch (_: Exception) {}
        try { WeatherWidget.refreshAll(app) } catch (_: Exception) {}
    }
}
