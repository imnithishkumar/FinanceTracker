package com.nerdants.financetracker.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nerdants.financetracker.ui.design.LaunchIntro
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LaunchIntroTest {
    @get:Rule val rule = createComposeRule()

    @Test fun playsOnceThenLeavesTheAppUsable() {
        var taps = 0
        rule.mainClock.autoAdvance = false
        val restoration = StateRestorationTester(rule)
        restoration.setContent { LaunchIntro { Box(Modifier.fillMaxSize()) { Button({ taps++ }) { Text("Home") } } } }
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("launch-intro").assertExists()
        rule.mainClock.advanceTimeBy(1_500)
        rule.onNodeWithTag("launch-intro").assertDoesNotExist()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithText("Home").performClick()
        rule.runOnIdle { assertEquals(1, taps) }
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithTag("launch-intro").assertDoesNotExist()
    }

    /** Nothing may keep the user out of the app, not even a splash screen that never reports back. */
    @Test fun doesNotWaitForeverForTheSplashScreen() {
        rule.setContent { LaunchIntro({ false }) { Text("Home") } }
        rule.waitUntil(5_000) { rule.onAllNodesWithTagCount("launch-intro") == 0 }
        rule.onNodeWithText("Home").assertExists()
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTagCount(tag: String) =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().size
}
