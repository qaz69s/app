package com.tianse.jumprope

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import com.tianse.jumprope.ui.JumpApp

class MainActivity : ComponentActivity() {
    private val counter = Counter()
    private lateinit var sensor: JumpSensor

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        Crash.install(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        sensor = JumpSensor(this) { counter.jump() }
        val store = Store(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                JumpApp(counter, sensor, store)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // 切到后台自动暂停
        if (counter.phase == Phase.Running || counter.phase == Phase.Ready) counter.phase = Phase.Paused
        sensor.stop()
    }
}
