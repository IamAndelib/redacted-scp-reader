package app.redacted.reader.designsystem

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** The roundings of the app. */
object Rounding {
    /** Small pieces: a button, a field, a stamp, a square with a symbol. */
    val Piece = RoundedCornerShape(4.dp)

    /** Cards and pictures. */
    val Card = RoundedCornerShape(8.dp)

    /** The top or the bottom of a card that goes on, or a tab. */
    val CardTop = Card.copy(bottomStart = Square, bottomEnd = Square)
    val CardBottom = Card.copy(topStart = Square, topEnd = Square)

    /** What comes up from below. */
    val Sheet = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)

    /** The glass of an old tube screen, which bulges. */
    val Tube = RoundedCornerShape(24.dp)
}

private val Square = CornerSize(0.dp)
