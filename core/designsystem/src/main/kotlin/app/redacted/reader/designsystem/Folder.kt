package app.redacted.reader.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.redacted.reader.model.ObjectClass

/** A folder nobody has put a class on, or whose page isn't there yet. */
internal val NoClass = Color(0xFFA9A294)
internal val NoClassBack = lerp(Color(0xFF1C1509), NoClass, 0.52f)

/** How far the paper of a small folder can stick out at the top. */
val PaperOut = 22.dp

/** Paper white, for text on the black button and on a folder's back. */
internal val OnFolderBack = Color(0xFFF6F1E4)

/** For text on [paper]. */
val PaperInk = OnClassColor
val PaperQuiet = Color(0xFF544D41)

/** The sheet in a folder. It gets darker where it goes into it. */
fun Modifier.paper(): Modifier = background(
    Brush.verticalGradient(0f to Color(0xFFDDD6C6), 0.83f to Color(0xFFDDD6C6), 0.93f to Color(0xFFB5AC98)),
    RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
)

/** How high the tab stands above the rest of a large folder. */
val FolderTab = 24.dp

/** The back of a large folder, seen above its front. */
@Composable
fun FolderBack(objectClass: ObjectClass?, modifier: Modifier = Modifier) =
    Back(objectClass, 13.dp, modifier.padding(start = 43.dp).fillMaxWidth().height(60.dp))

/**
 * The front of a large folder: its name, the [title] a numbered file has too, and below them what can be done with it.
 * [label] is written on the tab.
 */
@Composable
fun FolderFront(
    name: String,
    label: String,
    objectClass: ObjectClass?,
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val color by folderColor(objectClass)
    Column(modifier) {
        Row(
            Modifier.drawBehind { drawTab({ color }, slope = 42.dp, radius = 13.dp) }
                .heightIn(min = FolderTab).widthIn(min = 100.dp).padding(start = 13.dp, top = 5.dp, end = 2.dp),
            Arrangement.spacedBy(6.dp),
            Alignment.CenterVertically,
        ) {
            if (objectClass != null) Icon(painterResource(objectClass.symbol), null, Modifier.size(17.dp), OnClassColor)
            Text(
                label.uppercase(),
                color = OnClassColor,
                fontFamily = FactFont,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Column(
            Modifier.fillMaxWidth().drawBehind { drawFront({ color }, 13.dp) }.verticalScroll(rememberScrollState())
                .heightIn(min = 238.dp).padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 14.dp),
            Arrangement.SpaceBetween,
        ) {
            Column {
                Name(name, largest = 76.dp, smallest = 24.dp)
                if (title != null) {
                    Text(
                        title,
                        color = OnClassColor,
                        fontFamily = PlainFont,
                        fontSize = 17.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(12.dp), content = content)
        }
    }
}

/** For the one thing to do with a folder. */
@Composable
fun FolderButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) = Button(
    onClick,
    modifier.fillMaxWidth().heightIn(min = 50.dp),
    shape = RoundedCornerShape(8.dp),
    colors = ButtonDefaults.buttonColors(OnClassColor, OnFolderBack),
    content = content,
)

/**
 * A small folder that stands for a file. It always comes with the file's name, so it says nothing to a screen reader, and
 * only a [number] is written on it. [paper] is how far the paper sticks out; null for a folder nobody has opened, which
 * shows none.
 */
@Composable
fun Folder(number: String?, objectClass: ObjectClass?, modifier: Modifier = Modifier, paper: (() -> Float)? = { 0f }) {
    val color by folderColor(objectClass)
    Box(modifier.size(84.dp, 66.dp).clearAndSetSemantics {}) {
        Back(objectClass, 5.dp, Modifier.padding(start = 12.dp, top = 2.dp).fillMaxWidth().height(40.dp))
        if (paper != null) {
            Spacer(
                Modifier.offset {
                    IntOffset(0, (PaperOut * -paper()).roundToPx())
                }.padding(start = 18.dp, end = 5.dp, top = 5.dp).fillMaxWidth().height(30.dp).background(SmallPaper),
            )
        }
        Spacer(Modifier.size(32.dp, 10.dp).drawBehind { drawTab({ color }, slope = 16.dp, radius = 5.dp) })
        Box(
            Modifier.padding(top = 10.dp).fillMaxWidth().height(56.dp).drawBehind { drawFront({ color }, 5.dp) }
                .padding(start = 9.dp, end = 6.dp, bottom = 6.dp),
            Alignment.BottomStart,
        ) { if (number != null) Name(number, largest = 25.dp, smallest = 12.dp) }
        if (objectClass != null) {
            Icon(painterResource(objectClass.symbol), null, Modifier.padding(start = 7.dp, top = 3.dp).size(11.dp), OnClassColor)
        }
    }
}

internal val SmallPaper = Color(0xFFE9E3D6)

@Composable
internal fun folderColor(objectClass: ObjectClass?) = animateColorAsState(objectClass?.fill ?: NoClass, label = "folder")

@Composable
internal fun Back(objectClass: ObjectClass?, radius: Dp, modifier: Modifier) {
    val color by animateColorAsState(objectClass?.back ?: NoClassBack, label = "back")
    Spacer(modifier.background(Brush.verticalGradient(listOf(color, lerp(Color.Black, color, 0.62f))), RoundedCornerShape(topEnd = radius)))
}

/** As large as fits. In dp, because the largest size needs no help from the phone's text size. */
@Composable
internal fun Name(text: String, largest: Dp, smallest: Dp) = with(LocalDensity.current) {
    val number = text.none { it == ' ' }
    Text(
        text,
        color = OnClassColor,
        autoSize = TextAutoSize.StepBased(smallest.toSp(), largest.toSp(), 1.dp.toSp()),
        fontFamily = TitleFont,
        lineHeight = if (number) 0.9.em else 1.15.em,
        maxLines = if (number) 1 else 3,
        overflow = TextOverflow.Ellipsis,
        softWrap = !number,
    )
}

/** The tab, its slope at the end and a bit of the front, so no line shows between them. */
internal fun DrawScope.drawTab(color: () -> Color, slope: Dp, radius: Dp) = mirrored {
    val (w, h, s, r) = listOf(size.width, size.height, slope.toPx(), radius.toPx())
    val bottom = h + r + 1
    val tab = Path().apply {
        moveTo(0f, bottom)
        lineTo(0f, r)
        quadraticTo(0f, 0f, r, 0f)
        lineTo(w, 0f)
        cubicTo(w + s * 0.4f, 0f, w + s / 3, h, w + s, h)
        lineTo(w + s, bottom)
        close()
    }
    drawPath(tab, color())
}

internal fun DrawScope.drawFront(color: () -> Color, radius: Dp) = mirrored {
    val (w, h, r) = listOf(size.width, size.height, radius.toPx())
    val front = Path().apply {
        moveTo(0f, 0f)
        lineTo(w - r, 0f)
        quadraticTo(w, 0f, w, r)
        lineTo(w, h - r)
        quadraticTo(w, h, w - r, h)
        lineTo(r, h)
        quadraticTo(0f, h, 0f, h - r)
        close()
    }
    drawPath(front, color())
}

private fun DrawScope.mirrored(draw: DrawScope.() -> Unit) =
    if (layoutDirection == LayoutDirection.Rtl) scale(-1f, 1f) { draw() } else draw()
