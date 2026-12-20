package app.redacted.reader.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.redacted.reader.model.ObjectClass

/** A small label with the object class. The name is always written out, so the color is never the only clue. */
@Composable
fun ObjectClassBadge(objectClass: ObjectClass, modifier: Modifier = Modifier) {
    Text(
        text = objectClass.name,
        modifier = modifier
            .background(objectClass.fill, CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        color = OnClassColor,
        fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.labelSmall,
    )
}

@Preview
@Composable
private fun ObjectClassBadgePreview() = RedactedTheme {
    Row { ObjectClass.entries.take(4).forEach { ObjectClassBadge(it) } }
}
