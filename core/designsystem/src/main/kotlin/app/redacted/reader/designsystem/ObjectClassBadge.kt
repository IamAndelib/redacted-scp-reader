package app.redacted.reader.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.redacted.reader.model.ObjectClass

/** A small label with the object class. The name is always written out, so the color is never the only clue. */
@Composable
fun ObjectClassBadge(objectClass: ObjectClass, modifier: Modifier = Modifier) {
    Row(
        modifier.background(objectClass.fill, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
        Arrangement.spacedBy(5.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(objectClass.symbol), contentDescription = null, Modifier.size(15.dp), OnClassColor)
        Text(objectClass.name, color = OnClassColor, style = MaterialTheme.typography.labelMedium, fontFamily = FactFont)
    }
}

@Preview
@Composable
private fun ObjectClassBadgePreview() = RedactedTheme {
    Row { ObjectClass.entries.take(4).forEach { ObjectClassBadge(it) } }
}
