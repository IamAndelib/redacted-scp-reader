package app.redacted.reader.query

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.afterTouch
import app.redacted.reader.archive.FileRow
import app.redacted.reader.archive.OpenFile
import app.redacted.reader.archive.ShelfHeading
import app.redacted.reader.archive.Side
import app.redacted.reader.archive.StackFile
import app.redacted.reader.archive.isInLastRow
import app.redacted.reader.archive.overMargins
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.liesLow
import app.redacted.reader.reader.TextAction

/** What the query screen shows for the words in the field. */
data class QueryState(
    /** The file with the typed number. */
    val exact: StackFile? = null,
    val files: List<StackFile> = emptyList(),
    /** The words searched for, when some were corrected. */
    val readAs: String? = null,
    /** The queries that led to a file, newest first. Null until they have been read. */
    val last: List<String>? = emptyList(),
    /** False until the first of the wiki's lists has come: only numbers can be found then. */
    val hasTitles: Boolean = true,
    /** The words this was found for: the answer comes a moment after the last letter. */
    val asked: String = "",
) {
    /** What Go opens. A number typed in full is asked for even if it is unassigned: the list can be older than the file. */
    val first: StackFile? get() = exact ?: files.firstOrNull { it.written }
}

class QueryActions(
    val onOpen: OpenFile = { _, _ -> },
    val onForget: (query: String) -> Unit = {},
    val onForgetAll: () -> Unit = {},
    val onBack: () -> Unit = {},
)

/** The last queries, or what is found for the words in the [field], over the field itself at the bottom. */
@Composable
internal fun QueryPage(state: QueryState, field: TextFieldState, actions: QueryActions) = Surface(Modifier.fillMaxSize()) {
    val typed = field.text.toString()
    // Go can come before the answer: the file opens once it is the one for the words in the field.
    var going by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(going, state) {
        if (going == null || state.asked != typed) return@LaunchedEffect
        if (going == typed) state.first?.let { actions.onOpen(it.slug, null) }
        going = null
    }
    // Only when the screen opens: after a file or a turn of the phone, the keyboard would hide what was found.
    var started by rememberSaveable { mutableStateOf(false) }
    val starts = { !started.also { started = true } }
    val low = liesLow()
    val columns = if (low) 2 else 1
    Column(Modifier.safeDrawingPadding()) {
        // Read from the field: a keyboard can send the last letter and Go together.
        val go = { going = field.text.toString() }
        // Above a low screen's keyboard there is little room: the field goes to the top, and two files beside each other.
        if (low) QueryField(field, actions.onBack, Modifier.padding(top = 8.dp), starts, go)
        LazyVerticalGrid(
            GridCells.Fixed(columns),
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = Side, end = Side, top = if (low) 0.dp else 18.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            if (typed.isBlank()) state.last?.let { lastQueries(it, field, actions) } else found(state, typed, columns, actions.onOpen)
        }
        if (!low) QueryField(field, actions.onBack, Modifier.padding(bottom = 12.dp), starts, go)
    }
}

private fun LazyGridScope.lastQueries(queries: List<String>, field: TextFieldState, actions: QueryActions) {
    if (queries.isEmpty()) {
        wide { Stamp(stringResource(R.string.no_queries)) }
        return
    }
    wide {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ShelfHeading(stringResource(R.string.last_queries)) }
            TextAction(stringResource(R.string.clear_all), afterTouch(actions.onForgetAll))
        }
    }
    items(queries, key = { it }) { query -> LastQuery(query, { field.setTextAndPlaceCursorAtEnd(query) }, { actions.onForget(query) }) }
}

@Composable
private fun LastQuery(query: String, onAgain: () -> Unit, onForget: () -> Unit) = Column {
    // The whole row answers a touch, also around the cross.
    Row(
        Modifier.overMargins().fillMaxWidth().clickable(role = Role.Button, onClick = afterTouch(onAgain))
            .heightIn(min = 54.dp).padding(horizontal = Side),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.asked_before), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(query, Modifier.weight(1f), fontSize = TextSize.NAME, lineHeight = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        IconButton(afterTouch(onForget)) {
            Glyph(Glyphs.CLOSE, stringResource(R.string.clear_query, query), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    HorizontalDivider()
}

private fun LazyGridScope.found(state: QueryState, typed: String, columns: Int, onOpen: OpenFile) {
    val exact = state.exact
    when {
        exact != null -> {
            wide { Stamp(stringResource(R.string.query_exact)) }
            wide { FileRow(exact, onOpen, isLast = state.files.isEmpty()) }
            if (state.files.isNotEmpty()) {
                wide { Stamp(stringResource(R.string.query_begins, state.asked.filter(Char::isDigit))) }
            }
        }

        // The answer to these words is still on its way.
        state.asked != typed && state.files.isEmpty() -> Unit

        !state.hasTitles -> wide { Stamp(stringResource(R.string.no_titles)) }

        state.files.isEmpty() -> wide { Stamp(stringResource(R.string.stamp_not_found)) }

        state.readAs != null -> wide { Stamp(stringResource(R.string.query_read_as, state.readAs.uppercase())) }
    }
    itemsIndexed(state.files, { _, file -> file.slug }) { index, file ->
        FileRow(file, onOpen, isLast = isInLastRow(index, state.files.size, columns))
    }
}

/** As wide as the screen between the files. */
private fun LazyGridScope.wide(content: @Composable LazyGridItemScope.() -> Unit) =
    item(span = { GridItemSpan(maxLineSpan) }, content = content)

/** What the archive has to say about a query. A screen reader says it as it changes. */
@Composable
private fun Stamp(text: String) = Text(
    text,
    Modifier.padding(top = 14.dp, bottom = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontFamily = FactFont,
    fontSize = TextSize.FINE,
    lineHeight = 16.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 1.sp,
)

/** The normal keyboard, because titles are words and some numbers have letters, such as 1730-J. */
@Composable
private fun QueryField(field: TextFieldState, onBack: () -> Unit, modifier: Modifier, starts: () -> Boolean, onGo: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (starts()) focus.requestFocus() }
    val hint = stringResource(R.string.query_hint)
    val style = LocalTextStyle.current.copy(color = colors.onSurface, fontSize = TextSize.NAME, lineHeight = 22.sp)
    BasicTextField(
        field,
        modifier.padding(horizontal = Side).fillMaxWidth().focusRequester(focus),
        textStyle = style,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go),
        onKeyboardAction = { onGo() },
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(colors.primary),
        decorator = { words ->
            Row(
                Modifier.background(colors.surfaceContainer, QueryShape).border(1.dp, colors.primary, QueryShape).heightIn(min = 50.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onBack) { Glyph(Glyphs.BACK, stringResource(R.string.back)) }
                Box(Modifier.weight(1f).padding(end = 15.dp)) {
                    if (field.text.isEmpty()) Text(hint, color = colors.onSurfaceVariant, style = style)
                    words()
                }
            }
        },
    )
}
