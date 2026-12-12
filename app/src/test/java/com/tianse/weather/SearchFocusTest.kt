package com.tianse.weather

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
class SearchFocusTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun searchFieldTakesFocusAndText() {
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(2000)
        rule.onNodeWithText("添加城市").performClick()
        rule.mainClock.advanceTimeBy(1500)
        val f = rule.onNode(hasSetTextAction())
        println("FOCUSED>>" + f.fetchSemanticsNode().config.toString())
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; rule.mainClock.advanceTimeBy(1000)
        rule.onNodeWithText("添加城市").performClick(); rule.mainClock.advanceTimeBy(100)
        f.performTouchInput { click() }
        rule.mainClock.advanceTimeBy(500)
        println("FOCUSED2>>" + f.fetchSemanticsNode().config.toString())
        f.performTextInput("上海")
        rule.mainClock.advanceTimeBy(500)
        f.assertIsFocused(); f.assertTextEquals("上海")
    }
}
