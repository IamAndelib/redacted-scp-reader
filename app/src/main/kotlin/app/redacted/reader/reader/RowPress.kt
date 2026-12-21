package app.redacted.reader.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Where a pressed row shows its tint: soft corners, never a hard box. */
private val RowPress = RoundedCornerShape(8.dp)

/** A whole row that does something when tapped (an Outline line, a cross-reference). */
internal fun Modifier.rowClick(role: Role? = null, onClick: () -> Unit): Modifier = clip(RowPress).clickable(role = role, onClick = onClick)

/** A whole row that is one of a few choices. */
internal fun Modifier.rowChoice(selected: Boolean, role: Role, onClick: () -> Unit): Modifier =
    clip(RowPress).selectable(selected, role = role, onClick = onClick)
