package app.redacted.reader.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.redacted.reader.model.ObjectClass

/**
 * A folder with room for the [title] of its file, and the name of its class on the tab when it fits there. Like [Folder] it
 * says nothing to a screen reader. Its letters are in dp: whoever draws it for large text enlarges all of it.
 */
@Composable
fun TitledFolder(number: String?, title: String, objectClass: ObjectClass?, className: String?, modifier: Modifier = Modifier) {
    val color by folderColor(objectClass)
    val dp = LocalDensity.current
    Box(modifier.size(104.dp, 92.dp).clearAndSetSemantics {}) {
        Back(objectClass, 10.dp, Modifier.padding(start = 40.dp, top = 3.dp).fillMaxWidth().height(40.dp))
        Spacer(Modifier.padding(start = 46.dp, end = 9.dp, top = 7.dp).fillMaxWidth().height(30.dp).background(SmallPaper))
        Column(
            Modifier.padding(top = 14.dp).fillMaxWidth().height(78.dp).drawBehind { drawFront({ color }, 10.dp) }
                .padding(start = 11.dp, end = 8.dp, bottom = 8.dp),
            Arrangement.spacedBy(3.dp, Alignment.Bottom),
        ) {
            if (number != null) Name(number, largest = 22.dp, smallest = 12.dp)
            Text(
                title,
                color = OnClassColor,
                fontFamily = PlainFont,
                fontWeight = FontWeight.Medium,
                fontSize = with(dp) { 11.dp.toSp() },
                lineHeight = with(dp) { 14.dp.toSp() },
                // Without a number the name has its room too.
                maxLines = if (number != null) 1 else 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // After the front, because the words on the tab reach a little below it.
        Row(
            Modifier.drawBehind { drawTab({ color }, slope = 18.dp, radius = 10.dp) }.height(14.dp).widthIn(min = 46.dp)
                .wrapContentHeight(Alignment.Top, unbounded = true).padding(start = 10.dp, top = 4.dp),
            Arrangement.spacedBy(5.dp),
            Alignment.CenterVertically,
        ) {
            if (objectClass != null) Icon(painterResource(objectClass.symbol), null, Modifier.size(13.dp), OnClassColor)
            if (className != null && className.length <= MOST_ON_TAB) {
                Text(
                    className.uppercase(),
                    color = OnClassColor,
                    fontFamily = FactFont,
                    fontSize = with(dp) { 10.5.dp.toSp() },
                    lineHeight = with(dp) { 13.dp.toSp() },
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** The longest class name that fits on the tab of a [TitledFolder]. */
private const val MOST_ON_TAB = 7
