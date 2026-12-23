package app.redacted.reader.designsystem

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp

/**
 * The interface's icons: characters of the interface font ([PlainFont]), drawn as text in its color. The symbols of the
 * object classes are pictures of their own and not here.
 */
object Glyphs {
    const val BACK = "\uF053"
    const val NEXT = "\uF054"
    const val CLOSE = "\uF00D"
    const val CHECK = "\uF00C"
    const val PLUS = "\uF067"
    const val MINUS = "\uF068"
    const val SEARCH = "\uF002"
    const val PICTURE = "\uF03E"
    const val EXPAND = "\uF065"
    const val LIST = "\uF03A"
    const val LIGHT = "\uF042"
    const val RETURN = "\uF112"
    const val POWER = "\uF011"
    const val SITE = "\uF015"
    const val ARCHIVE = "\uF187"
    const val ORIENTATION = "\uF02D"
    const val EVIDENCE = "\uF02E"
    const val LOCK = "\uF023"
    const val FILE = "\uF15C"
    const val NEWSPRINT = "\uF1EA"
    const val HIDE = "\uF070"
    const val WARNING = "\uF071"
    const val GLOBE = "\uF0AC"
    const val AGAIN = "\uF021"
    const val PLAY = "\uF04B"
    const val PAUSE = "\uF04C"
    const val SOUND = "\uF028"
    const val TABLE = "\uF0CE"

    /** The font's own arrows. */
    const val UP = "\u2191"
    const val DOWN = "\u2193"

    /** A phone turning to stand upright, and one turning to lie sideways (U+F0886, U+F0885). */
    const val TURN_UPRIGHT = "\uDB82\uDC86"
    const val TURN_SIDEWAYS = "\uDB82\uDC85"

    /** Every icon by name, for the test that the font holds them. */
    val all: Map<String, String> = mapOf(
        "BACK" to BACK, "NEXT" to NEXT, "CLOSE" to CLOSE, "CHECK" to CHECK, "PLUS" to PLUS, "MINUS" to MINUS,
        "SEARCH" to SEARCH, "PICTURE" to PICTURE, "EXPAND" to EXPAND, "LIST" to LIST, "LIGHT" to LIGHT, "RETURN" to RETURN,
        "SITE" to SITE, "ARCHIVE" to ARCHIVE, "ORIENTATION" to ORIENTATION, "EVIDENCE" to EVIDENCE, "LOCK" to LOCK,
        "FILE" to FILE, "NEWSPRINT" to NEWSPRINT, "WARNING" to WARNING, "GLOBE" to GLOBE, "AGAIN" to AGAIN, "PLAY" to PLAY,
        "PAUSE" to PAUSE, "SOUND" to SOUND, "TABLE" to TABLE, "UP" to UP, "DOWN" to DOWN, "TURN_UPRIGHT" to TURN_UPRIGHT,
        "TURN_SIDEWAYS" to TURN_SIDEWAYS, "POWER" to POWER, "HIDE" to HIDE,
    )
}

/** One of [Glyphs], drawn as a letter of the interface font. [label] is what a screen reader says; null when it says nothing. */
@androidx.compose.runtime.Composable
fun Glyph(
    glyph: String,
    label: String?,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    size: androidx.compose.ui.unit.Dp = 20.dp,
    color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
    /** For a glyph over a picture, where no single color stands out everywhere. */
    shadow: androidx.compose.ui.graphics.Shadow? = null,
) {
    val fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { (size * 0.8f).toSp() }
    androidx.compose.material3.Text(
        glyph,
        modifier
            .let { if (label == null) it.clearAndSetSemantics {} else it.clearAndSetSemantics { contentDescription = label } }
            .size(size)
            .wrapContentSize(),
        color = color.takeOrElse { androidx.compose.material3.LocalContentColor.current },
        fontSize = fontSize,
        fontFamily = PlainFont,
        lineHeight = fontSize,
        style = androidx.compose.ui.text.TextStyle(
            shadow = shadow,
            platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
            ),
        ),
    )
}
