package com.tianse.weather

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/** 首次启动（无城市、无定位权限、无网络）：必须显示引导界面而不是空白。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
class AppFirstRunTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun firstRunShowsOnboardingNotBlank() {
        // 背景/图标是无限动画，测试里手动推进时钟
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(2000)
        println("TREE>>" + rule.onRoot(useUnmergedTree = true).printToString())
        rule.onNodeWithText("天色天气").assertExists()
        rule.onNodeWithText("添加城市").assertExists().performClick()
        rule.mainClock.advanceTimeBy(1000)
        rule.onNodeWithText("搜索城市").assertExists()
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.mainClock.advanceTimeBy(1000)
    }
}
