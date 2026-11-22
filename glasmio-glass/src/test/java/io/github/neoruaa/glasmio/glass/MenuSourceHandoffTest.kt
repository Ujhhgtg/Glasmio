package io.github.neoruaa.glasmio.glass

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuSourceHandoffTest {
    @Test
    fun aSourceCanStayVisibleUntilThePopupDrawsAndReturnBeforeItsLeaseEnds() {
        val anchor = GlasmioMenuAnchorState()
        val bounds = Rect(40f, 60f, 160f, 104f)
        anchor.bind(null, bounds)

        assertEquals(bounds, anchor.acquire(hideSource = false))
        assertTrue(anchor.isAcquired)
        assertFalse(anchor.isSourceHidden)

        anchor.hideSource()
        assertTrue(anchor.isSourceHidden)

        anchor.showSource()
        assertFalse(anchor.isSourceHidden)
        assertTrue(anchor.isAcquired)
        assertEquals(bounds, anchor.bounds)

        anchor.release()
        assertFalse(anchor.isAcquired)
        assertFalse(anchor.isSourceHidden)
    }
}
