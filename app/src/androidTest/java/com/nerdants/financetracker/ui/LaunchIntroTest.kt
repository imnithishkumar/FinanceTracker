package com.nerdants.financetracker.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nerdants.financetracker.ui.design.LaunchIntro
import com.nerdants.financetracker.ui.design.LocalLaunchReady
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
        restoration.setContent { LaunchIntro { Ready(); Box(Modifier.fillMaxSize()) { Button({ taps++ }) { Text("Home") } } } }
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("launch-intro").assertExists()
        rule.mainClock.advanceTimeBy(2_500)
        rule.onNodeWithTag("launch-intro").assertDoesNotExist()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithText("Home").performClick()
        rule.runOnIdle { assertEquals(1, taps) }
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithTag("launch-intro").assertDoesNotExist()
    }

    @Test fun staysUntilTheAppHasLoaded() {
        var loaded by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent { LaunchIntro { if (loaded) Ready(); Text("Home") } }
        rule.mainClock.advanceTimeBy(2_500)
        rule.onNodeWithTag("launch-intro").assertExists()
        loaded = true
        rule.mainClock.advanceTimeBy(1_500)
        rule.onNodeWithTag("launch-intro").assertDoesNotExist()
    }

    @Composable private fun Ready() { val ready = LocalLaunchReady.current; LaunchedEffect(Unit) { ready() } }

    /** Nothing may keep the user out of the app, not even a splash screen or data that never arrive. */
    @Test fun doesNotWaitForeverForTheSplashScreen() {
        rule.setContent { LaunchIntro({ false }) { Text("Home") } }
        rule.waitUntil(20_000) { rule.onAllNodesWithTagCount("launch-intro") == 0 }
        rule.onNodeWithText("Home").assertExists()
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTagCount(tag: String) =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().size
}
