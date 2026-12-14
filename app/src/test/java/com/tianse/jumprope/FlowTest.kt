package com.tianse.jumprope

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class FlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun advance(sec: Int) {
        repeat(sec) {
            ShadowSystemClock.advanceBy(Duration.ofSeconds(1))
            rule.mainClock.advanceTimeBy(1000)
        }
        rule.mainClock.advanceTimeBy(300)
    }

    private fun run(mode: String, sec: Int) {
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText(mode).performClick()
        rule.mainClock.advanceTimeBy(200)
        rule.onNodeWithText("剩余", substring = false).let { if (mode != "自由") it.assertExists() }
        rule.onNodeWithText("开始跳绳").performClick()
        advance(4)
        println("RUNNING " + rule.onRoot().printToString())
        rule.onNodeWithText("点击 +1 · 长按 −1").performClick()
        advance(sec)
        println("END " + rule.onRoot().printToString())
    }

    @Test fun timed30() {
        run("30秒", 32)
        rule.onNodeWithText("分享").assertExists()
        rule.onNodeWithText("存相册").performClick()
        rule.onNodeWithText("再来一组").assertExists()
    }

    @Test fun timed1m() {
        run("1分钟", 62)
        rule.onNodeWithText("分享").assertExists()
    }

    @Test fun stats() {
        rule.onNodeWithText("📊  统计").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("打卡日历").assertExists()
    }

    @Test fun free() {
        run("自由", 5)
        rule.onNodeWithText("暂停").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("完成").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("分享").assertExists()
    }
}
