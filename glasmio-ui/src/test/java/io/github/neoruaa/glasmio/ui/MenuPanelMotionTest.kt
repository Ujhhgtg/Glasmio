package io.github.neoruaa.glasmio.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MenuPanelMotionTest {
    private val bounds = Rect(63f, 109f, 313f, 297f)

    @Test
    fun horizontalDragKeepsGrowingOutsideThePanelAtAnyDensity() {
        val input = MenuPanelInput(Offset(188f, 140f), Offset(353f, 140f), bounds)
        assertEquals(Offset(125f, 0f), input.internalTranslation)
        val unit = menuPanelTarget(input.translation, input.internalTranslation, bounds.size, 0f, 0f, 1f)
        assertEquals(1.01f, unit.scale.x, 0.0001f)
        assertEquals(0.99f, unit.scale.y, 0.0001f)
        assertEquals(2.525f, unit.translation.x * unit.scale.x, 0.0001f)
        val dense = menuPanelTarget(input.translation * 3f, input.internalTranslation * 3f, bounds.size * 3f, 0f, 0f, 3f)
        assertEquals(unit.scale, dense.scale)
        assertEquals(unit.translation.x * 3f, dense.translation.x, 0.0001f)
    }

    @Test
    fun verticalPulseMirrorsTheAttachmentEdgeAndRetainsDriftDirection() {
        val size = Size(250f, 188f)
        val below = menuPanelTarget(Offset.Zero, Offset.Zero, size, 800f, 0f, 1f)
        val above = menuPanelTarget(Offset.Zero, Offset.Zero, size, 800f, 1f, 1f)
        assertEquals(0.98f, below.scale.x, 0.0001f)
        assertEquals(1.02f, above.scale.x, 0.0001f)
        assertEquals(2.24f, below.translation.y, 0.0001f)
        assertEquals(below.translation.y, above.translation.y, 0.0001f)
    }

    @Test
    fun movingAwayFromAnExternalTriggerDoesNotInvertThePanelFlex() {
        val input = MenuPanelInput(Offset(188f, 80f), Offset(188f, 60f), bounds)
        assertEquals(Offset.Zero, input.internalTranslation)
        val target = menuPanelTarget(input.translation, input.internalTranslation, bounds.size, 0f, 0f, 1f)
        assertEquals(-188f * 20f / 6000f, target.translation.y, 0.0001f)
    }

    @Test
    fun entryGatedFlexWaitsForMenuEntryReanchorsAndReleasesAboveTopEdge() {
        val gate = MenuPanelFlexGate()
        val bubbleOrigin = Offset(180f, 60f)

        // Staying on the message bubble, reaction bar, or empty side area must not flex the menu.
        assertNull(gate.resolve(1, bubbleOrigin, Offset(180f, 30f), bounds, fromThisPanel = false, requireEntry = true))
        assertNull(gate.resolve(1, bubbleOrigin, Offset(340f, 200f), bounds, fromThisPanel = false, requireEntry = true))

        // Entering the menu re-anchors origin at the entry point so there is no sudden jump.
        val entry = Offset(180f, 120f)
        val entered = gate.resolve(1, bubbleOrigin, entry, bounds, fromThisPanel = false, requireEntry = true)
        assertEquals(MenuPanelInput(entry, entry, bounds), entered)

        // Dragging outside left, right, and bottom keeps flexing while y >= bounds.top.
        assertEquals(
            MenuPanelInput(entry, Offset(20f, 150f), bounds),
            gate.resolve(1, bubbleOrigin, Offset(20f, 150f), bounds, fromThisPanel = false, requireEntry = true),
        )
        assertEquals(
            MenuPanelInput(entry, Offset(360f, 150f), bounds),
            gate.resolve(1, bubbleOrigin, Offset(360f, 150f), bounds, fromThisPanel = false, requireEntry = true),
        )
        assertEquals(
            MenuPanelInput(entry, Offset(180f, 360f), bounds),
            gate.resolve(1, bubbleOrigin, Offset(180f, 360f), bounds, fromThisPanel = false, requireEntry = true),
        )

        // Moving back above the menu's top edge releases the panel immediately.
        assertNull(gate.resolve(1, bubbleOrigin, Offset(180f, bounds.top - 1f), bounds, fromThisPanel = false, requireEntry = true))
        // Staying outside the menu after release must stay inactive until re-entering.
        assertNull(gate.resolve(1, bubbleOrigin, Offset(360f, 150f), bounds, fromThisPanel = false, requireEntry = true))

        // Re-entering re-anchors cleanly at the new entry point.
        val reentry = Offset(200f, 140f)
        assertEquals(
            MenuPanelInput(reentry, reentry, bounds),
            gate.resolve(1, bubbleOrigin, reentry, bounds, fromThisPanel = false, requireEntry = true),
        )
    }

    @Test
    fun entryGatedFlexPreservesOriginForPressesStartedInsideTheMenu() {
        val gate = MenuPanelFlexGate()
        val pressOrigin = Offset(150f, 150f)

        assertEquals(
            MenuPanelInput(pressOrigin, Offset(150f, 200f), bounds),
            gate.resolve(2, pressOrigin, Offset(150f, 200f), bounds, fromThisPanel = true, requireEntry = true),
        )
        assertNull(
            gate.resolve(2, pressOrigin, Offset(150f, bounds.top - 5f), bounds, fromThisPanel = true, requireEntry = true),
        )
    }
}
