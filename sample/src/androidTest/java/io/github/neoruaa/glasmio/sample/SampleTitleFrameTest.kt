package io.github.neoruaa.glasmio.sample

import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
class SampleTitleFrameTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun switchingFromHomeToSettingsDoesNotFlashTheCompactHomeTitle() {
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        rule.waitUntil(30_000) {
            rule.onAllNodes(tab and hasContentDescription("Home") and isSelected())
                .fetchSemanticsNodes(atLeastOneRootRequired = false).size == 1 &&
                rule.onAllNodesWithTag("component-catalog").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        rule.waitForIdle()
        var statusHeight = 0
        rule.activityRule.scenario.onActivity { activity ->
            statusHeight = requireNotNull(activity.window.decorView.rootWindowInsets)
                .getInsets(android.view.WindowInsets.Type.statusBars()).top
        }
        val left = with(rule.density) { 16.dp.roundToPx() }
        val top = statusHeight + with(rule.density) { 6.dp.roundToPx() }
        val bottom = statusHeight + with(rule.density) { 42.dp.roundToPx() }
        val initial = rule.onRoot().captureToImage().toPixelMap()
        val right = (initial.width * .46f).roundToInt()
        val initialContrast = contrast(initial, left, top, right, bottom)
        assertTrue("The unscrolled Home header must start without compact title ink: $initialContrast", initialContrast < .12f)
        rule.mainClock.autoAdvance = false
        try {
            rule.onNode(tab and hasContentDescription("Settings")).performTouchInput { click() }
            repeat(25) { frame ->
                val image = rule.onRoot().captureToImage()
                val current = contrast(image.toPixelMap(), left, top, right, bottom)
                val evidence = if (frame in setOf(0, 1, 2, 4, 8, 16, 24) || current >= .12f)
                    saveNavigationFrame(image, "home-settings-$frame") else ""
                assertTrue("An unscrolled outgoing Home title cannot flash above the large title: " +
                    "frame=$frame clock=${rule.mainClock.currentTime} contrast=$current evidence=$evidence", current < .12f)
                rule.mainClock.advanceTimeByFrame()
            }
            rule.onNode(tab and hasContentDescription("Settings")).assertIsSelected()
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    private fun contrast(pixels: PixelMap, left: Int, top: Int, right: Int, bottom: Int): Float {
        var minimum = 1f
        var maximum = 0f
        for (vertical in top until minOf(bottom, pixels.height)) for (horizontal in left until minOf(right, pixels.width)) {
            val color = pixels[horizontal, vertical]
            val luminance = .2126f * color.red + .7152f * color.green + .0722f * color.blue
            minimum = minOf(minimum, luminance)
            maximum = maxOf(maximum, luminance)
        }
        return maximum - minimum
    }
}
