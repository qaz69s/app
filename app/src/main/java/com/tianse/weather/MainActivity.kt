package com.tianse.weather

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import com.tianse.weather.ui.MainViewModel
import com.tianse.weather.ui.TianseApp

/** 唯一的 Activity；启动入口由 manifest 里的 activity-alias 提供（动态图标）。 */
class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }
        requestHighRefreshRate()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TianseApp(vm)
            }
        }
    }

    /** 申请屏幕最高刷新率（如 120Hz）：在当前分辨率的显示模式里选刷新率最高的一个。 */
    private fun requestHighRefreshRate() {
        try {
            @Suppress("DEPRECATION")
            val d = if (android.os.Build.VERSION.SDK_INT >= 30) display else windowManager.defaultDisplay
            d ?: return
            val cur = d.mode
            val best = d.supportedModes
                .filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
                .maxByOrNull { it.refreshRate } ?: return
            val lp = window.attributes
            lp.preferredDisplayModeId = best.modeId
            lp.preferredRefreshRate = best.refreshRate
            window.attributes = lp
        } catch (_: Exception) {}
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        vm.refreshCurrent(false)
    }

    override fun onStop() {
        super.onStop()
        foreground = false
        // 离开前台后再切换桌面图标，避免当前界面被系统关闭
        val app = applicationContext
        Thread {
            try {
                val at = WeatherFetcher.prefs(app).getLong("snapAt", 0L)
                val s = if (System.currentTimeMillis() - at > 30 * 60_000L) WeatherFetcher.fetch(app) else WeatherFetcher.cached(app)
                IconSwitcher.apply(app, s)
            } catch (_: Exception) {
                try { IconSwitcher.apply(app, WeatherFetcher.cached(app)) } catch (_: Exception) {}
            }
        }.start()
    }

    companion object {
        @Volatile
        @JvmStatic
        var foreground = false
    }
}
