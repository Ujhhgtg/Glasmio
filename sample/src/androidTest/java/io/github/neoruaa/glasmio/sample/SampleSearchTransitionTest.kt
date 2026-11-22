package io.github.neoruaa.glasmio.sample

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SampleSearchTransitionTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun bottomBarStaysComposedFromTheFirstSearchFrame() {
        rule.waitForIdle()
        rule.onNodeWithTag("sample-bottom-bar").assertExists()
        rule.mainClock.autoAdvance = false
        try {
            rule.onNodeWithContentDescription("Search").performClick()
            rule.onNodeWithTag("sample-bottom-bar").assertExists()
            repeat(8) {
                rule.mainClock.advanceTimeByFrame()
                rule.onNodeWithTag("sample-bottom-bar").assertExists()
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }
}
