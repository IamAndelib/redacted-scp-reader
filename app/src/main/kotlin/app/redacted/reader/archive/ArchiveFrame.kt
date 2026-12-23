package app.redacted.reader.archive

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.liesLow
import app.redacted.reader.query.QueryBar

/** What can be done on the archive's screens. */
class ArchiveActions(
    val onView: (ArchiveView) -> Unit = {},
    val onSeries: (series: Int) -> Unit = {},
    val onOpen: OpenFile = { _, _ -> },
    val onQuery: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onLast: () -> Unit = {},
    val onClear: () -> Unit = {},
    val onJokes: () -> Unit = {},
)

/**
 * What the archive's screens share: the title and the choice of view stay on top, with [pinned] and a line under them if
 * there is any, the query stays at the bottom, and the files slide between. On a low screen the query moves up beside the
 * title. Another [part] or view starts at its top. A screen without a [view] has only lines, and no choice.
 */
@Composable
internal fun ArchiveFrame(
    title: String,
    view: ArchiveView?,
    actions: ArchiveActions,
    back: (() -> Unit)? = null,
    part: Int? = null,
    /** How wide a folder of this screen is. */
    folder: Dp = 92.dp,
    pinned: (@Composable ColumnScope.() -> Unit)? = null,
    files: LazyGridScope.(room: Room) -> Unit,
) = Surface(Modifier.fillMaxSize()) {
    // Back from a part, the whole is where it was.
    val whole = key(view) { rememberLazyGridState() }
    val low = liesLow()
    Column(Modifier.safeDrawingPadding()) {
        Column(Modifier.padding(start = Side, end = Side, top = if (low) 6.dp else 18.dp, bottom = 6.dp)) {
            Head(title, view, actions, back, low)
            pinned?.invoke(this)
        }
        if (pinned != null) HorizontalDivider(Modifier.padding(top = if (low) 4.dp else 10.dp))
        BoxWithConstraints(Modifier.weight(1f)) {
            val lines = view == null || view == ArchiveView.LIST
            val gap = if (lines) 24.dp else Gap
            val columns = columnsIn(maxWidth - Side * 2, gap, view, low, folder, folderScale())
            LazyVerticalGrid(
                GridCells.Fixed(columns),
                Modifier.fillMaxSize(),
                if (part == null) whole else key(part, view) { rememberLazyGridState() },
                PaddingValues(start = Side, end = Side, top = 6.dp, bottom = if (low) 16.dp else 100.dp),
                verticalArrangement = Arrangement.spacedBy(if (lines) 0.dp else Gap),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) { files(Room(columns, low)) }
            if (!low) {
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to MaterialTheme.colorScheme.surface))
                        .padding(start = Side, end = Side, top = 24.dp, bottom = 12.dp),
                ) { QueryBar(actions.onQuery) }
            }
        }
    }
}

private val Gap = 7.dp

/** Numbers stand closer on a low screen, which has width to spare; lines need half a tablet's width. */
private fun columnsIn(width: Dp, gap: Dp, view: ArchiveView?, low: Boolean, folder: Dp, scale: Float): Int {
    val least = when (view) {
        ArchiveView.FOLDERS -> folder * scale
        ArchiveView.TABLE -> if (low) 44.dp * scale else 56.dp
        ArchiveView.LIST, null -> 270.dp * scale
    }
    return ((width + gap) / (least + gap)).toInt().coerceAtLeast(1)
}

@Composable
private fun Head(title: String, view: ArchiveView?, actions: ArchiveActions, back: (() -> Unit)?, low: Boolean) =
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        if (back != null) {
            IconButton(back, Modifier.offset(x = (-14).dp).size(48.dp)) { Glyph(Glyphs.BACK, stringResource(R.string.back)) }
        }
        val place = Modifier.offset(x = if (back != null) (-20).dp else 0.dp)
        ScreenTitle(title, if (low) place.widthIn(max = 240.dp).padding(end = 10.dp) else place.weight(1f), if (low) 21.sp else 25.sp)
        if (low) QueryBar(actions.onQuery, Modifier.weight(1f))
        if (view != null) ViewSwitch(view, actions.onView)
    }

/** The name at the top of a screen, up to [largest] and smaller where it wouldn't fit. */
@Composable
internal fun ScreenTitle(text: String, modifier: Modifier, largest: TextUnit) = Text(
    text,
    modifier.semantics { heading() },
    fontWeight = FontWeight.Bold,
    maxLines = 1,
    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = largest),
)

/** Something as wide as the screen between smaller things. */
internal fun LazyGridScope.wide(key: Any, content: @Composable LazyGridItemScope.() -> Unit) =
    item(key, span = { GridItemSpan(maxLineSpan) }, content = content)

@get:StringRes
private val ArchiveView.label
    get() = when (this) {
        ArchiveView.FOLDERS -> R.string.view_folders
        ArchiveView.TABLE -> R.string.view_table
        ArchiveView.LIST -> R.string.view_list
    }

@get:DrawableRes
private val ArchiveView.icon
    get() = when (this) {
        ArchiveView.FOLDERS -> R.drawable.view_folders
        ArchiveView.TABLE -> R.drawable.view_table
        ArchiveView.LIST -> R.drawable.view_list
    }

@Composable
private fun ViewSwitch(view: ArchiveView, onView: (ArchiveView) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    Row(Modifier.clip(shape).border(1.dp, colors.outline, shape).selectableGroup()) {
        ArchiveView.entries.forEach {
            val chosen = it == view
            if (it.ordinal > 0) VerticalDivider(Modifier.height(44.dp), color = colors.outline)
            Box(
                Modifier.background(if (chosen) colors.primary else Color.Transparent)
                    .selectable(chosen, role = Role.RadioButton) { onView(it) }.size(44.dp),
                Alignment.Center,
            ) {
                Icon(
                    painterResource(it.icon),
                    stringResource(it.label),
                    Modifier.size(20.dp),
                    if (chosen) colors.onPrimary else colors.onSurface,
                )
            }
        }
    }
}
