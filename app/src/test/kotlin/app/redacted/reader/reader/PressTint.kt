package app.redacted.reader.reader

import android.graphics.Bitmap
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import kotlinx.coroutines.launch

/**
 * A press mark the test can see, in place of the ripple (which Robolectric doesn't draw): solid red over the whole of
 * the node it marks, while pressed. Provided as `LocalIndication`, it shows where a control's press tint goes.
 */
internal object SolidPress : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Mark(interactionSource)

    override fun equals(other: Any?) = other === this

    override fun hashCode() = 1

    private class Mark(private val source: InteractionSource) :
        Modifier.Node(),
        DrawModifierNode {
        private var pressed = false

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect {
                    pressed = it is PressInteraction.Press
                    invalidateDraw()
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            if (pressed) drawRect(Color.Red)
        }
    }
}

/**
 * Presses [target] and counts the pixels its press tint changed inside [touch] (where a finger counts) but outside
 * [shape] (what the control looks like): 0 when the tint stays inside the control's own shape. Bounds are in the root's
 * pixels, as `boundsInRoot` gives them.
 */
internal fun ComposeTestRule.tintOutside(target: SemanticsNodeInteraction, touch: Rect, shape: Rect): Int {
    mainClock.autoAdvance = false
    val before = onRoot().captureToImage().asAndroidBitmap()
    target.performTouchInput { down(center) }
    mainClock.advanceTimeBy(400)
    val pressed = onRoot().captureToImage().asAndroidBitmap()
    target.performTouchInput { cancel() }
    mainClock.autoAdvance = true
    return changedOutside(before, pressed, touch, shape)
}

private fun changedOutside(before: Bitmap, after: Bitmap, touch: Rect, shape: Rect): Int {
    var changed = 0
    for (y in touch.top.toInt() until touch.bottom.toInt().coerceAtMost(before.height)) {
        for (x in touch.left.toInt() until touch.right.toInt().coerceAtMost(before.width)) {
            // A pixel's width of give at the shape's edge, where it is drawn soft.
            val inside = x >= shape.left - 1 && x <= shape.right + 1 && y >= shape.top - 1 && y <= shape.bottom + 1
            if (!inside && before.getPixel(x, y) != after.getPixel(x, y)) changed++
        }
    }
    return changed
}

/** Presses [target] and tells whether its press tint reached its top-left corner, and its middle. */
internal fun ComposeTestRule.pressReaches(target: SemanticsNodeInteraction): Pair<Boolean, Boolean> {
    val bounds = target.fetchSemanticsNode().boundsInRoot
    mainClock.autoAdvance = false
    val before = onRoot().captureToImage().asAndroidBitmap()
    target.performTouchInput { down(center) }
    mainClock.advanceTimeBy(400)
    val pressed = onRoot().captureToImage().asAndroidBitmap()
    target.performTouchInput { cancel() }
    mainClock.autoAdvance = true
    fun changed(x: Float, y: Float) = before.getPixel(x.toInt(), y.toInt()) != pressed.getPixel(x.toInt(), y.toInt())
    return changed(bounds.left + 1, bounds.top + 1) to changed(bounds.center.x, bounds.center.y)
}
