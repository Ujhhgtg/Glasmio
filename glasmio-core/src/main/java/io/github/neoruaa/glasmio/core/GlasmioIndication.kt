package io.github.neoruaa.glasmio.core

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Immutable
class GlasmioIndication(
    private val color: Color = Color.Black,
    private val pressedAlpha: Float = 0.10f,
    private val animated: Boolean = false,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        GlasmioIndicationNode(interactionSource, color, pressedAlpha, animated)

    override fun equals(other: Any?): Boolean = other is GlasmioIndication &&
        color == other.color && pressedAlpha == other.pressedAlpha && animated == other.animated

    override fun hashCode(): Int = 31 * (31 * color.hashCode() + pressedAlpha.hashCode()) + animated.hashCode()
}

private class GlasmioIndicationNode(
    private val interactionSource: InteractionSource,
    private val color: Color,
    private val pressedAlpha: Float,
    private val animated: Boolean,
) : Modifier.Node(), DrawModifierNode {
    private val interactions = mutableSetOf<Interaction>()
    private var opacity = Animatable(0f)
    private var animation: Job? = null

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press, is HoverInteraction.Enter, is FocusInteraction.Focus ->
                        interactions.add(interaction)
                    is PressInteraction.Release -> interactions.remove(interaction.press)
                    is PressInteraction.Cancel -> interactions.remove(interaction.press)
                    is HoverInteraction.Exit -> interactions.remove(interaction.enter)
                    is FocusInteraction.Unfocus -> interactions.remove(interaction.focus)
                    else -> return@collect
                }
                val target = when {
                    interactions.any { it is PressInteraction.Press } -> pressedAlpha.coerceIn(0f, 1f)
                    interactions.any { it is FocusInteraction.Focus } -> 0.08f
                    interactions.any { it is HoverInteraction.Enter } -> 0.05f
                    else -> 0f
                }
                animation?.cancel()
                animation = coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    if (animated) opacity.animateTo(target, tween(150))
                    else opacity.snapTo(target)
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val alpha = opacity.value
        if (alpha > 0f) drawRect(color, alpha = alpha)
    }

    override fun onDetach() {
        interactions.clear()
        animation = null
        opacity = Animatable(0f)
    }
}
