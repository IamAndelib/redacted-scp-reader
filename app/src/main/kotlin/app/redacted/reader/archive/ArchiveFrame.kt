package app.redacted.reader.archive

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.query.QueryBar

/** What can be done on the archive's screens. */
class ArchiveActions(
    val onView: (ArchiveView) -> Unit = {},
    val onSeries: (series: Int) -> Unit = {},
    val onOpen: OpenFile = { _, _ -> },
    val onQuery: () -> Unit = {},
    val onBack: () -> Unit = {},
)

/**
 * What the archive's screens share: the title and the choice of view stay on top, with [pinned] and a line under them if
 * there is any, the query stays at the bottom, and the files slide between. Another [part] or view starts at its top.
 */
@Composable
internal fun ArchiveFrame(
    title: String,
    view: ArchiveView,
    actions: ArchiveActions,
    back: (() -> Unit)? = null,
    part: Int? = null,
    pinned: (@Composable ColumnScope.() -> Unit)? = null,
    files: LazyGridScope.() -> Unit,
) = Surface(Modifier.fillMaxSize()) {
    // Back from a part, the whole is where it was.
    val whole = key(view) { rememberLazyGridState() }
    Column(Modifier.safeDrawingPadding()) {
        Column(Modifier.padding(start = Side, end = Side, top = 18.dp, bottom = 6.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                if (back != null) {
                    IconButton(back, Modifier.offset(x = (-14).dp).size(48.dp)) {
                        Glyph(Glyphs.BACK, stringResource(R.string.back))
                    }
                }
                ScreenTitle(title, Modifier.weight(1f).offset(x = if (back != null) (-20).dp else 0.dp))
                ViewSwitch(view, actions.onView)
            }
            pinned?.invoke(this)
        }
        if (pinned != null) HorizontalDivider(Modifier.padding(top = 10.dp))
        Box(Modifier.weight(1f)) {
            LazyVerticalGrid(
                GridCells.Adaptive(if (view == ArchiveView.FOLDERS) 92.dp * folderScale() else 56.dp),
                Modifier.fillMaxSize(),
                if (part == null) whole else key(part, view) { rememberLazyGridState() },
                PaddingValues(start = Side, end = Side, top = 6.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(if (view == ArchiveView.LIST) 0.dp else 7.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                content = files,
            )
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to MaterialTheme.colorScheme.surface))
                    .padding(start = Side, end = Side, top = 24.dp, bottom = 12.dp),
            ) { QueryBar(actions.onQuery) }
        }
    }
}

@Composable
private fun ScreenTitle(text: String, modifier: Modifier) = Text(
    text,
    modifier.semantics { heading() },
    fontWeight = FontWeight.Bold,
    maxLines = 1,
    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 25.sp),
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
