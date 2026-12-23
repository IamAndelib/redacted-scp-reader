package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.afterTouch
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize

/** The shape and ground of every card on a page. */
@Composable
internal fun Modifier.card(ground: Color = cardGround()) = fillMaxWidth().clip(Rounding.Card).background(ground)

/**
 * The title of every card: typewriter letters, at the left. Its color says what it does: the accent when a touch opens
 * the card, amber when it warns or asks for a login, else the color of the words around it.
 */
internal val CardTitle =
    TextStyle(
        fontFamily = FactFont,
        fontSize = TextSize.PLAIN,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
    )

/** What a card of something that plays or runs is, and under it a fact or two. */
@Composable
internal fun MediaWords(title: String, facts: String, modifier: Modifier = Modifier) = Column(modifier, Arrangement.spacedBy(2.dp)) {
    Text(title, style = CardTitle)
    Text(
        facts,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontFamily = FactFont,
        fontSize = TextSize.FINE,
        lineHeight = 17.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The bar under a screen that plays or runs: what is there, its words or its line, and at the end what fills the screen. */
@Composable
internal fun MediaBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) = Row(
    modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 4.dp, vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    content = content,
)

/** The one filled button of a card or a sheet, for its main step; everything else there is a [TextAction]. */
@Composable
internal fun MainButton(
    words: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: String? = null,
    ground: Color = MaterialTheme.colorScheme.primary,
    ink: Color = MaterialTheme.colorScheme.onPrimary,
) = Row(
    modifier.heightIn(min = 48.dp).clip(Rounding.Piece).background(ground)
        .clickable(role = Role.Button, onClick = afterTouch(onClick)).padding(horizontal = 16.dp, vertical = 8.dp),
    Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    Alignment.CenterVertically,
) {
    if (glyph != null) Glyph(glyph, null, size = 18.dp, color = ink)
    Text(words, color = ink, fontSize = TextSize.PLAIN, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
}
