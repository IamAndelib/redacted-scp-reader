package app.redacted.reader.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/** One folder of the fan: how far it leans, in degrees, where it starts, in dp, and its color. */
private class Fanned(val lean: Float, val start: Float, val color: Color)

/** From the last to the first. The middle one starts far enough back for its corner to stay behind the first. */
private val Fan = listOf(
    Fanned(-13f, 9f, lerp(NoClass, Color.Black, 0.4f)),
    Fanned(0f, 11f, lerp(NoClass, Color.Black, 0.21f)),
    Fanned(13f, 17f, NoClass),
)

/** Three folders pulled out of a stack. They only decorate; [edge] is the color of what they lie on and keeps them apart. */
@Composable
fun FolderFan(edge: Color, modifier: Modifier = Modifier) = Canvas(modifier.size(62.dp, 50.dp)) {
    val unit = 1.dp.toPx()
    val folder = smallFolder(unit)
    Fan.forEach {
        withTransform({
            translate(it.start * unit, 7 * unit)
            rotate(it.lean, Offset(21 * unit, 32 * unit))
        }) {
            drawPath(folder, it.color)
            drawPath(folder, edge, style = Stroke(1.5f * unit, join = StrokeJoin.Round))
        }
    }
}

/** A folder with its tab at the left, 40 by 33 [unit]s. */
private fun smallFolder(unit: Float) = Path().apply {
    fun x(value: Float) = value * unit
    moveTo(0f, x(3f))
    quadraticTo(0f, 0f, x(3f), 0f)
    lineTo(x(14f), 0f)
    cubicTo(x(17f), 0f, x(17f), x(5f), x(20f), x(5f))
    lineTo(x(37f), x(5f))
    quadraticTo(x(40f), x(5f), x(40f), x(8f))
    lineTo(x(40f), x(30f))
    quadraticTo(x(40f), x(33f), x(37f), x(33f))
    lineTo(x(3f), x(33f))
    quadraticTo(0f, x(33f), 0f, x(30f))
    close()
}
