package com.tianse.weather

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ActivityScenario
import com.tianse.weather.data.City
import com.tianse.weather.data.Store
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/** 端到端：已有城市时启动，真实联网 Open-Meteo，解析并渲染全部卡片（无网络时应显示错误占位而非空白）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
class AppLiveLoadTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    @Test
    fun seededCityLoadsAndRenders() {
        // 沙箱经 HTTP 代理出网；JVM 不会自动读取环境变量里的代理
        (System.getenv("HTTPS_PROXY") ?: System.getenv("https_proxy"))?.let {
            val u = java.net.URI(it)
            System.setProperty("https.proxyHost", u.host); System.setProperty("https.proxyPort", u.port.toString())
            System.setProperty("http.proxyHost", u.host); System.setProperty("http.proxyPort", u.port.toString())
        }
        Store(RuntimeEnvironment.getApplication()).saveFavs(listOf(City("bj", "北京", "北京市", 39.9042, 116.4074)))
        val sc = ActivityScenario.launch(MainActivity::class.java)
        rule.mainClock.autoAdvance = false
        var loaded = false
        var failed = false
        for (i in 0 until 60) {
            Thread.sleep(500)
            shadowOf(android.os.Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeBy(500)
            loaded = rule.onAllNodesWithText("此刻详情").fetchSemanticsNodes().isNotEmpty()
            failed = rule.onAllNodesWithText("暂时拿不到北京的天气,下拉重试").fetchSemanticsNodes().isNotEmpty()
            if (loaded || failed) break
        }
        println("LIVE loaded=$loaded failed=$failed")
        println("TREE>>" + rule.onRoot(useUnmergedTree = true).printToString())
        rule.onNodeWithText("北京").assertExists()
        assert(loaded || failed) { "既没有数据也没有错误提示（空白）" }
        sc.close()
    }
}
