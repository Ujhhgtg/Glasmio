package io.github.neoruaa.glasmio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GlasmioIndicationTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun pressHighlightsWholeControlAndReleaseRestoresIt() {
        rule.setContent {
            GlasmioTheme(isDark = false) {
                Box(Modifier.size(100.dp).background(Color.White).clickable {}.testTag("control"))
            }
        }
        rule.mainClock.autoAdvance = false
        val control = rule.onNodeWithTag("control")
        control.performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(32)
        val pressed = control.captureToImage().toPixelMap()
        val corner = pressed[4, 4]
        val center = pressed[pressed.width / 2, pressed.height / 2]
        assertTrue(center.red < 0.95f)
        assertEquals(center, corner)
        control.performTouchInput { up() }
        rule.mainClock.advanceTimeBy(250)
        val released = control.captureToImage().toPixelMap()
        assertEquals(Color.White, released[released.width / 2, released.height / 2])
    }

    @Test
    fun disabledControlDoesNotHighlight() {
        rule.setContent {
            GlasmioTheme(isDark = false) {
                Box(Modifier.size(100.dp).background(Color.White).clickable(enabled = false) {}.testTag("control"))
            }
        }
        val control = rule.onNodeWithTag("control")
        control.performTouchInput { down(center) }
        val pressed = control.captureToImage().toPixelMap()
        assertEquals(Color.White, pressed[pressed.width / 2, pressed.height / 2])
        control.performTouchInput { cancel() }
    }

    @Test
    fun darkControlHighlightsAndCancellationClearsIt() {
        rule.setContent {
            GlasmioTheme(isDark = true) {
                Box(Modifier.size(100.dp).background(Color.Black).clickable {}.testTag("control"))
            }
        }
        rule.mainClock.autoAdvance = false
        val control = rule.onNodeWithTag("control")
        control.performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(32)
        val pressed = control.captureToImage().toPixelMap()
        assertTrue(pressed[pressed.width / 2, pressed.height / 2].red > 0.05f)
        control.performTouchInput { cancel() }
        rule.mainClock.advanceTimeBy(250)
        val released = control.captureToImage().toPixelMap()
        assertEquals(Color.Black, released[released.width / 2, released.height / 2])
    }
}
