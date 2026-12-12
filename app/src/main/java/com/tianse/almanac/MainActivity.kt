package com.tianse.almanac

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.core.view.WindowInsetsControllerCompat
import com.tianse.almanac.ui.AlmanacApp

/** 唯一的 Activity：全面屏、透明状态栏 / 导航栏，返回键先关菜单和弹层再退出（BackHandler）。 */
class MainActivity : ComponentActivity() {
    /** 每次回到前台 +1，界面借此检查日期是否跨天、重新计算天色 */
    val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = lp
        }
        Holidays.load(applicationContext)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                AlmanacApp(resumeTick.intValue, onBars = ::setBars)
            }
        }
    }

    /** 亮色天空时状态栏 / 导航栏图标改为深色 */
    private fun setBars(light: Boolean) {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.isAppearanceLightStatusBars = light
        c.isAppearanceLightNavigationBars = light
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }
}
