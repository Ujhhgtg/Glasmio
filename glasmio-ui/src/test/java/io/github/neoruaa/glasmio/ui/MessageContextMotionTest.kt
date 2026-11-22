package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageContextMotionTest {
    @Test fun tapbackPartsKeepTheirNativeIndependentDelaysAndSettleExactly() {
        fun at(channel: MessageContextMotion.Channel, millis: Long) =
            MessageContextMotion.value(channel, millis * 1_000_000, true)
        assertEquals(0f, at(MessageContextMotion.Channel.Pill, 110), 0f)
        assertTrue(at(MessageContextMotion.Channel.Pill, 140) > 0f)
        assertEquals(0f, at(MessageContextMotion.Channel.EmojiSize, 190), 0f)
        assertTrue(at(MessageContextMotion.Channel.EmojiY, 190) > 0f)
        assertEquals(0f, at(MessageContextMotion.Channel.MediumY, 225), 0f)
        assertTrue(at(MessageContextMotion.Channel.SmallY, 225) > 0f)
        for (channel in MessageContextMotion.Channel.entries) {
            assertEquals(1f, at(channel, MessageContextMotion.EnterDurationMillis), 0f)
        }
    }

    @Test fun dismissalKeepsDelayedEmojiMotionAndReleasesEveryChannel() {
        val channels = MessageContextMotion.Channel.entries
        for (channel in channels) {
            assertEquals(1f, MessageContextMotion.value(channel, 0L, false), 0f)
            assertEquals(0f, MessageContextMotion.value(channel, MessageContextMotion.ExitDurationMillis * 1_000_000, false), 0f)
        }
        assertEquals(1f, MessageContextMotion.value(MessageContextMotion.Channel.EmojiY, 90_000_000L, false), 0f)
        assertTrue(MessageContextMotion.value(MessageContextMotion.Channel.Pill, 90_000_000L, false) < 1f)
    }

    @Test fun dismissalFinishesAtTheLastVisibleLobeWithoutReappearing() {
        assertTrue(MessageContextMotion.ExitDurationMillis in 400L..450L)
        for (channel in MessageContextMotion.Channel.entries) {
            var previous = 1f
            for (millis in 0L..1200L step 4) {
                val value = MessageContextMotion.value(channel, millis * 1_000_000, false)
                assertTrue("$channel cannot reappear at $millis ms", value <= previous)
                assertTrue("$channel cannot have negative geometry", value >= 0f)
                previous = value
            }
        }
    }

    @Test fun entrySpringSettlesWithoutSnappingThePreviewOrActionMenuByAPixel() {
        val animation = TargetBasedAnimation(
            animationSpec = MessageContextMotion.EnterSpring,
            typeConverter = Float.VectorConverter,
            initialValue = 0f,
            targetValue = 1f,
        )
        val beforeFinish = animation.getValueFromNanos(animation.durationNanos - 1_000_000L)
        val snapDistance = abs(1f - beforeFinish) * 1200f
        val original = TargetBasedAnimation(
            animationSpec = spring<Float>(dampingRatio = 0.8f, stiffness = 385.5314f),
            typeConverter = Float.VectorConverter,
            initialValue = 0f,
            targetValue = 1f,
        )
        val originalSnap = abs(1f - original.getValueFromNanos(original.durationNanos - 1_000_000L)) * 1200f
        assertTrue(snapDistance < originalSnap)
        assertTrue("The final presentation frame cannot snap $snapDistance px", snapDistance < 1f)
    }
}
