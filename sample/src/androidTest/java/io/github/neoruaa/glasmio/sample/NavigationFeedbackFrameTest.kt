package io.github.neoruaa.glasmio.sample

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import io.github.neoruaa.glasmio.ui.NavigationBarSurfaceHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

internal fun saveNavigationFrame(image: ImageBitmap, label: String): String {
    val directory = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "navigation-followup")
    directory.mkdirs()
    val output = File(directory, "$label.png")
    output.outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    return output.absolutePath
}

@RunWith(AndroidJUnit4::class)
class NavigationFeedbackFrameTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val items = listOf(
        GlasmioTabItem("home", "Home", SfSymbol.House),
        GlasmioTabItem("music", "Music", SfSymbol.MusicNoteList),
        GlasmioTabItem("search", "Search", SfSymbol.Search),
    )

    @Test fun compactTogglePreservesSpringOvertravelAndSettlesAtBothEndpoints() {
        val compact = mutableStateOf(false)
        var progress: State<Float>? = null
        rule.setContent {
            GlasmioTheme(isDark = false, appearance = GlassAppearance(reduceTransparency = true)) {
                val animated = animateFloatAsState(if (compact.value) 1f else 0f,
                    spring(.8f, 438.64908f, .0001f), label = "compact-frame-probe")
                SideEffect { progress = animated }
                GlasmioBackdropHost(sampledColor = Color(0xFF235578), modifier = Modifier.fillMaxSize()) {
                    Column(Modifier.padding(24.dp)) {
                        Text("Toggle compact", Modifier.clickable { compact.value = !compact.value }.padding(16.dp))
                        GlasmioNavigationBar(items, "home", {}, { compact.value = false }, animated, 48.dp,
                            modifier = Modifier.width(320.dp).testTag("compact-frame-bar"))
                    }
                }
            }
        }
        rule.waitForIdle()
        val home = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasContentDescription("Home")
        val expanded = rule.onNode(home).fetchSemanticsNode().boundsInRoot
        val expandedWidth = with(rule.density) { 320.dp.toPx() }
        val expandedHeight = with(rule.density) { NavigationBarSurfaceHeight.toPx() }
        val compactSide = with(rule.density) { 48.dp.toPx() }
        rule.mainClock.autoAdvance = false
        try {
            for (target in listOf(true, false)) {
                rule.onNodeWithText("Toggle compact").performTouchInput { click() }
                var sawOvershoot = false
                repeat(52) { frame ->
                    rule.mainClock.advanceTimeByFrame()
                    val value = requireNotNull(progress).value
                    val bounds = rule.onNode(home).fetchSemanticsNode().boundsInRoot
                    if (target && value > 1f) {
                        if (!sawOvershoot) saveNavigationFrame(rule.onNodeWithTag("compact-frame-bar").captureToImage(), "compact-overshoot")
                        sawOvershoot = true
                        assertEquals("The compact surface must follow the spring's width: frame=$frame p=$value bounds=$bounds",
                            expandedWidth + (compactSide - expandedWidth) * value, bounds.width, 1f)
                        assertEquals("The compact surface must follow the spring's height: frame=$frame p=$value bounds=$bounds",
                            expandedHeight + (compactSide - expandedHeight) * value, bounds.height, 1f)
                    }
                    if (!target && value < 0f) {
                        if (!sawOvershoot) saveNavigationFrame(rule.onNodeWithTag("compact-frame-bar").captureToImage(), "expanded-overshoot")
                        sawOvershoot = true
                        val widthScale = (expandedWidth + (compactSide - expandedWidth) * value) / expandedWidth
                        assertEquals("The expanded surface must retain its outward spring motion: frame=$frame p=$value",
                            expanded.width * widthScale, bounds.width, 1f)
                    }
                }
                assertTrue("The real toggle must exercise the spring's overtravel", sawOvershoot)
                assertEquals(if (target) 1f else 0f, requireNotNull(progress).value, .0001f)
                val settled = rule.onNode(home).fetchSemanticsNode().boundsInRoot
                if (target) {
                    assertEquals(compactSide, settled.width, 1f)
                    assertEquals(compactSide, settled.height, 1f)
                } else {
                    assertBoundsEqual(expanded, settled, "The expanded surface must return to its resting bounds")
                }
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun returningToThePreviousTabKeepsItsExistingLiftFeedback() {
        val selected = mutableStateOf("home")
        val compact = mutableStateOf(0f)
        var pixelDensity = 1f
        rule.setContent {
            GlasmioTheme(isDark = false) {
                pixelDensity = LocalDensity.current.density
                GlasmioBackdropHost(sampledColor = Color(0xFF235578), modifier = Modifier.fillMaxSize()) {
                    GlasmioNavigationBar(items, selected.value, { selected.value = it }, {}, compact, 48.dp,
                        modifier = Modifier.width(320.dp).padding(top = 24.dp).testTag("press-frame-bar"))
                }
            }
        }
        rule.waitForIdle()
        val lens = rule.onNodeWithTag("GlasmioNavigationLiftedLens")
        val restingHeight = lens.fetchSemanticsNode().boundsInRoot.height
        rule.mainClock.autoAdvance = false
        try {
            val music = rule.onNodeWithContentDescription("Music")
            music.performTouchInput { down(center) }
            rule.mainClock.advanceTimeBy(80)
            val firstHeight = lens.fetchSemanticsNode().boundsInRoot.height
            music.performTouchInput { up() }
            rule.runOnUiThread { assertEquals("music", selected.value) }
            rule.mainClock.advanceTimeByFrame()
            music.assertIsSelected()
            val musicPresentedAt = rule.mainClock.currentTime
            val home = rule.onNodeWithContentDescription("Home")
            home.performTouchInput { down(center) }
            rule.mainClock.advanceTimeBy(80)
            val secondHeight = lens.fetchSemanticsNode().boundsInRoot.height
            val evidence = saveNavigationFrame(rule.onNodeWithTag("press-frame-bar").captureToImage(), "tab-return-lift")
            assertTrue("The first tab press must visibly lift the lens: rest=$restingHeight first=$firstHeight",
                firstHeight > restingHeight + 4f * pixelDensity)
            assertTrue("A quick return must retain lift feedback: rest=$restingHeight first=$firstHeight second=$secondHeight evidence=$evidence",
                secondHeight > restingHeight + 4f * pixelDensity)
            home.performTouchInput { up() }
            rule.runOnUiThread {
                assertEquals("Returning after Music was presented at $musicPresentedAt must commit Home", "home", selected.value)
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    private fun assertBoundsEqual(expected: Rect, actual: Rect, diagnostic: String) {
        assertEquals("$diagnostic left", expected.left, actual.left, 1f)
        assertEquals("$diagnostic top", expected.top, actual.top, 1f)
        assertEquals("$diagnostic right", expected.right, actual.right, 1f)
        assertEquals("$diagnostic bottom", expected.bottom, actual.bottom, 1f)
    }
}
