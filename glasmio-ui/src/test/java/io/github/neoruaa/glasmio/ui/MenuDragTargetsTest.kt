package io.github.neoruaa.glasmio.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuDragTargetsTest {
    @Test
    fun panelDragSuppressesFirstTickOnlyForInitialPressedRow() {
        val filter = MenuDragHapticFilter<String>()
        val rowA = "A"
        val rowB = "B"

        // Dragging starts while still inside the already-pressed row A: no tick.
        assertFalse(filter.shouldTick(session = 1, row = rowA) { rowA })
        // Moving to row B ticks once.
        assertTrue(filter.shouldTick(session = 1, row = rowB) { rowA })
        // Moving back to row A now ticks because we already left it.
        assertTrue(filter.shouldTick(session = 1, row = rowA) { rowA })
    }

    @Test
    fun panelDragTicksWhenFirstMoveAlreadyCrossesIntoAnotherRow() {
        val filter = MenuDragHapticFilter<String>()
        val rowA = "A"
        val rowB = "B"

        assertTrue(filter.shouldTick(session = 1, row = rowB) { rowA })
    }

    @Test
    fun panelDragTicksAfterLeavingAndReenteringInitialRow() {
        val filter = MenuDragHapticFilter<String>()
        val rowA = "A"

        assertFalse(filter.shouldTick(session = 1, row = rowA) { rowA })
        assertFalse(filter.shouldTick(session = 1, row = null) { rowA })
        assertTrue(filter.shouldTick(session = 1, row = rowA) { rowA })
    }

    @Test
    fun anchorLongPressTicksOnFirstEnteredRow() {
        val filter = MenuDragHapticFilter<String>()
        val rowA = "A"
        val rowB = "B"

        assertTrue(filter.shouldTick(session = 1, row = rowA) { null })
        assertTrue(filter.shouldTick(session = 1, row = rowB) { null })
    }

    @Test
    fun resetClearsStateBetweenSessions() {
        val filter = MenuDragHapticFilter<String>()
        val rowA = "A"
        val rowB = "B"

        assertFalse(filter.shouldTick(session = 1, row = rowA) { rowA })
        filter.reset()
        assertFalse(filter.shouldTick(session = 2, row = rowB) { rowB })
        assertTrue(filter.shouldTick(session = 2, row = rowA) { rowB })
    }
}
