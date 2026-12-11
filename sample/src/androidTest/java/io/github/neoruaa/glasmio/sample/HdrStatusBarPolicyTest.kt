package io.github.neoruaa.glasmio.sample

import android.app.Activity
import android.app.Application
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.neoruaa.glasmio.glass.render.readGlassDynamicRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
class HdrStatusBarPolicyTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    @Test fun hdrSettingRoundTripKeepsTheStatusBarBackgroundTransparent() {
        val context = rule.activity.applicationContext
        val previous = DemoPreferences.load(context,
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES)
        val application = rule.activity.application
        val priming = ContrastPrimingCallbacks()
        application.registerActivityLifecycleCallbacks(priming)
        try {
            DemoPreferences(dark = false).save(context)
            rule.activityRule.scenario.recreate()
            awaitHome()
            verifySystemBar("light-sdr", dark = false)
            rule.onNode(tab and hasContentDescription("Settings")).performTouchInput { click() }
            awaitSettings()
            val beforeHdr = rule.activity
            rule.onNodeWithContentDescription("HDR Effects").performScrollTo().performTouchInput { click() }
            awaitSettings(beforeHdr)
            rule.activityRule.scenario.onActivity {
                val dynamicRange = readGlassDynamicRange(it.window)
                assertEquals("The real setting respects the display's HDR capability", dynamicRange.displaySupportsHdr,
                    dynamicRange.hdrRequested)
            }
            verifySystemBar("light-hdr-setting", dark = false)
            rule.onNodeWithContentDescription("Dark Appearance").performScrollTo().performTouchInput { click() }
            verifySystemBar("dark-hdr-setting", dark = true)
            rule.onNodeWithContentDescription("Dark Appearance").performScrollTo().performTouchInput { click() }
            verifySystemBar("light-hdr-restored", dark = false)
            val beforeSdr = rule.activity
            rule.onNodeWithContentDescription("HDR Effects").performScrollTo().performTouchInput { click() }
            awaitSettings(beforeSdr)
            rule.activityRule.scenario.onActivity { assertEquals(ActivityInfo.COLOR_MODE_DEFAULT, it.window.colorMode) }
            verifySystemBar("light-sdr-restored", dark = false)
            rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            awaitSettings()
            verifySystemBar("light-sdr-resumed", dark = false)
            rule.runOnUiThread { assertTrue("The fixture must exercise inherited contrast on every recreated output host", priming.count >= 3) }
        } finally {
            application.unregisterActivityLifecycleCallbacks(priming)
            previous.save(context)
            rule.activityRule.scenario.recreate()
        }
    }

    @Test fun forcedHdrWindowAttributesPreserveTheTransparentStatusPolicy() {
        val context = rule.activity.applicationContext
        val previous = DemoPreferences.load(context,
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES)
        try {
            DemoPreferences(dark = false).save(context)
            rule.activityRule.scenario.recreate()
            awaitHome()
            for (mode in listOf(ActivityInfo.COLOR_MODE_HDR, ActivityInfo.COLOR_MODE_DEFAULT)) {
                rule.activityRule.scenario.onActivity {
                    it.window.colorMode = mode
                    if (Build.VERSION.SDK_INT >= 35) it.window.desiredHdrHeadroom = if (mode == ActivityInfo.COLOR_MODE_HDR) 0f else 1f
                }
                rule.waitForIdle()
                rule.activityRule.scenario.onActivity { assertEquals(mode, it.window.colorMode) }
                verifySystemBar("forced-window-mode-$mode", dark = false)
                rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
                rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
                awaitHome()
                verifySystemBar("forced-window-mode-$mode-resumed", dark = false)
            }
        } finally {
            previous.save(context)
            rule.activityRule.scenario.recreate()
        }
    }

    private fun awaitHome() {
        rule.waitUntil(30_000) {
            rule.onAllNodes(tab and hasContentDescription("Home") and isSelected())
                .fetchSemanticsNodes(atLeastOneRootRequired = false).size == 1 &&
                rule.onAllNodesWithTag("component-catalog").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        rule.waitForIdle()
    }

    private fun awaitSettings(previous: MainActivity? = null) {
        rule.waitUntil(30_000) {
            (previous == null || rule.activity !== previous) &&
                rule.onAllNodes(tab and hasContentDescription("Settings") and isSelected())
                    .fetchSemanticsNodes(atLeastOneRootRequired = false).size == 1 &&
                rule.onAllNodesWithTag("settings-hdr-effects").fetchSemanticsNodes(atLeastOneRootRequired = false).size == 1
        }
        rule.waitForIdle()
    }

    @Suppress("DEPRECATION")
    private fun verifySystemBar(label: String, dark: Boolean) {
        rule.waitForIdle()
        var statusHeight = 0
        var diagnostics = ""
        rule.activityRule.scenario.onActivity { activity ->
            val window = activity.window
            val insets = requireNotNull(window.decorView.rootWindowInsets)
            statusHeight = insets.getInsets(WindowInsets.Type.statusBars()).top
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            val flags = window.attributes.flags
            diagnostics = "label=$label mode=${window.colorMode} flags=$flags statusColor=${window.statusBarColor} " +
                "contrast=${window.isStatusBarContrastEnforced} lightIcons=${!controller.isAppearanceLightStatusBars} " +
                "statusHeight=$statusHeight dynamicRange=${readGlassDynamicRange(window)}"
            assertFalse(diagnostics, window.isStatusBarContrastEnforced)
            assertEquals(diagnostics, Color.TRANSPARENT, window.statusBarColor)
            assertTrue(diagnostics, flags and WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS != 0)
            assertEquals(diagnostics, 0, flags and WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
            assertEquals(diagnostics, !dark, controller.isAppearanceLightStatusBars)
        }
        assertTrue("Status bars must be visible for the screenshot fixture: $diagnostics", statusHeight > 0)
        val screenshot = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        val directory = File(rule.activity.filesDir, "hdr-status-bar")
        directory.mkdirs()
        val image = File(directory, "$label.png")
        image.outputStream().use { screenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val row = (statusHeight * .65f).roundToInt().coerceIn(0, screenshot.height - 1)
        val contentRow = (statusHeight + with(rule.density) { 8.dp.roundToPx() }).coerceAtMost(screenshot.height - 1)
        val samples = listOf(.28f, .34f, .64f, .70f).map { fraction ->
            val column = (screenshot.width * fraction).roundToInt().coerceIn(0, screenshot.width - 1)
            val bar = screenshot.getPixel(column, row)
            val body = screenshot.getPixel(column, contentRow)
            val difference = maxOf(abs(Color.red(bar) - Color.red(body)), abs(Color.green(bar) - Color.green(body)),
                abs(Color.blue(bar) - Color.blue(body))) / 255f
            Triple(column, difference, (Color.red(bar) + Color.green(bar) + Color.blue(bar)) / (3f * 255f))
        }
        File(directory, "$label.txt").writeText("$diagnostics\nsamples=$samples\nscreenshot=${image.absolutePath}\n")
        assertTrue("The status background must continue the page background: $diagnostics samples=$samples image=$image",
            samples.all { it.second < .12f && (dark || it.third > .65f) })
    }

    private class ContrastPrimingCallbacks : Application.ActivityLifecycleCallbacks {
        var count = 0

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            if (activity is MainActivity) {
                activity.window.decorView.requestApplyInsets()
                activity.window.isStatusBarContrastEnforced = true
                count++
            }
        }

        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }
}
