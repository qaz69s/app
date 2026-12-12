package com.tianse.almanac

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nlf.calendar.Solar
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import java.util.Calendar

/** 冒烟测试：启动后显示今天的农历日期；能打开"查日子"和"设置"。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
class AppSmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun showsTodayLunarDate() {
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(1500)
        val c = Calendar.getInstance()
        val l = Solar.fromYmd(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)).lunar
        val md = (if (l.month < 0) "闰" else "") + l.monthInChinese + "月" + l.dayInChinese
        println("TODAY LUNAR >> $md")
        rule.onNodeWithText(md).assertExists()
        rule.onNodeWithText("今天").assertExists()
        rule.onNodeWithText("时辰吉凶").assertExists()
        rule.onNodeWithText("吉神方位").assertExists()

        rule.onNodeWithText("今天").performClick()
        rule.onNodeWithText("${c.get(Calendar.YEAR)}年${c.get(Calendar.MONTH) + 1}月 ▾").performClick()
        rule.mainClock.advanceTimeBy(1000)
        rule.onNodeWithText("择吉日 · 未来 120 天").assertExists()
        rule.onNodeWithText("嫁娶").performClick()
        rule.mainClock.advanceTimeBy(1000)
        assert(rule.onAllNodesWithText("黄道", substring = true).fetchSemanticsNodes().isNotEmpty() ||
            rule.onAllNodesWithText("黑道", substring = true).fetchSemanticsNodes().isNotEmpty() ||
            rule.onAllNodesWithText("没有合适的日子").fetchSemanticsNodes().isNotEmpty())
        rule.onNodeWithText("完成").performClick()
        rule.mainClock.advanceTimeBy(1000)
    }
}
