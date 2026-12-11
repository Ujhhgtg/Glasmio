package io.github.neoruaa.glasmio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SheetTransitionTest {
    @get:Rule val rule = createComposeRule()

    private fun scene(content: @Composable () -> Unit) {
        rule.setContent {
            GlasmioTheme(isDark = false) {
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { Box(Modifier.fillMaxSize().background(Color(0xFF3C7298))) },
                    overlayContent = { content() },
                )
            }
        }
        rule.waitForIdle()
    }

    @Test fun fittedContentHeightAnimatesBothWaysWithItsBottomAnchored() {
        var contentHeight by mutableStateOf(220.dp)
        lateinit var sheet: GlasmioSheetState
        scene {
            sheet = rememberGlasmioSheetState()
            GlasmioBottomSheet(
                onDismissRequest = {},
                title = "Resizable sheet",
                sheetState = sheet,
                fitContent = true,
            ) {
                Box(Modifier.fillMaxWidth().height(contentHeight).testTag("resizable-content"))
            }
        }
        rule.mainClock.advanceTimeUntil(5_000) {
            sheet.currentValue == GlasmioSheetValue.Large && !sheet.isAnimationRunning
        }
        val panel = rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Resizable sheet"))
        rule.mainClock.autoAdvance = false
        try {
            for (targetHeight in listOf(380.dp, 260.dp)) {
                val before = panel.fetchSemanticsNode().boundsInRoot
                rule.runOnIdle { contentHeight = targetHeight }
                rule.mainClock.advanceTimeBy(64)
                val during = panel.fetchSemanticsNode().boundsInRoot
                rule.mainClock.advanceTimeBy(1_200)
                val after = panel.fetchSemanticsNode().boundsInRoot
                val minimum = minOf(before.height, after.height)
                val maximum = maxOf(before.height, after.height)
                assertTrue("The sheet must expose an intermediate height: $before -> $during -> $after",
                    during.height > minimum + 1f && during.height < maximum - 1f)
                assertTrue("The lower edge must remain anchored while resizing: $before -> $during",
                    abs(before.bottom - during.bottom) < 3f * rule.density.density)
                assertEquals(before.bottom, after.bottom, 2f * rule.density.density)
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun contentPaletteUsesEveryIntermediateGlassFraction() {
        var glassFraction by mutableFloatStateOf(1f)
        var observedVibrancy = Float.NaN
        var observedTableAlpha = Float.NaN
        rule.setContent {
            GlasmioTheme(isDark = false) {
                GlasmioSheetSurface(
                    modifier = Modifier.size(240.dp, 200.dp),
                    backdrop = emptyBackdrop(),
                    interactive = false,
                    applyDragScale = false,
                    glassFraction = glassFraction,
                ) {
                    val material = requireNotNull(LocalIosSheetMaterialContext.current)
                    val colors = LocalGlassColors.current
                    SideEffect {
                        observedVibrancy = material.vibrancy
                        observedTableAlpha = colors.groupedBackground.alpha
                    }
                }
            }
        }
        for (fraction in listOf(.75f, .51f, .49f, .25f, 0f, 1f)) {
            rule.runOnIdle { glassFraction = fraction }
            rule.waitForIdle()
            assertEquals(fraction, observedVibrancy, .0001f)
            assertEquals(lightSheetTableFill(fraction).alpha, observedTableAlpha, .005f)
        }
    }

    @Test fun slowlyCrossingTheFullscreenThresholdKeepsThePaletteTransitionContinuous() {
        lateinit var sheet: GlasmioSheetState
        var observedVibrancy = Float.NaN
        var observedTableAlpha = Float.NaN
        scene {
            sheet = rememberGlasmioSheetState(skipPartiallyExpanded = false)
            GlasmioBottomSheet(
                onDismissRequest = {},
                sheetState = sheet,
                skipPartiallyExpanded = false,
            ) {
                val material = requireNotNull(LocalIosSheetMaterialContext.current)
                val colors = LocalGlassColors.current
                SideEffect {
                    observedVibrancy = material.vibrancy
                    observedTableAlpha = colors.groupedBackground.alpha
                }
                Box(Modifier.fillMaxWidth().height(300.dp))
            }
        }
        rule.mainClock.advanceTimeUntil(5_000) {
            sheet.currentValue == GlasmioSheetValue.Medium && !sheet.isAnimationRunning
        }
        rule.mainClock.autoAdvance = false
        try {
            rule.runOnIdle { sheet.beginDrag() }
            repeat(100) {
                if (sheet.expansionProgress <= .49f) {
                    rule.runOnIdle { sheet.dragBy(-4f * rule.density.density) }
                    rule.mainClock.advanceTimeByFrame()
                }
            }
            assertTrue(sheet.expansionProgress in .49f.. .53f)
            rule.runOnIdle { sheet.dragBy(-8f * rule.density.density) }
            rule.mainClock.advanceTimeBy(64)
            assertTrue("Content must interpolate after crossing the threshold: $observedVibrancy",
                observedVibrancy > .01f && observedVibrancy < .99f)
            repeat(8) {
                rule.mainClock.advanceTimeByFrame()
                assertEquals(lightSheetTableFill(observedVibrancy).alpha, observedTableAlpha, .006f)
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }
}
