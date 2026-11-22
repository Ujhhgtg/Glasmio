package io.github.neoruaa.glasmio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class ColorPickerSheetHeightTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun actualPickerModesResizeSmoothlyWithAnAnchoredAndInteractiveFooter() {
        var selectedColor by mutableStateOf(Color(0xFF0088FF))
        var commits = 0
        val pane = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Sheet")
        rule.setContent {
            GlasmioTheme(isDark = false) {
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { Box(Modifier.fillMaxSize().background(Color(0xFF808080))) },
                    overlayContent = {
                        GlasmioColorPicker(
                            visible = true,
                            selectedColor = selectedColor,
                            onColorSelected = { selectedColor = it; commits++ },
                            onDismiss = {},
                            title = "Color picker fixture",
                        )
                    },
                )
            }
        }
        rule.waitUntil(10_000) {
            rule.onAllNodes(pane).fetchSemanticsNodes().any {
                it.config.getOrElse(SemanticsProperties.StateDescription) { "" } == GlasmioSheetValue.Large.name
            }
        }
        rule.onNodeWithText("Grid").assertIsSelected()
        val panel = rule.onNode(pane)
        val initialBottom = panel.fetchSemanticsNode().boundsInRoot.bottom
        val density = rule.density.density
        val footerColors = listOf(0xFF34C759, 0xFFFFCC00, 0xFFFF8D28, 0xFFFF383C).map(::Color)

        fun exerciseFooter(index: Int) {
            val opacityText = rule.onNodeWithText("OPACITY").fetchSemanticsNode().boundsInRoot
            val percentage = rule.onNode(hasText("%", substring = true)).fetchSemanticsNode().boundsInRoot
            val bounds = panel.fetchSemanticsNode().boundsInRoot
            val dialog = rule.onNode(isDialog()).fetchSemanticsNode().boundsInRoot
            val scale = bounds.width / dialog.width
            val trackLeft = listOf("Grid", "Spectrum", "Sliders").minOf { label ->
                rule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot.left
            }
            val trackRight = percentage.left - 25f * density * scale
            val targetOpacity = if (index % 2 == 0) .35f else .65f
            val beforeOpacity = commits
            panel.performTouchInput {
                click(Offset(trackLeft + (trackRight - trackLeft) * targetOpacity - bounds.left,
                    percentage.center.y - bounds.top))
            }
            rule.waitForIdle()
            rule.runOnIdle {
                assertEquals("The opacity control must receive its actual tap in mode $index", beforeOpacity + 1, commits)
                assertEquals(targetOpacity, selectedColor.alpha, .08f)
            }
            val footer = rule.onAllNodes(hasClickAction(), useUnmergedTree = true).fetchSemanticsNodes()
                .filter { node ->
                    val candidate = node.boundsInRoot
                    candidate.top > opacityText.bottom &&
                        candidate.width in 20f * density..36f * density &&
                        candidate.height in 20f * density..36f * density
                }.sortedWith(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
            assertEquals("The real picker keeps all nine quick colors reachable", 9, footer.size)
            val swatch = footer[index]
            val beforeSwatch = commits
            rule.onNode(SemanticsMatcher("Footer color $index") { it.id == swatch.id }, useUnmergedTree = true)
                .performTouchInput { click() }
            rule.waitForIdle()
            rule.runOnIdle {
                assertEquals("A quick color must receive its actual tap in mode $index", beforeSwatch + 1, commits)
                assertEquals(footerColors[index].toArgb(), selectedColor.copy(alpha = 1f).toArgb())
                assertEquals(targetOpacity, selectedColor.alpha, .08f)
            }
        }

        rule.mainClock.autoAdvance = false
        try {
            exerciseFooter(0)
            for ((modeIndex, mode) in listOf("Spectrum", "Sliders", "Grid").withIndex()) {
                val before = panel.fetchSemanticsNode().boundsInRoot
                rule.onNodeWithText(mode).performTouchInput { click() }
                val frames = ArrayList<Rect>()
                repeat(72) { frameIndex ->
                    rule.mainClock.advanceTimeByFrame()
                    rule.waitForIdle()
                    frames += panel.fetchSemanticsNode().boundsInRoot
                    if (frameIndex == 5) exerciseFooter(modeIndex + 1)
                }
                rule.onNodeWithText(mode).assertIsSelected()
                rule.onNodeWithText("OPACITY").assertIsDisplayed()
                val after = frames.last()
                val minimum = minOf(before.height, after.height)
                val maximum = maxOf(before.height, after.height)
                if (maximum - minimum > 3f * density) {
                    assertTrue("$mode must present an intermediate height: $before -> $after",
                        frames.any { it.height > minimum + 1f && it.height < maximum - 1f })
                }
                val maximumBottomDrift = frames.maxOf { abs(it.bottom - initialBottom) }
                assertTrue("$mode must keep its lower edge anchored on every rendered frame: $maximumBottomDrift px",
                    maximumBottomDrift < 3f * density)
                assertEquals(initialBottom, after.bottom, 2f * density)
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }
}
