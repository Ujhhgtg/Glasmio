package io.github.neoruaa.glasmio.sample

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.GlasmioMenuAnchorState
import io.github.neoruaa.glasmio.glass.glasmioMenuAnchor
import io.github.neoruaa.glasmio.glass.rememberGlasmioMenuAnchorState
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioCascadingMenuItem
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import io.github.neoruaa.glasmio.ui.GlasmioMessageContextMenu
import io.github.neoruaa.glasmio.ui.GlasmioMessageReaction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class MenuLifecycleTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun repeatedBackDuringMessageTransitionsNeverDismissesThePage() {
        var expanded by mutableStateOf(false)
        var pageBacks = 0
        rule.setContent {
            GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                BackHandler { pageBacks++ }
                Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                    GlasmioMessageContextMenu(
                        outgoing = true,
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        actions = listOf(GlasmioCascadingMenuItem("Copy")),
                        reactions = listOf(GlasmioMessageReaction("heart", "Love", "❤️")),
                        onReaction = {},
                        backdrop = emptyBackdrop(),
                        anchor = {
                            Box(Modifier.size(120.dp, 48.dp).background(Color.Blue).testTag("messageSource"))
                        },
                    )
                }
            }
        }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        rule.mainClock.autoAdvance = false
        try {
            for (openingFrames in listOf(2, 4, 12, 90)) {
                rule.runOnIdle { expanded = true }
                repeat(openingFrames) {
                    rule.mainClock.advanceTimeByFrame()
                    rule.waitForIdle()
                }
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                rule.runOnIdle {
                    assertFalse(expanded)
                    assertEquals("Retained message presentation must own repeated Back", 0, pageBacks)
                }
                rule.mainClock.advanceTimeBy(700L)
                rule.waitForIdle()
                rule.onNodeWithTag("messageContextScrim").assertDoesNotExist()
                rule.onNodeWithTag("messageSource", useUnmergedTree = true).assertExists()
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        rule.runOnIdle { assertEquals("Back returns to the page after the popup is removed", 1, pageBacks) }
    }

    @Test
    fun messageDismissalReleasesTheWindowWhenItsVisibleMotionFinishes() {
        var expanded by mutableStateOf(false)
        var sourceClicks = 0
        rule.setContent {
            GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { Box(Modifier.fillMaxSize().background(Color.White)) },
                    overlayContent = {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            GlasmioMessageContextMenu(
                                outgoing = true,
                                expanded = expanded,
                                onExpandedChange = { expanded = it },
                                actions = listOf(GlasmioCascadingMenuItem("Copy")),
                                reactions = listOf(GlasmioMessageReaction("heart", "Love", "❤️")),
                                onReaction = {},
                                anchor = {
                                    Box(Modifier.size(120.dp, 48.dp).background(Color.Blue)
                                        .testTag("messageSource").clickable { sourceClicks++ })
                                },
                            )
                        }
                    },
                )
            }
        }
        rule.runOnIdle { expanded = true }
        rule.onNodeWithTag("messageContextPreview").assertExists()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { expanded = false }
        rule.mainClock.advanceTimeBy(600L)
        rule.waitForIdle()
        rule.onNodeWithTag("messageContextScrim").assertDoesNotExist()
        rule.onNodeWithTag("messageSource").assertExists()
        rule.onNodeWithTag("messageSource").performTouchInput { click() }
        rule.runOnIdle { assertEquals(1, sourceClicks) }
    }

    @Test
    fun messageSourceIsDrawnUntilThePreviewWindowHasItsFirstFrame() {
        var expanded by mutableStateOf(false)
        rule.setContent {
            GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                    GlasmioMessageContextMenu(
                        outgoing = true,
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        actions = listOf(GlasmioCascadingMenuItem("Copy")),
                        backdrop = emptyBackdrop(),
                        anchor = {
                            Box(Modifier.size(120.dp, 48.dp).background(Color(0xFFB915A4)))
                        },
                    )
                }
            }
        }
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { expanded = true }
        repeat(6) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            val frame = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
            var sourcePixels = 0
            for (pixelY in 0 until frame.height step 4) {
                for (pixelX in 0 until frame.width step 4) {
                    val color = frame.getPixel(pixelX, pixelY)
                    if (android.graphics.Color.red(color) > 130 && android.graphics.Color.green(color) < 65 &&
                        android.graphics.Color.blue(color) > 110) sourcePixels++
                }
            }
            frame.recycle()
            assertTrue("The retained message must have pixels on every transfer frame", sourcePixels > 10)
        }
    }

    @Test
    fun translucentMenuSourceIsCompositedOnceDuringTheClosingHandoff() {
        var expanded by mutableStateOf(false)
        lateinit var anchorState: GlasmioMenuAnchorState
        rule.setContent {
            GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                    val retainedAnchor = rememberGlasmioMenuAnchorState()
                    anchorState = retainedAnchor
                    GlasmioMenu(
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        itemCount = 1,
                        backdrop = emptyBackdrop(),
                        menuAnchorState = retainedAnchor,
                        anchor = {
                            Box(Modifier.glasmioMenuAnchor(retainedAnchor).size(120.dp, 48.dp)
                                .background(Color.Magenta.copy(alpha = 0.5f)))
                        },
                    ) { childBackdrop, close ->
                        GlasmioMenuItem("Close", onClick = close, backdrop = childBackdrop)
                    }
                }
            }
        }
        rule.waitForIdle()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val baseline = requireNotNull(automation.takeScreenshot())
        var sourceLeft = baseline.width
        var sourceTop = baseline.height
        var sourceRight = 0
        var sourceBottom = 0
        for (pixelY in 0 until baseline.height step 4) {
            for (pixelX in 0 until baseline.width step 4) {
                val color = baseline.getPixel(pixelX, pixelY)
                if (android.graphics.Color.red(color) > 245 && android.graphics.Color.blue(color) > 245 &&
                    android.graphics.Color.green(color) in 120..135) {
                    sourceLeft = minOf(sourceLeft, pixelX)
                    sourceTop = minOf(sourceTop, pixelY)
                    sourceRight = maxOf(sourceRight, pixelX)
                    sourceBottom = maxOf(sourceBottom, pixelY)
                }
            }
        }
        assertTrue("The fixture must show a half-transparent source over white", sourceRight > sourceLeft && sourceBottom > sourceTop)
        val sourceCenterX = (sourceLeft + sourceRight) / 2
        val sourceCenterY = (sourceTop + sourceBottom) / 2
        val expectedColor = baseline.getPixel(sourceCenterX, sourceCenterY)
        baseline.recycle()

        rule.runOnIdle { expanded = true }
        rule.waitForIdle()
        rule.runOnIdle { assertTrue(anchorState.isSourceHidden) }
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { expanded = false }
        var elapsedFrames = 0
        while (anchorState.isSourceHidden && elapsedFrames < 120) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            elapsedFrames++
        }
        rule.runOnIdle {
            assertFalse("The main source must return before the popup lease ends", anchorState.isSourceHidden)
            // The synchronized window handoff may release its lease in this same frame.
            // Pixel checks below cover both the retained preview and the restored source.
        }
        repeat(6) { frameIndex ->
            val frame = requireNotNull(automation.takeScreenshot())
            val actualColor = frame.getPixel(sourceCenterX, sourceCenterY)
            frame.recycle()
            for (shift in listOf(0, 8, 16)) {
                val expectedChannel = expectedColor ushr shift and 255
                val actualChannel = actualColor ushr shift and 255
                assertTrue("Handoff frame $frameIndex cannot darken a translucent source: $actualColor vs $expectedColor",
                    abs(expectedChannel - actualChannel) <= 2)
            }
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
    }

    @Test
    fun openMenuDragSkipsHapticUntilOptionChanges() {
        var expanded by mutableStateOf(true)
        var picked by mutableStateOf<String?>(null)
        val haptics = mutableListOf<HapticFeedbackType>()
        val recorder = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics.add(hapticFeedbackType)
            }
        }
        rule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        GlasmioMenu(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            itemCount = 2,
                            backdrop = emptyBackdrop(),
                            morphFromAnchor = false,
                            anchor = { Box(Modifier.size(80.dp, 40.dp)) },
                        ) { childBackdrop, close ->
                            Column {
                                GlasmioMenuItem("First", onClick = { picked = "First"; close() }, backdrop = childBackdrop)
                                GlasmioMenuItem("Second", onClick = { picked = "Second"; close() }, backdrop = childBackdrop)
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        val firstBounds = rule.onNodeWithText("First").fetchSemanticsNode().boundsInRoot
        val secondBounds = rule.onNodeWithText("Second").fetchSemanticsNode().boundsInRoot
        val deltaToSecond = secondBounds.center - firstBounds.center
        val horizontalPastHysteresis = with(rule.density) { 18.dp.toPx() }

        rule.onNodeWithText("First").performTouchInput {
            down(center)
            moveBy(Offset(horizontalPastHysteresis, 0f))
        }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals("Starting a drag inside the already-pressed row must not tick", 0, haptics.size)
        }
        rule.onNodeWithText("First").performTouchInput {
            moveBy(Offset(-horizontalPastHysteresis, deltaToSecond.y))
        }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals("Switching to the second row must tick exactly once", listOf(HapticFeedbackType.SegmentFrequentTick), haptics)
        }
        rule.onNodeWithText("First").performTouchInput {
            up()
        }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(listOf(HapticFeedbackType.SegmentFrequentTick), haptics)
            assertEquals("Second", picked)
        }
    }

    @Test
    fun messageContextMenuSupportsDragSelectionAcrossActionsAndReactions() {
        var expanded by mutableStateOf(false)
        var pickedAction by mutableStateOf<String?>(null)
        var pickedReaction by mutableStateOf<String?>(null)
        val haptics = mutableListOf<HapticFeedbackType>()
        val recorder = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics.add(hapticFeedbackType)
            }
        }
        rule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        GlasmioMessageContextMenu(
                            outgoing = true,
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            actions = listOf(
                                GlasmioCascadingMenuItem("Reply", onClick = { pickedAction = "Reply" }),
                                GlasmioCascadingMenuItem("Copy", onClick = { pickedAction = "Copy" }),
                            ),
                            reactions = listOf(
                                GlasmioMessageReaction("love", "Love", "❤️"),
                                GlasmioMessageReaction("like", "Like", "👍"),
                            ),
                            onReaction = { pickedReaction = it.id },
                            backdrop = emptyBackdrop(),
                            anchor = {
                                Box(Modifier.size(120.dp, 48.dp).background(Color.Blue).testTag("messageSource"))
                            },
                        )
                    }
                }
            }
        }
        rule.runOnIdle { expanded = true }
        rule.waitForIdle()
        val replyBounds = rule.onNodeWithText("Reply").fetchSemanticsNode().boundsInRoot
        val copyBounds = rule.onNodeWithText("Copy").fetchSemanticsNode().boundsInRoot
        val horizontalPastHysteresis = with(rule.density) { 18.dp.toPx() }
        rule.onNodeWithText("Reply").performTouchInput {
            down(center)
            moveBy(Offset(horizontalPastHysteresis, 0f))
        }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals("Starting a drag inside Reply must not tick", 0, haptics.size)
        }
        rule.onNodeWithText("Reply").performTouchInput {
            moveBy(Offset(-horizontalPastHysteresis, copyBounds.center.y - replyBounds.center.y))
        }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(listOf(HapticFeedbackType.SegmentFrequentTick), haptics)
        }
        rule.onNodeWithText("Reply").performTouchInput { up() }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(listOf(HapticFeedbackType.SegmentFrequentTick), haptics)
            assertEquals("Copy", pickedAction)
        }

        haptics.clear()
        rule.runOnIdle { expanded = true }
        rule.waitForIdle()
        val loveBounds = rule.onNodeWithContentDescription("Love").fetchSemanticsNode().boundsInRoot
        val likeBounds = rule.onNodeWithContentDescription("Like").fetchSemanticsNode().boundsInRoot
        rule.onNodeWithContentDescription("Love").performTouchInput {
            down(center)
            moveBy(Offset(likeBounds.center.x - loveBounds.center.x, 0f))
        }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(listOf(HapticFeedbackType.SegmentFrequentTick), haptics)
        }
        rule.onNodeWithContentDescription("Love").performTouchInput { up() }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(listOf(HapticFeedbackType.SegmentFrequentTick), haptics)
            assertEquals("like", pickedReaction)
        }
    }

    @Test
    fun longPressMessageBubbleDragsDirectlyIntoActionMenu() {
        var expanded by mutableStateOf(false)
        var pickedAction by mutableStateOf<String?>(null)
        val haptics = mutableListOf<HapticFeedbackType>()
        val recorder = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics.add(hapticFeedbackType)
            }
        }
        rule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        GlasmioMessageContextMenu(
                            outgoing = true,
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            actions = listOf(
                                GlasmioCascadingMenuItem("Reply", onClick = { pickedAction = "Reply" }),
                                GlasmioCascadingMenuItem("Copy", onClick = { pickedAction = "Copy" }),
                            ),
                            reactions = listOf(
                                GlasmioMessageReaction("love", "Love", "❤️"),
                                GlasmioMessageReaction("like", "Like", "👍"),
                            ),
                            onReaction = {},
                            backdrop = emptyBackdrop(),
                            anchor = {
                                Box(Modifier.size(120.dp, 48.dp).background(Color.Blue).testTag("messageSource"))
                            },
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        val sourceCenter = rule.onNodeWithTag("messageSource").fetchSemanticsNode().boundsInRoot.center
        rule.onNodeWithTag("messageSource").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100L)
            moveBy(Offset.Zero)
        }
        rule.waitForIdle()
        val replyCenter = rule.onNodeWithText("Reply").fetchSemanticsNode().boundsInRoot.center
        rule.onNodeWithTag("messageSource").performTouchInput {
            moveBy(replyCenter - sourceCenter)
        }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(
                listOf(HapticFeedbackType.LongPress, HapticFeedbackType.SegmentFrequentTick),
                haptics,
            )
        }
        rule.onNodeWithTag("messageSource").performTouchInput { up() }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals("Reply", pickedAction)
        }
    }

    @Test
    fun messageActionMenuFlexesOnlyAfterEnteringMenuAndReleasesAboveTopEdge() {
        var expanded by mutableStateOf(false)
        rule.setContent {
            GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                    GlasmioMessageContextMenu(
                        outgoing = true,
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        actions = listOf(
                            GlasmioCascadingMenuItem("Reply", onClick = {}),
                            GlasmioCascadingMenuItem("Copy", onClick = {}),
                        ),
                        reactions = listOf(
                            GlasmioMessageReaction("love", "Love", "❤️"),
                            GlasmioMessageReaction("like", "Like", "👍"),
                        ),
                        onReaction = {},
                        backdrop = emptyBackdrop(),
                        anchor = {
                            Box(Modifier.size(120.dp, 48.dp).background(Color.Blue).testTag("messageSource"))
                        },
                    )
                }
            }
        }
        rule.waitForIdle()
        val sourceCenter = rule.onNodeWithTag("messageSource").fetchSemanticsNode().boundsInRoot.center
        rule.onNodeWithTag("messageSource").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100L)
            moveBy(Offset.Zero)
        }
        rule.waitForIdle()
        val restingReply = rule.onNodeWithText("Reply").fetchSemanticsNode().boundsInRoot
        val likeCenter = rule.onNodeWithContentDescription("Like").fetchSemanticsNode().boundsInRoot.center
        val loveCenter = rule.onNodeWithContentDescription("Love").fetchSemanticsNode().boundsInRoot.center

        // Dragging up into the reaction bar must not flex the action menu below.
        rule.onNodeWithTag("messageSource").performTouchInput {
            moveBy(likeCenter - sourceCenter)
            moveBy(loveCenter - likeCenter)
        }
        rule.waitForIdle()
        val replyWhilePickingReaction = rule.onNodeWithText("Reply").fetchSemanticsNode().boundsInRoot
        assertEquals(restingReply.left, replyWhilePickingReaction.left, 0.5f)
        assertEquals(restingReply.top, replyWhilePickingReaction.top, 0.5f)
        assertEquals(restingReply.width, replyWhilePickingReaction.width, 0.5f)

        // Entering the action menu and dragging far below its bottom edge must flex it downward.
        val pullBelowPx = with(rule.density) { 180.dp.toPx() }
        rule.onNodeWithTag("messageSource").performTouchInput {
            moveBy(restingReply.center - loveCenter)
        }
        rule.waitForIdle()
        rule.onNodeWithTag("messageSource").performTouchInput {
            moveBy(Offset(0f, pullBelowPx))
        }
        rule.waitForIdle()
        val replyWhileFlexing = rule.onNodeWithText("Reply").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Pulling downward after entering the action menu must flex it: ${replyWhileFlexing.top} vs ${restingReply.top}",
            replyWhileFlexing.top > restingReply.top + 1f,
        )

        // Moving back above the menu's top edge must release the flex back to rest.
        rule.onNodeWithTag("messageSource").performTouchInput {
            moveBy(Offset(0f, -pullBelowPx) + (loveCenter - restingReply.center))
        }
        rule.waitForIdle()
        val replyAfterReturnAbove = rule.onNodeWithText("Reply").fetchSemanticsNode().boundsInRoot
        assertEquals(restingReply.top, replyAfterReturnAbove.top, 0.5f)

        rule.onNodeWithTag("messageSource").performTouchInput { up() }
        rule.waitForIdle()
    }
}
