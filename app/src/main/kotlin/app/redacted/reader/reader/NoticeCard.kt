package app.redacted.reader.reader

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.model.Block
import app.redacted.reader.model.mapText

/** An order set apart from the page, under a line: its title in capitals and its text. The line is plain: an order, not a warning. */
@Composable
internal fun NoticeCard(notice: Block.Notice, actions: BlockActions, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = Rounding.Card
    val line = colors.onSurface
    val text = BookText.copy(color = colors.onSurfaceVariant, fontSize = TextSize.NAME, lineHeight = 25.sp)
    Column(
        modifier.card(colors.surfaceContainer).border(1.dp, colors.outlineVariant, shape)
            .drawWithContent {
                drawContent()
                drawRect(line, size = Size(size.width, 4.dp.toPx()))
            }.padding(horizontal = 16.dp, vertical = 18.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        val capitals = remember(notice) { notice.title.mapText { it.uppercase() } }
        SpanText(
            capitals,
            actions,
            Modifier.fillMaxWidth().semantics {
                heading()
            },
            CardTitle.copy(color = colors.onSurface),
            aloud = notice.title,
        )
        CompositionLocalProvider(LocalBodyText provides text) {
            notice.blocks.forEach { BlockView(it, actions, Modifier.fillMaxWidth()) }
        }
    }
}
