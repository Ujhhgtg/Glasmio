package io.github.neoruaa.glasmio.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageReactionGeometryTest {
    @Test
    fun shrinkingPrimitivesAreCheckedAfterPixelConversion() {
        val geometry = ReactionGeometry(
            pill = Rect(1200f, 1200f, 1200.0001f, 1200.0001f),
            emoji = Offset(1200f, 1200f), emojiRadius = 0.0001f,
            medium = Offset(1200f, 1200f), mediumRadius = 0.00001f,
            small = Offset(1200f, 1200f), smallRadius = 0.000001f,
            smoothness = 3.9f,
        )
        assertTrue(reactionPrimitiveBounds(geometry, Density(3.25f)).isEmpty())
    }

    @Test
    fun interruptedEntryKeepsEveryNativePrimitiveFiniteAndNondegenerate() {
        for (density in listOf(1f, 2.625f, 3.25f)) {
            for (enteredMillis in listOf(1L, 8L, 64L, 101L, 110L, 128L, 192L, 320L)) {
                val entered = MessageContextMotion.Channel.entries.map { channel ->
                    MessageContextMotion.value(channel, enteredMillis * 1_000_000, true)
                }
                for (exitingMicros in listOf(0L, 80_000L, 320_000L, 335_000L, 336_000L, 336_500L, 337_000L, 429_000L)) {
                    val values = FloatArray(entered.size) { index ->
                        entered[index] * MessageContextMotion.value(
                            MessageContextMotion.Channel.entries[index], exitingMicros * 1000, false,
                        )
                    }
                    val geometry = reactionGeometry(360f, MessageContextMotion.PickerHeight, 280f, true, values)
                    reactionPrimitiveBounds(geometry, Density(density)).forEach { bounds ->
                        assertTrue(bounds.width >= 1f / 32f && bounds.height >= 1f / 32f)
                        assertTrue(listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
                    }
                }
            }
        }
    }

    @Test
    fun reactionEnvelopeHasNoLastFrameSizeOrPositionJump() {
        fun geometryAt(millis: Long) = reactionGeometry(
            360f, MessageContextMotion.PickerHeight, 280f, true,
            FloatArray(MessageContextMotion.Channel.entries.size) { index ->
                MessageContextMotion.value(MessageContextMotion.Channel.entries[index], millis * 1_000_000, true)
            },
        )
        val before = geometryAt(MessageContextMotion.EnterDurationMillis - 1)
        val settled = geometryAt(MessageContextMotion.EnterDurationMillis)
        assertTrue((before.pill.topLeft - settled.pill.topLeft).getDistance() * 4f < 1f)
        assertTrue((before.pill.bottomRight - settled.pill.bottomRight).getDistance() * 4f < 1f)
        assertTrue((before.emoji - settled.emoji).getDistance() * 4f < 1f)
        assertTrue((before.medium - settled.medium).getDistance() * 4f < 1f)
        assertTrue((before.small - settled.small).getDistance() * 4f < 1f)
    }
}
