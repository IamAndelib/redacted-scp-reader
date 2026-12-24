package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.model.Block

private val Corner = Rounding.Card
private val CodeText = TextStyle(fontFamily = FactFont, fontSize = TextSize.PLAIN, lineHeight = 22.sp)

/** Code as it was typed, its lines kept; a line longer than the page wraps, so all of it is in view. */
@Composable
internal fun CodeView(code: Block.Code, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().background(cardGround(), Corner)) {
        Text(
            code.text,
            Modifier.padding(12.dp).spokenAs(code.text),
            style = LocalPageStyle.current.letters(LocalTextStyle.current.merge(CodeText)),
        )
    }
}
