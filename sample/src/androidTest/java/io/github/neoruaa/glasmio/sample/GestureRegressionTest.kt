package io.github.neoruaa.glasmio.sample

import android.content.Context
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.ui.GlasmioAdaptiveSlider
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioEditableText
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioSheetState
import io.github.neoruaa.glasmio.ui.GlasmioSheetValue
import io.github.neoruaa.glasmio.ui.GlasmioTextSelectionHost
import io.github.neoruaa.glasmio.ui.rememberGlasmioSheetState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GestureRegressionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun content(body: @Composable () -> Unit) {
        rule.setContent {
            GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { Box(Modifier.fillMaxSize().background(Color.White)) },
                    overlayContent = {
                        GlasmioTextSelectionHost {
                            Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 160.dp),
                                verticalArrangement = Arrangement.spacedBy(24.dp)) { body() }
                        }
                    },
                )
            }
        }
        rule.waitForIdle()
    }

    @Test fun shortSheetAcceptsContentTapsWhileSettlingAndIgnoresTinyMovement() {
        lateinit var sheet: GlasmioSheetState
        lateinit var scope: CoroutineScope
        var density = 1f
        var clicks = 0
        content {
            sheet = rememberGlasmioSheetState()
            scope = rememberCoroutineScope()
            density = LocalDensity.current.density
            GlasmioBottomSheet(onDismissRequest = {}, sheetState = sheet, fitContent = true) {
                Box(Modifier.fillMaxWidth().height(180.dp).testTag("sheet-action").clickable { clicks++ })
            }
        }
        rule.mainClock.advanceTimeUntil(5_000) { sheet.currentValue == GlasmioSheetValue.Large && !sheet.isAnimationRunning }
        rule.mainClock.autoAdvance = false
        rule.runOnIdle {
            sheet.beginDrag()
            sheet.dragBy(12f * density)
            scope.launch { sheet.endDrag(0f) }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle { assertTrue(sheet.isAnimationRunning) }
        rule.onNodeWithTag("sheet-action").performTouchInput {
            down(center)
            moveBy(Offset(0f, 1f))
            up()
        }
        rule.runOnIdle {
            assertEquals(1, clicks)
            assertFalse(sheet.isDragging)
            assertTrue(sheet.isAnimationRunning)
        }
        rule.mainClock.autoAdvance = true
    }

    @Test fun adaptiveSliderPreservesTheGrabOffsetInBothDirections() {
        var value by mutableFloatStateOf(.1f)
        var direction by mutableStateOf(LayoutDirection.Ltr)
        content {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                GlasmioAdaptiveSlider(value, { value = it }, Modifier.fillMaxWidth().testTag("adaptive"))
            }
        }
        listOf(LayoutDirection.Ltr, LayoutDirection.Rtl).forEach { nextDirection ->
            rule.runOnIdle { value = .1f; direction = nextDirection }
            rule.waitForIdle()
            rule.onNodeWithTag("adaptive").performTouchInput {
                val unit = width / 3f
                val logicalStart = unit * .5f + unit * 2f * .1f - unit * .2f
                val start = if (nextDirection == LayoutDirection.Ltr) logicalStart else width - logicalStart
                val travel = unit * 2f * .4f * if (nextDirection == LayoutDirection.Ltr) 1f else -1f
                down(Offset(start, centerY))
                (1..8).forEach { step -> moveTo(Offset(start + travel * step / 8f, centerY), 16L) }
                up()
            }
            rule.runOnIdle { assertEquals(.5f, value, .005f) }
        }
    }

    @Test fun adaptiveModeKeepsOneGlyphInstanceAcrossExpansionAndCollapse() {
        var selected by mutableIntStateOf(1)
        val identities = mutableMapOf<Int, MutableSet<Any>>()
        var ordinaryFill = Color.Unspecified
        content {
            ordinaryFill = GlasmioTheme.colors.elevatedBackground
            GlasmioSegmentedControl(
                items = listOf(1 to "Off", 3 to "Transparency", 4 to "Adaptive", 2 to "Noise Cancellation"),
                selected = selected,
                onSelected = { selected = it },
                adaptiveItem = 4,
                adaptiveValue = .2f,
                onAdaptiveValueChange = {},
                modifier = Modifier.fillMaxWidth().testTag("adaptive-modes"),
                hiddenItems = if (selected == 4) setOf(1) else emptySet(),
                itemContent = { item, _ ->
                    val identity = remember { Any() }
                    SideEffect { identities.getOrPut(item) { mutableSetOf() }.add(identity) }
                    Box(Modifier.size(24.dp))
                },
                thumbContent = {
                    val identity = remember { Any() }
                    SideEffect { identities.getOrPut(4) { mutableSetOf() }.add(identity) }
                    Box(Modifier.size(24.dp))
                },
            )
        }
        listOf(4, 3, 4, 2, 1).forEach { mode ->
            rule.runOnIdle { selected = mode }
            rule.waitForIdle()
            rule.runOnIdle {
                listOf(1, 3, 4, 2).forEach { item -> assertEquals("Glyph $item must retain its composition", 1, identities.getValue(item).size) }
            }
            if (mode != 4) {
                val image = rule.onNodeWithTag("adaptive-modes").captureToImage()
                val index = listOf(1, 3, 4, 2).indexOf(mode)
                val pixel = image.toPixelMap()[(image.width * (index + .5f) / 4f).toInt(), image.height / 2]
                assertEquals(ordinaryFill.red, pixel.red, .02f)
                assertEquals(ordinaryFill.green, pixel.green, .02f)
                assertEquals(ordinaryFill.blue, pixel.blue, .02f)
            }
        }
    }

    @Test fun dismissingTextSelectionAlsoClosesItsEditingMenu() {
        var value by mutableStateOf(TextFieldValue("Alpha Beta"))
        content {
            GlasmioEditableText(value, { value = it }, Modifier.fillMaxWidth().testTag("editor"))
        }
        rule.waitUntil(10_000) { rule.activity.hasWindowFocus() }
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithTag("editor").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        rule.onNodeWithTag("editor").performTouchInput { longClick(layouts.single().getBoundingBox(1).center) }
        val copy = (hasText("Copy") or hasText(rule.activity.getString(android.R.string.copy))) and hasClickAction()
        rule.waitUntil(10_000) { rule.onAllNodes(copy).fetchSemanticsNodes().isNotEmpty() }
        rule.runOnUiThread {
            val input = rule.activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            input.hideSoftInputFromWindow(rule.activity.window.decorView.windowToken, 0)
        }
        rule.waitForIdle()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.runOnIdle { assertTrue(value.selection.collapsed) }
        rule.onNode(copy).assertDoesNotExist()
    }

    @Test fun foundationCollapsingTheSelectionClosesItsEditingMenu() {
        var value by mutableStateOf(TextFieldValue("Alpha Beta"))
        content {
            GlasmioEditableText(value, { value = it }, Modifier.fillMaxWidth().testTag("editor"))
        }
        rule.waitUntil(10_000) { rule.activity.hasWindowFocus() }
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithTag("editor").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        rule.onNodeWithTag("editor").performTouchInput { longClick(layouts.single().getBoundingBox(1).center) }
        val copy = (hasText("Copy") or hasText(rule.activity.getString(android.R.string.copy))) and hasClickAction()
        rule.waitUntil(10_000) { rule.onAllNodes(copy).fetchSemanticsNodes().isNotEmpty() }
        rule.runOnIdle { value = value.copy(selection = TextRange(value.selection.end)) }
        rule.waitForIdle()
        rule.onNode(copy).assertDoesNotExist()
    }
}
