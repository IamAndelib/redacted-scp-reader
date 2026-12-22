package app.redacted.reader.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.dp
import app.redacted.reader.model.ObjectClass

private val Strip = 8.dp
private val Slope = 68.dp

/**
 * The top of the page: the edge of the folder it came from. [tab] lies on the class color, [end] on the folder's back. [slim], it
 * is no higher than a finger needs.
 */
@Composable
fun FolderEdge(
    objectClass: ObjectClass?,
    modifier: Modifier = Modifier,
    slim: Boolean = false,
    end: @Composable RowScope.() -> Unit = {},
    tab: @Composable RowScope.() -> Unit,
) {
    val color by folderColor(objectClass)
    val back by animateColorAsState(objectClass?.back ?: NoClassBack, label = "back")
    Box(modifier.fillMaxWidth().heightIn(min = if (slim) 48.dp else 58.dp).height(IntrinsicSize.Min).clipToBounds().background(back)) {
        Spacer(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(Strip).background(color))
        Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            CompositionLocalProvider(LocalContentColor provides OnClassColor) {
                Box(Modifier.weight(1f).padding(end = Slope)) {
                    Row(
                        Modifier.fillMaxHeight().drawBehind {
                            // The tab ends on the strip, which has its color: the words stand in the middle of both.
                            inset(0f, 0f, 0f, Strip.toPx()) { drawTab({ color }, slope = Slope, radius = 0.dp) }
                        }.widthIn(min = 158.dp),
                        Arrangement.spacedBy(6.dp),
                        Alignment.CenterVertically,
                        tab,
                    )
                }
            }
            CompositionLocalProvider(LocalContentColor provides OnFolderBack) {
                // A slim bar has no room to spare above the strip: a button's touch area covers it too.
                Row(Modifier.padding(bottom = if (slim) 0.dp else Strip), verticalAlignment = Alignment.CenterVertically, content = end)
            }
        }
    }
}
