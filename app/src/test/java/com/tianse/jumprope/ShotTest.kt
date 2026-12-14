package com.tianse.jumprope

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 生成界面截图到 app/build/shots */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w400dp-h880dp-xxhdpi")
class ShotTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val dir = File("build/shots").apply { mkdirs() }

    private fun shot(name: String) {
        rule.mainClock.advanceTimeBy(800)
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { v.draw(android.graphics.Canvas(b)) }
        File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun shots() {
        val store = Store(rule.activity)
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        listOf(0, 0, 1, 2, 3, 5, 6, 8, 9, 10, 12, 15, 16, 20).forEachIndexed { i, back ->
            store.add(Record(now - back * day - i * 60_000L, 120 + (i * 37) % 260, 60 + (i * 13) % 120, 150 + i * 3, i % 3))
        }
        rule.activityRule.scenario.recreate()
        rule.mainClock.autoAdvance = false
        shot("1_home")
        rule.onNodeWithText("📊  统计").performClick()
        shot("2_stats")
        rule.onNodeWithText("⏱  训练").performClick()
        rule.onNodeWithText("点按计数").performClick()
        rule.onNodeWithText("开始跳绳").performClick()
        rule.mainClock.advanceTimeBy(1200)
        shot("3_ready")
        rule.mainClock.advanceTimeBy(3000)
        repeat(57) { rule.onNodeWithText("点击 +1 · 长按 −1").performClick(); rule.mainClock.advanceTimeBy(300) }
        shot("4_running")
        rule.onNodeWithText("完成").performClick()
        rule.mainClock.advanceTimeBy(1000)
        shot("5_result")

        val recs = store.load()
        val r = Record(now, 386, 180, 172, 2)
        val card = Share.card(r, ShareInfo(Stats.day(recs, now, 0), Stats.streak(recs, now), Stats.days(recs, now, 7), true))
        File(dir, "6_card.png").outputStream().use { card.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
