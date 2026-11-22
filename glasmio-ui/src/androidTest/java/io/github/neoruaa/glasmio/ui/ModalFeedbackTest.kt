package io.github.neoruaa.glasmio.ui

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModalFeedbackTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun saveLiftsItsGlassWhileTheAlertDeformsOnTheSamePress() {
        var saves = 0
        alertContent {
            GlasmioAlertDialog(
                onDismissRequest = {},
                title = "Press geometry",
                titleContent = { Text("Press geometry", Modifier.testTag("alertTitle")) },
                modifier = Modifier.testTag("alertPanel"),
                buttons = listOf(
                    GlasmioAlertButtonSpec("Cancel", {}, GlasmioAlertButtonRole.Cancel),
                    GlasmioAlertButtonSpec("Save", { saves++ }),
                ),
            )
        }
        rule.onNodeWithText("Save").assertIsDisplayed()
        val title = rule.onNodeWithTag("alertTitle", useUnmergedTree = true)
        val saveText = rule.onNodeWithText("Save", useUnmergedTree = true)
        val restingTitle = title.fetchSemanticsNode().boundsInRoot
        val restingSave = saveText.fetchSemanticsNode().boundsInRoot
        val restingBlue = bluePixels()
        assertTrue("The default action must render prominent glass", restingBlue > 100)
        rule.mainClock.autoAdvance = false
        try {
            rule.onNodeWithText("Save").performTouchInput { down(center) }
            advance(144)
            val titleScale = title.fetchSemanticsNode().boundsInRoot.width / restingTitle.width
            val saveScale = saveText.fetchSemanticsNode().boundsInRoot.width / restingSave.width
            assertTrue("Pressing Save must also deform the alert", titleScale > 1.002f)
            assertTrue("The Save glass must lift beyond its parent's deformation", saveScale > titleScale + 0.005f)
            assertTrue("The pressed prominent surface must grow in rendered pixels", bluePixels() > restingBlue * 1.01f)
            rule.onNodeWithText("Save").performTouchInput { up() }
            advance(1000)
            rule.runOnIdle { assertEquals(1, saves) }
            assertEquals(restingTitle.width, title.fetchSemanticsNode().boundsInRoot.width, 1f)
            assertEquals(restingSave.width, saveText.fetchSemanticsNode().boundsInRoot.width, 1f)
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun lightCancelGraduallyLightensAndGraduallyRestores() = cancelFade(dark = false)

    @Test fun darkCancelGraduallyDarkensAndGraduallyRestores() = cancelFade(dark = true)

    @Test
    fun defaultIndicationRestoresOnTheFirstReleaseFrame() {
        rule.setContent {
            GlasmioTheme(isDark = false) {
                Box(Modifier.size(100.dp).background(Color.White).clickable {}.testTag("instant"))
            }
        }
        val control = rule.onNodeWithTag("instant")
        rule.mainClock.autoAdvance = false
        try {
            control.performTouchInput { down(center) }
            advance(16)
            assertEquals(0.9f, control.brightness(), 0.015f)
            control.performTouchInput { up() }
            advance(16)
            assertEquals(1f, control.brightness(), 0.005f)
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun invisibleAlertReleasesRealTouchesWithin370MillisAndCanReopen() {
        var visible by mutableStateOf(true)
        var backgroundClicks = 0
        var mounts = 0
        var disposals = 0
        alertContent(
            background = {
                Box(Modifier.fillMaxSize().background(Color(0xFF808080)).clickable { backgroundClicks++ })
            },
        ) {
            GlasmioAlertDialog(
                visible = visible,
                onDismissRequest = { visible = false },
                title = "Dismiss timing",
                buttons = listOf(GlasmioAlertButtonSpec("Cancel", { visible = false }, GlasmioAlertButtonRole.Cancel)),
            ) {
                DisposableEffect(Unit) {
                    mounts++
                    onDispose { disposals++ }
                }
            }
        }
        rule.onNodeWithText("Dismiss timing").assertIsDisplayed()
        rule.mainClock.autoAdvance = false
        try {
            repeat(3) {
                rule.runOnIdle { visible = false }
                advance(96)
                rule.runOnIdle { visible = true }
                advance(64)
            }
            advance(600)
            rule.runOnIdle {
                assertEquals(1, mounts)
                assertEquals(0, disposals)
            }
            rule.onNodeWithText("Cancel").performTouchInput { click() }
            rule.runOnIdle { assertFalse("The real Cancel click must request dismissal", visible) }
            advance(368)
            rule.onNode(isDialog()).assertDoesNotExist()
            tapBackgroundThroughWindowManager()
            rule.runOnIdle {
                assertEquals("An invisible alert must release the actual window touch", 1, backgroundClicks)
                assertEquals(1, disposals)
                visible = true
            }
            advance(600)
            rule.onNodeWithText("Dismiss timing").assertIsDisplayed()
            assertEquals(1, rule.onAllNodes(isDialog()).fetchSemanticsNodes().size)
            rule.runOnIdle {
                assertEquals(2, mounts)
                assertEquals(1, disposals)
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    private fun cancelFade(dark: Boolean) {
        var clicks = 0
        rule.setContent {
            GlasmioTheme(isDark = dark) {
                Box(Modifier.fillMaxSize().background(Color(0xFF808080)), contentAlignment = Alignment.Center) {
                    GlasmioAlertButton("Cancel", { clicks++ }, Modifier.width(220.dp).testTag("cancel"), GlasmioAlertButtonRole.Cancel)
                }
            }
        }
        val control = rule.onNodeWithTag("cancel")
        val resting = control.brightness()
        val direction = if (dark) -1f else 1f
        rule.mainClock.autoAdvance = false
        try {
            control.performTouchInput { down(center) }
            advance(48)
            val early = direction * (control.brightness() - resting)
            advance(64)
            val middle = direction * (control.brightness() - resting)
            advance(80)
            val pressed = direction * (control.brightness() - resting)
            assertTrue("Cancel must change in the theme's intended direction", pressed > 0.025f)
            assertTrue("Cancel press must fade rather than jump", early > 0f && early < pressed * .85f)
            assertTrue("Cancel press must advance toward its held appearance", middle > early && pressed >= middle - .005f)
            control.performTouchInput { up() }
            advance(48)
            val releasingEarly = direction * (control.brightness() - resting)
            advance(64)
            val releasingMiddle = direction * (control.brightness() - resting)
            advance(112)
            val released = control.brightness()
            assertTrue("Release must keep an intermediate faded appearance", releasingEarly > .005f && releasingEarly < pressed)
            assertTrue("Release must continue toward the original fill", releasingMiddle < releasingEarly)
            assertEquals(resting, released, .008f)
            rule.runOnIdle { assertEquals(1, clicks) }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    private fun alertContent(
        background: @Composable () -> Unit = { Box(Modifier.fillMaxSize().background(Color(0xFF808080))) },
        body: @Composable () -> Unit,
    ) {
        rule.setContent {
            GlasmioTheme(isDark = false, appearance = GlassAppearance()) {
                GlasmioBackdropHost(Modifier.fillMaxSize(), sampledContent = { background() }, overlayContent = { body() })
            }
        }
        rule.waitForIdle()
    }

    private fun advance(millis: Long) {
        rule.mainClock.advanceTimeBy(millis)
        rule.waitForIdle()
    }

    private fun SemanticsNodeInteraction.brightness(): Float {
        val image = captureToImage().toPixelMap()
        var total = 0f
        for (offsetY in -2..2) for (offsetX in -2..2) {
            val color = image[image.width / 5 + offsetX, image.height / 2 + offsetY]
            total += (color.red + color.green + color.blue) / 3f
        }
        return total / 25f
    }

    private fun bluePixels(): Int {
        val image = rule.onNode(isDialog()).captureToImage().toPixelMap()
        var count = 0
        for (pixelY in 0 until image.height step 2) for (pixelX in 0 until image.width step 2) {
            val color = image[pixelX, pixelY]
            if (color.blue > .45f && color.blue > color.red * 1.3f && color.blue > color.green * 1.05f) count++
        }
        return count
    }

    private fun tapBackgroundThroughWindowManager() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val decor = rule.activity.window.decorView
        val position = IntArray(2)
        rule.runOnIdle { decor.getLocationOnScreen(position) }
        val touchX = position[0] + decor.width * .5f
        val touchY = position[1] + decor.height * .85f
        val downTime = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, touchX, touchY, 0)
        val up = MotionEvent.obtain(downTime, downTime + 16, MotionEvent.ACTION_UP, touchX, touchY, 0)
        instrumentation.sendPointerSync(down)
        instrumentation.sendPointerSync(up)
        down.recycle()
        up.recycle()
        rule.waitForIdle()
    }
}
