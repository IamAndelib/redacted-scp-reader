package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.NewsprintFaded
import app.redacted.reader.designsystem.NewsprintInk
import app.redacted.reader.designsystem.NewsprintLink
import app.redacted.reader.designsystem.NewsprintPaper
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.TitleFont
import app.redacted.reader.model.Block
import app.redacted.reader.model.Span

/**
 * A newspaper cutting on its own paper, or as a plain card in the reading style; the tab above its corner holds both,
 * the chosen one filled. Each clipping keeps its own choice while the file is open.
 */
@Composable
internal fun ClippingView(clipping: Block.Clipping, actions: BlockActions, modifier: Modifier = Modifier, plainAtFirst: Boolean = false) {
    var plain by rememberSaveable { mutableStateOf(plainAtFirst) }
    val colors = MaterialTheme.colorScheme
    val paper = if (plain) cardGround() else NewsprintPaper
    val ink = if (plain) colors.onSurface else NewsprintInk
    val faded = if (plain) colors.onSurfaceVariant else NewsprintFaded
    val scheme = if (plain) {
        colors
    } else {
        colors.copy(
            primary = NewsprintLink,
            onSurface = NewsprintInk,
            onSurfaceVariant = NewsprintFaded,
            outline = NewsprintFaded,
            outlineVariant = NewsprintFaded,
        )
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        FileTabs(listOf(stringResource(R.string.newsprint), stringResource(R.string.plain)), if (plain) 1 else 0, {
            plain = it == 1
        }, paper, ink = ink)
        MaterialTheme(colorScheme = scheme) {
            CompositionLocalProvider(LocalContentColor provides ink) {
                val card = Modifier.fillMaxWidth().testTag(
                    "clipping",
                ).background(paper, Rounding.Card.copy(topEnd = CornerSize(0.dp))).padding(16.dp)
                if (plain) {
                    PlainClipping(clipping, actions, card)
                    return@CompositionLocalProvider
                }
                Column(card, Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                    val center = TextAlign.Center
                    val masthead =
                        TextStyle(fontFamily = TitleFont, fontSize = TextSize.DISPLAY, lineHeight = 36.sp, fontWeight = FontWeight.Black)
                    SpanText(
                        clipping.masthead,
                        actions,
                        Modifier.semantics {
                            heading()
                        },
                        style = masthead.copy(textAlign = center, color = ink),
                    )
                    if (clipping.subtitle.isNotEmpty()) {
                        SpanText(
                            clipping.subtitle,
                            actions,
                            style = TextStyle(
                                fontFamily = BookFont,
                                fontSize = TextSize.NAME,
                                lineHeight = 22.sp,
                                fontStyle = FontStyle.Italic,
                                textAlign = center,
                                color = faded,
                            ),
                        )
                    }
                    if (clipping.dateline.isNotEmpty()) Dateline(clipping.dateline, actions, ink, faded)
                    clipping.headlines.forEachIndexed { i, headline ->
                        val size = if (i == 0) TextSize.HEADING else TextSize.STORY
                        SpanText(
                            headline,
                            actions,
                            style = TextStyle(
                                fontFamily = BookFont,
                                fontSize = size,
                                lineHeight = size * 1.25f,
                                fontWeight = FontWeight.Bold,
                                textAlign = center,
                                color = ink,
                            ),
                        )
                    }
                    if (clipping.body.isNotEmpty()) {
                        CompositionLocalProvider(
                            LocalBodyText provides BookText.copy(color = ink, fontSize = TextSize.NAME, lineHeight = 25.sp),
                        ) {
                            TabContent(clipping.body, actions)
                        }
                    }
                }
            }
        }
    }
}

/**
 * A clipping as a card in the reading style: the paper, its motto, place and date as one typewriter line, the headline
 * in bold, the words in the reading font, and each picture as a line with its description that shows it when tapped.
 */
@Composable
private fun PlainClipping(clipping: Block.Clipping, actions: BlockActions, modifier: Modifier) =
    Column(modifier, Arrangement.spacedBy(10.dp)) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        val about = listOf(listOf(clipping.masthead, clipping.subtitle), clipping.dateline).flatten().filter { it.isNotEmpty() }
        val line = about.flatMapIndexed { i, spans -> if (i == 0) spans else listOf(Span.Text(" · ")) + spans }
        SpanText(
            line,
            actions,
            Modifier.semantics {
                heading()
            },
            style = TextStyle(fontFamily = FactFont, fontSize = TextSize.FINE, lineHeight = 17.sp, letterSpacing = 0.4.sp, color = muted),
        )
        clipping.headlines.forEach {
            SpanText(it, actions, style = BookText.copy(fontWeight = FontWeight.Bold, fontSize = TextSize.STORY, lineHeight = 24.sp))
        }
        if (clipping.body.isNotEmpty()) {
            CompositionLocalProvider(LocalPictureLines provides true) { TabContent(clipping.body, actions) }
        }
    }

/** The line between rules under the paper's name: its price, its date, its edition. */
@Composable
private fun Dateline(cells: List<List<Span>>, actions: BlockActions, rule: Color, color: Color) = Column(Modifier.fillMaxWidth()) {
    HorizontalDivider(thickness = 1.5.dp, color = rule)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.SpaceBetween) {
        cells.forEach {
            SpanText(
                it,
                actions,
                style = TextStyle(
                    fontFamily = FactFont,
                    fontSize = TextSize.FINE,
                    lineHeight = 16.sp,
                    color = color,
                    textAlign = TextAlign.Center,
                ),
            )
        }
    }
    HorizontalDivider(thickness = 1.5.dp, color = rule)
}
