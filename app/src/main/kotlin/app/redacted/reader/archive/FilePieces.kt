package app.redacted.reader.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Folder
import app.redacted.reader.designsystem.OnClassColor
import app.redacted.reader.designsystem.TitledFolder
import app.redacted.reader.designsystem.classFill
import app.redacted.reader.designsystem.classInk
import app.redacted.reader.designsystem.symbol
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.numberText
import app.redacted.reader.reader.title

internal val Corners = RoundedCornerShape(4.dp)

/** How high a number's cell is at the normal text size. */
internal val CellHeight = 46.dp
private val FolderCorners = RoundedCornerShape(8.dp)

/** SCP-002, or the name of a page without a number. */
internal val StackFile.name get() = number?.let { "SCP-${numberText(it)}" } ?: title

/** What a screen reader says: the parts that are known, in the order they are looked for. */
@Composable
internal fun said(file: StackFile): String {
    if (!file.written) return "${file.name}, ${stringResource(R.string.unassigned)}"
    return listOfNotNull(
        file.name,
        file.title.takeIf { it.isNotEmpty() && file.number != null },
        file.objectClass?.let { stringResource(it.title) },
        file.site,
        if (file.opened) stringResource(R.string.file_opened) else null,
    ).joinToString()
}

/** Opens a file, whose folder comes out of the place [from] where it was tapped, if that was a place on the screen. */
typealias OpenFile = (slug: String, from: Rect?) -> Unit

/** Tapped, the file opens. An unassigned number has nothing to open. */
@Composable
private fun Modifier.opens(file: StackFile, onOpen: OpenFile, more: List<String> = emptyList()): Modifier {
    val words = (listOf(said(file)) + more).joinToString()
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return onPlaced { place[0] = it }
        .then(
            if (file.written) {
                Modifier.clickable(role = Role.Button) { onOpen(file.slug, place[0]?.takeIf { it.isAttached }?.boundsInRoot()) }
            } else {
                Modifier
            },
        )
        .clearAndSetSemantics { contentDescription = words }
}

/** How much larger folders get for readers with large text. Beyond this too few would fit. */
@Composable
internal fun folderScale(): Float = LocalDensity.current.fontScale.coerceIn(1f, 1.4f)

/** A file as a folder: with its [titled] name on it, or only its number. The paper shows once it has been opened. */
@Composable
internal fun StackFolder(file: StackFile, titled: Boolean, onOpen: OpenFile) {
    val density = LocalDensity.current.density * folderScale()
    CompositionLocalProvider(LocalDensity provides Density(density, 1f)) {
        Box(Modifier.clip(FolderCorners).opens(file, onOpen)) {
            val number = file.number?.let(::numberText)
            when {
                !file.written -> Slot(number.orEmpty(), Modifier.size(84.dp, 66.dp))
                titled -> TitledFolder(number, file.title, file.objectClass, file.objectClass?.let { stringResource(it.title) })
                else -> Folder(number, file.objectClass, paper = if (file.opened) NoLift else null)
            }
        }
    }
}

private val NoLift = { 0f }

/** A file as a number in a table: filled once it has been opened, outlined in its class color before. */
@Composable
internal fun NumberCell(file: StackFile, onOpen: OpenFile) = Box(Modifier.clip(Corners).opens(file, onOpen)) {
    val shape = Modifier.fillMaxWidth().height(CellHeight * folderScale())
    val number = file.number?.let(::numberText) ?: file.title
    if (!file.written) {
        Slot(number, shape)
    } else {
        Box(shape.marked(file), Alignment.Center) {
            CellText(number, if (file.opened) OnClassColor else MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** A number that gets smaller when its cell is too narrow for large text. */
@Composable
internal fun CellText(text: String, color: Color) = Text(
    text,
    color = color,
    fontFamily = FactFont,
    fontWeight = FontWeight.SemiBold,
    lineHeight = 1.2.em,
    maxLines = 1,
    autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = 13.sp),
)

/**
 * A file as a line: a square in its class color, its number and title, and what is known of its class. The log puts the
 * [time] it was opened before it, empty when nobody knows, and how far it was read behind its class.
 */
@Composable
internal fun FileRow(file: StackFile, onOpen: OpenFile, isLast: Boolean = false, time: String? = null, progress: String? = null) = Column {
    Row(
        Modifier.overMargins().opens(
            file,
            onOpen,
            listOfNotNull(
                progress,
                time?.ifEmpty {
                    null
                },
            ),
        ).fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = Side),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        if (time != null) Detail(time, Modifier.width(TimeWidth * LocalDensity.current.fontScale))
        if (file.written) Marker(file) else Slot("", Modifier.size(MarkerSize))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            val quiet = MaterialTheme.colorScheme.onSurfaceVariant
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(file.name) }
                    if (file.number != null && file.title.isNotEmpty()) append(" ${file.title}")
                },
                color = if (file.written) MaterialTheme.colorScheme.onSurface else quiet,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val facts = listOfNotNull(file.site ?: stringResource(state(file)), progress).joinToString(" · ")
            Text(facts, color = quiet, fontFamily = FactFont, fontSize = 12.sp, lineHeight = 18.sp)
        }
    }
    if (!isLast) HorizontalDivider()
}

/** A class the app doesn't know is only certain to be missing once the page has been read. */
private fun state(file: StackFile): Int = when {
    !file.written -> R.string.unassigned
    file.objectClass != null -> file.objectClass.title
    file.opened -> R.string.unclassed
    else -> R.string.sealed
}

private val MarkerSize = 42.dp

/** Room for "22:31"; a time with AM or PM takes two lines. */
private val TimeWidth = 40.dp

@Composable
private fun Marker(file: StackFile) = Box(Modifier.size(MarkerSize).marked(file), Alignment.Center) {
    val objectClass: ObjectClass = file.objectClass ?: return@Box
    Icon(painterResource(objectClass.symbol), null, Modifier.size(22.dp), if (file.opened) OnClassColor else classInk(objectClass))
}

/** Full once a file has been opened, an outline while it waits. */
@Composable
private fun Modifier.marked(file: StackFile): Modifier =
    if (file.opened) background(classFill(file.objectClass), Corners) else border(2.dp, classInk(file.objectClass), Corners)

/** Where a file could be, and none is. */
@Composable
internal fun Slot(number: String, modifier: Modifier) {
    val line = MaterialTheme.colorScheme.outline
    Box(
        modifier.drawBehind {
            val dash: Dp = 4.dp
            val stroke = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), dash.toPx())))
            drawRoundRect(line, cornerRadius = CornerRadius(4.dp.toPx()), style = stroke)
        },
        Alignment.Center,
    ) { if (number.isNotEmpty()) CellText(number, MaterialTheme.colorScheme.onSurfaceVariant) }
}
