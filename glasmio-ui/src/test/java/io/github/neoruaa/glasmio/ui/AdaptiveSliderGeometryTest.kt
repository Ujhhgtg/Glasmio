package io.github.neoruaa.glasmio.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AdaptiveSliderGeometryTest {
    @Test fun thumbTravelKeepsAnOffCenterGrabAtTheSamePoint() {
        val left = 80f
        val width = 360f
        val unit = 120f
        val grabOffset = -36f
        val start = adaptiveThumbCenter(left, width, unit, .1f) + grabOffset
        assertEquals(.1f, adaptiveValueAtPointer(left, width, unit, start, grabOffset), .00001f)
        assertEquals(.5f, adaptiveValueAtPointer(left, width, unit, start + 96f, grabOffset), .00001f)
        assertEquals(.9f, adaptiveValueAtPointer(left, width, unit, start + 192f, grabOffset), .00001f)
    }

    @Test fun trackTapsUseTheThumbCentersAndClampOutsideItsTravel() {
        assertEquals(0f, adaptiveValueAtPointer(80f, 360f, 120f, 80f, 0f), 0f)
        assertEquals(0f, adaptiveValueAtPointer(80f, 360f, 120f, 140f, 0f), 0f)
        assertEquals(.5f, adaptiveValueAtPointer(80f, 360f, 120f, 260f, 0f), 0f)
        assertEquals(1f, adaptiveValueAtPointer(80f, 360f, 120f, 380f, 0f), 0f)
        assertEquals(1f, adaptiveValueAtPointer(80f, 360f, 120f, 440f, 0f), 0f)
    }

    @Test fun collapsingTheAdaptiveCellMovesItsGlyphBackIntoTheSameCell() {
        assertEquals(164f, adaptiveThumbCenter(80f, 360f, 120f, .1f), 0f)
        assertEquals(152f, adaptiveThumbCenter(80f, 240f, 120f, .1f), 0f)
        assertEquals(140f, adaptiveThumbCenter(80f, 120f, 120f, .1f), 0f)
        assertEquals(140f, adaptiveThumbCenter(80f, 120f, 120f, .9f), 0f)
    }
}
