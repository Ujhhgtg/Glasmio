package io.github.neoruaa.glasmio.sample

import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.glass.glassBackdropSource
import io.github.neoruaa.glasmio.glass.rememberSharedGlassBackdrop
import io.github.neoruaa.glasmio.glass.trackBackdropPosition
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import io.github.neoruaa.glasmio.scaffold.GlasmioPageBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class PageBackdropRecordingTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun pageBackdropReplayRecordsOnceAndPreservesScrolledGlassPixels() {
        val reuse = mutableStateOf(false)
        val redraw = mutableIntStateOf(0)
        var backgroundDraws = 0
        var scrollState: LazyListState? = null
        var scrollScope: CoroutineScope? = null
        rule.setContent {
            GlasmioTheme(isDark = false) {
                val page = rememberLayerBackdrop()
                val body = rememberLayerBackdrop()
                val list = rememberLazyListState()
                val scope = rememberCoroutineScope()
                SideEffect {
                    scrollState = list
                    scrollScope = scope
                }
                GlasmioBackdropHost(
                    sampledColor = Color(0xFF8BAEC9),
                    modifier = Modifier.size(240.dp, 260.dp).testTag("recorded-page"),
                ) {
                    Box(Modifier.fillMaxSize().then(
                        if (reuse.value) Modifier.glassBackdropSource(page, reuseContent = true)
                        else Modifier.glassBackdropSource(page),
                    )) {
                        GlasmioPageBody(
                            contentPadding = PaddingValues(12.dp),
                            backdrop = body,
                            reuseBackdropContent = reuse.value,
                            background = {
                                Canvas(Modifier.fillMaxSize()) {
                                    redraw.intValue
                                    backgroundDraws++
                                    drawRect(Color(0xFFE8EDF2))
                                    drawRect(Color(0xFFB8CDD9), Offset(size.width * .55f, 0f),
                                        Size(size.width * .45f, size.height))
                                }
                            },
                        ) { padding ->
                            LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = padding) {
                                items(8) { index ->
                                    GlassSurface(
                                        modifier = Modifier.fillMaxWidth().height(84.dp).padding(vertical = 6.dp),
                                        material = NavigationGlassMaterial.RegularMedium,
                                    ) {
                                        Text("Material $index", Modifier.padding(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        for (item in listOf(0, 2)) {
            rule.runOnIdle {
                requireNotNull(scrollScope).launch { requireNotNull(scrollState).scrollToItem(item) }
            }
            rule.waitForIdle()
            var reference: PixelMap? = null
            for (replay in listOf(false, true)) {
                rule.runOnIdle { reuse.value = replay }
                rule.waitForIdle()
                repeat(2) {
                    rule.runOnIdle {
                        backgroundDraws = 0
                        redraw.intValue++
                    }
                    rule.waitForIdle()
                    rule.runOnIdle {
                        assertEquals("Two page captures must draw the leaf ${if (replay) "once" else "independently"}",
                            if (replay) 1 else 4, backgroundDraws)
                    }
                }
                val pixels = rule.onNodeWithTag("recorded-page").captureToImage().toPixelMap()
                if (replay) assertSamePixels(requireNotNull(reference), pixels, "item=$item")
                else reference = pixels
            }
        }
    }

    @Test fun sharedOpaqueBackdropPreservesGlassAndDefaultAlpha() {
        val opaque = mutableStateOf(true)
        val optimize = mutableStateOf(false)
        rule.setContent {
            GlasmioTheme(isDark = false) {
                val source = rememberLayerBackdrop()
                val shared = if (optimize.value) rememberSharedGlassBackdrop(source, source, opaqueSource = opaque.value)
                    else rememberSharedGlassBackdrop(source, source)
                Box(Modifier.size(280.dp, 340.dp).background(Color.White)) {
                    Canvas(Modifier.fillMaxSize().glassBackdropSource(source, reuseContent = true)
                        .trackBackdropPosition(source)) {
                        if (opaque.value) {
                            drawRect(Color(0xFF8BAEC9))
                            drawRect(Color(0xFF4F758D), Offset(size.width * .5f, 0f),
                                Size(size.width * .5f, size.height))
                        } else drawRect(Color.Red.copy(alpha = .5f))
                    }
                    val consumer = Modifier.offset(80.dp, 64.dp).size(120.dp, 84.dp).testTag("shared-consumer")
                    if (opaque.value) {
                        GlassSurface(modifier = consumer, backdrop = shared,
                            material = NavigationGlassMaterial.RegularMedium) {
                            Text("Glass", Modifier.padding(18.dp))
                        }
                    } else {
                        Box(consumer.background(Color.White).drawPlainBackdrop(
                            backdrop = shared,
                            shape = { RectangleShape },
                            effects = {},
                        ))
                    }
                    Canvas(Modifier.offset(80.dp, 192.dp).size(120.dp, 84.dp).testTag("shared-alpha-reference")) {
                        drawRect(Color.White)
                        drawRect(Color.Red.copy(alpha = .5f))
                        drawRect(Color.Red.copy(alpha = .5f))
                    }
                }
            }
        }
        rule.waitForIdle()
        val originalGlass = rule.onNodeWithTag("shared-consumer").captureToImage().toPixelMap()
        rule.runOnIdle { optimize.value = true }
        rule.waitForIdle()
        assertSamePixels(originalGlass, rule.onNodeWithTag("shared-consumer").captureToImage().toPixelMap(),
            "opaque source")
        rule.runOnIdle {
            opaque.value = false
            optimize.value = false
        }
        rule.waitForIdle()
        val alphaReference = rule.onNodeWithTag("shared-alpha-reference").captureToImage().toPixelMap()
        val originalAlpha = rule.onNodeWithTag("shared-consumer").captureToImage().toPixelMap()
        assertSamePixels(alphaReference, originalAlpha, "default translucent source")
        rule.runOnIdle { optimize.value = true }
        rule.waitForIdle()
        assertSamePixels(alphaReference, rule.onNodeWithTag("shared-consumer").captureToImage().toPixelMap(),
            "explicit translucent source")
    }

    private fun assertSamePixels(expected: PixelMap, actual: PixelMap, context: String) {
        assertEquals(expected.width, actual.width)
        assertEquals(expected.height, actual.height)
        var maximum = 0f
        var total = 0.0
        for (vertical in 0 until expected.height) for (horizontal in 0 until expected.width) {
            val first = expected[horizontal, vertical]
            val second = actual[horizontal, vertical]
            val difference = maxOf(abs(first.red - second.red), abs(first.green - second.green),
                abs(first.blue - second.blue), abs(first.alpha - second.alpha))
            maximum = maxOf(maximum, difference)
            total += difference
        }
        val mean = total / (expected.width * expected.height)
        assertTrue("Backdrop replay must preserve pixels for $context: max=$maximum, mean=$mean",
            maximum <= 2f / 255f && mean <= .0005)
    }
}
