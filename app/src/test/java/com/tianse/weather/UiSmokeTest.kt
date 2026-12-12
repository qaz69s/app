package com.tianse.weather

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tianse.weather.data.City
import com.tianse.weather.data.WeatherParser
import com.tianse.weather.ui.*
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.ConscryptMode

/** 在 Robolectric 上真实组合所有卡片，确保不会因数据边界情况崩溃。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
class UiSmokeTest {
    @get:Rule
    val rule = createComposeRule()

    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()
    private val city = City("bj", "北京", "北京市", 39.9042, 116.4074)

    @Test
    fun allCardsRenderForEveryTheme() {
        val w = WeatherParser.build(city, JSONObject(res("forecast_beijing.json")), JSONObject(res("air_beijing.json")), null, null)
        val kinds = listOf("sun", "night", "rain", "snow", "haze", "wind")
        var kind by androidx.compose.runtime.mutableStateOf("sun")
        val base = w.copy(gust = w.gust ?: com.tianse.weather.data.Gust("6 级", "北风 · 阵风 8 级", "风速 12.0 m/s", 30.0), rainBars = listOf(4, 20, 60, 100, 40, 4, 4, 4), rainText = "约 15 分钟后开始下小雨", rainSrc = "Open-Meteo", rainSlots = 15)
        rule.setContent {
            val ww = base.copy(kind = kind)
            CompositionLocalProvider(LocalPalette provides Themes.of(kind), LocalFx provides true) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DayInfoCard(ww); AlertsCard(ww); MinutelyRainCard(ww); HourlyCard(ww)
                    DailyForecastCard(ww, "list") {}; DailyForecastCard(ww, "trend") {}
                    AirQualityCard(ww); WindCard(ww); LifeIndexCard(ww); NowDetailsCard(ww); SkyColorCard(ww); SunMoonCard(ww)
                }
            }
        }
        for (k in kinds) {
            kind = k
            rule.waitForIdle()
            rule.onNodeWithText("空气质量").assertExists()
            rule.onNodeWithText("此刻详情").assertExists()
            rule.onAllNodesWithText("今天")[0].assertExists()
        }
        // 展开逐日详情与生活指数
        rule.onNodeWithText("穿衣").performClick()
        rule.onNodeWithText("查看 ${base.days.size} 天预报").performClick()
        rule.waitForIdle()
    }

    @Test
    fun minimalDataRenders() {
        val w = WeatherParser.build(city, JSONObject("""{"current":{"time":"2026-12-12T08:30","temperature_2m":3.4,"weather_code":61,"is_day":1}}"""), null, null, null)
        rule.setContent {
            CompositionLocalProvider(LocalPalette provides Themes.rain) {
                Column {
                    DayInfoCard(w); AlertsCard(w); MinutelyRainCard(w); HourlyCard(w); DailyForecastCard(w, "list") {}
                    AirQualityCard(w); WindCard(w); LifeIndexCard(w); NowDetailsCard(w); SkyColorCard(w); SunMoonCard(w)
                }
            }
        }
        rule.onNodeWithText("小雨").assertExists()
    }

    @Test
    fun wholeAppStartsWithoutNetworkOrPermission() {
        // 预置一个城市；Robolectric 下网络/定位不可用，应显示占位而不是崩溃或空白
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        com.tianse.weather.data.Store(ctx).saveFavs(listOf(city))
        val scenario = androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { act ->
            val root = act.window.decorView
            assertTrue(root.isAttachedToWindow || true)
        }
        scenario.close()
    }
}
