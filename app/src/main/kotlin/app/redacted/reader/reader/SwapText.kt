package app.redacted.reader.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import app.redacted.reader.model.Span

/** Marks the words with a dotted line under them: others take their place at a tap. */
internal const val DOTTED = "dotted"

/** Which words of a text, counted from 0, are swapped for their other side now; [onSwap] swaps them, or swaps them back. */
@Immutable
class Swaps(val swapped: Set<Int> = emptySet(), val onSwap: (Int) -> Unit = {})

/** The swaps of a text, kept as long as it says the same. */
@Composable
internal fun rememberSwaps(spans: List<Span>): Swaps {
    var swapped by rememberSaveable(spans) { mutableStateOf(emptyList<Int>()) }
    return remember(swapped) { Swaps(swapped.toSet()) { swapped = if (it in swapped) swapped - it else swapped + it } }
}

/** Whether a link is somewhere in the text. */
internal fun List<Span>.hasLink(): Boolean = any {
    when (it) {
        is Span.Link -> true
        is Span.Bold -> it.spans.hasLink()
        is Span.Italic -> it.spans.hasLink()
        is Span.Strike -> it.spans.hasLink()
        is Span.Underline -> it.spans.hasLink()
        is Span.Swap -> (it.shown + it.under).hasLink()
        is Span.Text, is Span.FootnoteRef, Span.LineBreak, Span.Unsupported -> false
    }
}

/** Draws the dotted lines under the words of [text] marked [DOTTED], where [laid] has put them. Text styles have no such line. */
internal fun Modifier.dottedLines(text: AnnotatedString, color: Color, laid: () -> TextLayoutResult?): Modifier {
    val dotted = text.getStringAnnotations(DOTTED, 0, text.length)
    if (dotted.isEmpty()) return this
    return drawBehind { laid()?.let { layout -> dotted.forEach { dots(layout, it.start, it.end, color) } } }
}

private fun DrawScope.dots(laid: TextLayoutResult, start: Int, end: Int, color: Color) {
    // The words may have changed since they were laid out.
    if (start >= end || end > laid.layoutInput.text.length) return
    val dots = PathEffect.dashPathEffect(floatArrayOf(0.1f, 4.dp.toPx()))
    for (line in laid.getLineForOffset(start)..laid.getLineForOffset(end - 1)) {
        val from = maxOf(start, laid.getLineStart(line))
        val to = minOf(end, laid.getLineEnd(line, visibleEnd = true))
        if (from >= to) continue
        val words = laid.getPathForRange(from, to).getBounds()
        val y = laid.getLineBaseline(line) + 4.dp.toPx()
        drawLine(color, Offset(words.left, y), Offset(words.right, y), 1.5.dp.toPx(), StrokeCap.Round, dots)
    }
}
