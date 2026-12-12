package com.tianse.weather

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** 桌面图标随天气切换：启用对应的 activity-alias，禁用其余。仅在 App 不在前台时切换。 */
object IconSwitcher {
    private val KINDS = arrayOf("sun", "partly", "cloud", "rain", "snow", "night")

    fun kindOf(c: Int, day: Boolean): String = when {
        WeatherFetcher.snowy(c) -> "snow"
        WeatherFetcher.wet(c) -> "rain"
        c == 3 || c == 45 || c == 48 -> "cloud"
        !day -> "night"
        c == 1 || c == 2 -> "partly"
        else -> "sun"
    }

    fun apply(c: Context, s: WeatherFetcher.Snapshot?) {
        val p = WeatherFetcher.prefs(c)
        val want = if (!p.getBoolean("dynIcon", false) || s == null) "default" else kindOf(s.code, s.day)
        if (want == p.getString("iconNow", "default")) return
        val pm = c.packageManager
        val pkg = c.packageName
        // 先启用目标，再禁用其它，保证任何时刻至少有一个启动入口
        set(pm, pkg, if (want == "default") ".IconDefault" else ".Icon_$want", true)
        if (want != "default") set(pm, pkg, ".IconDefault", false)
        for (k in KINDS) if (k != want) set(pm, pkg, ".Icon_$k", false)
        p.edit().putString("iconNow", want).apply()
    }

    private fun set(pm: PackageManager, pkg: String, alias: String, on: Boolean) {
        try {
            pm.setComponentEnabledSetting(
                ComponentName(pkg, pkg + alias),
                if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        } catch (_: Exception) {
        }
    }
}
