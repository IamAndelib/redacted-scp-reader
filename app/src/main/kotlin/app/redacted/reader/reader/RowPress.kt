package app.redacted.reader.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.redacted.reader.archive.overMargins
import app.redacted.reader.designsystem.Rounding

/** Where a pressed row shows its tint: soft corners, never a hard box. */
private val RowPress = Rounding.Card

/** How far the tint reaches past what the row holds, which stays in line with the rest of the page. */
private val Around = 12.dp

/** A whole row that does something when tapped (an Outline line, a cross-reference). */
internal fun Modifier.rowClick(role: Role? = null, onClick: () -> Unit): Modifier =
    overMargins(Around).clip(RowPress).clickable(role = role, onClick = onClick).padding(horizontal = Around)

/** A whole row that is one of a few choices. */
internal fun Modifier.rowChoice(selected: Boolean, role: Role, onClick: () -> Unit): Modifier =
    overMargins(Around).clip(RowPress).selectable(selected, role = role, onClick = onClick).padding(horizontal = Around)
