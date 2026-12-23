package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.HazardYellow
import app.redacted.reader.model.Block
import app.redacted.reader.model.mapText

/** An order set apart from the page, under a yellow line: its title in capitals and its text, all in the middle. */
@Composable
internal fun NoticeCard(notice: Block.Notice, actions: BlockActions, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    val title = TextStyle(
        colors.onSurface,
        15.sp,
        FontWeight.Bold,
        fontFamily = FactFont,
        letterSpacing = 0.8.sp,
        textAlign = TextAlign.Center,
        lineHeight = 21.sp,
    )
    val text = BookText.copy(color = colors.onSurfaceVariant, fontSize = 16.sp, lineHeight = 25.sp, textAlign = TextAlign.Center)
    Column(
        modifier.fillMaxWidth().clip(shape).background(colors.surfaceContainer).border(1.dp, colors.outlineVariant, shape)
            .drawWithContent {
                drawContent()
                drawRect(HazardYellow, size = Size(size.width, 4.dp.toPx()))
            }.padding(horizontal = 16.dp, vertical = 18.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        val capitals = remember(notice) { notice.title.mapText { it.uppercase() } }
        SpanText(capitals, actions, Modifier.fillMaxWidth().semantics { heading() }, title, aloud = notice.title)
        CompositionLocalProvider(LocalBodyText provides text) {
            notice.blocks.forEach { BlockView(it, actions, Modifier.fillMaxWidth()) }
        }
    }
}
