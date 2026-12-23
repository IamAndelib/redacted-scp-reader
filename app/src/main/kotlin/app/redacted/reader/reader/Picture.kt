package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.ViewerGround
import app.redacted.reader.designsystem.ViewerInk
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.PictureAddress
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.Span
import app.redacted.reader.model.pictureAddress
import app.redacted.reader.model.plainText
import app.redacted.reader.model.siteOf
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.SizeResolver
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt
import coil3.size.Size as CoilSize

/** Loads the pictures of articles. Null in previews and tests that need none. */
val LocalPictures = staticCompositionLocalOf<ImageLoader?> { null }

private val Frame = RoundedCornerShape(4.dp)

/** Room for a picture whose proportions nobody knows yet. Very long or wide ones are shown whole, inside these limits. */
private const val UNKNOWN = 1.5f
private val Proportions = 0.4f..5f

/** Where pictures are lines with their description until tapped, as in a plain clipping. */
internal val LocalPictureLines = staticCompositionLocalOf { false }

/** A picture with its caption and who made it. One that lies elsewhere than on the wiki waits for the reader's word. */
@Composable
internal fun Picture(picture: Block.Image, actions: BlockActions, modifier: Modifier) {
    var shown by rememberSaveable { mutableStateOf(false) }
    if (LocalPictureLines.current && !shown) return PictureLine(picture, modifier) { shown = true }
    val address = remember(picture.src) { pictureAddress(picture.src) }
    var wanted by rememberSaveable { mutableStateOf(false) }
    PictureFrame(picture.caption, listOf(picture.credit), actions, modifier) {
        when {
            address == null -> CannotShow(onRetry = null)
            address.onWiki || actions.showOthers || wanted -> Obscured(picture.obscured) { Loaded(picture, address, actions) }
            else -> Elsewhere(address.host, { wanted = true }, actions.onShowOthers)
        }
    }
}

/** What is round every picture of the page: a thin line, and under it the [caption] and who made it, each of the [credits] once. */
@Composable
internal fun PictureFrame(
    caption: List<Span>,
    credits: List<PictureCredit?>,
    actions: BlockActions,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().testTag(
            "picture-frame",
        ).clip(Frame).background(colors.surfaceContainer).border(1.dp, colors.outlineVariant, Frame),
    ) {
        content()
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(4.dp)) {
            if (caption.isNotEmpty()) SpanText(caption, actions, style = MaterialTheme.typography.bodyMedium)
            credits.distinct().forEach { CreditLine(it, colors.onSurfaceVariant) }
        }
    }
}

@Composable
private fun Loaded(picture: Block.Image, address: PictureAddress, actions: BlockActions) {
    val loader = LocalPictures.current ?: return CannotShow(onRetry = null)
    var proportions by rememberSaveable { mutableFloatStateOf(UNKNOWN) }
    var tries by remember { mutableIntStateOf(0) }
    var failed by remember(tries) { mutableStateOf(false) }
    var loading by remember(tries) { mutableStateOf(true) }
    var alone by rememberSaveable { mutableStateOf(false) }
    // The picture's own width, in CSS pixels, when it is narrower than the room asked for it; 0 while unknown.
    var natural by rememberSaveable { mutableIntStateOf(0) }
    val density = LocalDensity.current.density
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val room = proportions.coerceIn(Proportions)
    val context = LocalContext.current
    val width = remember { FullWidth() }
    val request = remember(context, address) {
        ImageRequest.Builder(context).data(address.url).size(width).precision(Precision.INEXACT).build()
    }
    val scope = rememberCoroutineScope()
    var trying by remember { mutableStateOf<Job?>(null) }
    if (failed) {
        val retry = {
            if (trying?.isActive != true) {
                // The stamp stays while this can fail at once, as without a connection; then the picture has its room again.
                trying = scope.launch { if (withTimeoutOrNull(QUIET_MS) { loader.execute(request) } !is ErrorResult) tries++ }
            }
        }
        // As high as the picture would be, so the text below stays where it is.
        return CannotShow(retry, Modifier.atLeast(room))
    }
    val description = picture.altText ?: stringResource(R.string.picture)
    // As wide as the wiki shows it, and never stretched past its own pixels: one CSS pixel is one dp, as in a browser.
    val widest = listOfNotNull(picture.width, natural.takeIf { it > 0 }).minOrNull()
    var frame by remember { mutableIntStateOf(0) }
    // A picture as wide as its frame fills it edge to edge; a smaller one sits on an even mat.
    val mat = isSmall(widest, frame, density)
    Box(
        Modifier.fillMaxWidth().onSizeChanged {
            frame = it.width
        }.then(if (mat) Modifier.padding(MAT) else Modifier),
        Alignment.TopCenter,
    ) {
        Box(
            Modifier.then(
                if (widest !=
                    null
                ) {
                    Modifier.widthIn(max = widest.dp)
                } else {
                    Modifier
                },
            ).onSizeChanged { width.pixels.value = it.width }.onPlaced { place[0] = it }.fillMaxWidth().aspectRatio(room),
            Alignment.Center,
        ) {
            key(tries) {
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    imageLoader = loader,
                    modifier = Modifier.fillMaxSize().then(
                        if (loading) {
                            Modifier
                        } else {
                            Modifier.semantics { contentDescription = description }
                                .clickable(onClickLabel = stringResource(R.string.enlarge), role = Role.Image) { alone = true }
                        },
                    ),
                    onState = { state ->
                        when (state) {
                            is AsyncImagePainter.State.Success -> {
                                loading = false
                                // A picture decoded narrower than asked is shown whole: it is at its own size.
                                val pixels = state.result.image.width
                                // Once known, its room is that wide: where a dp is one pixel it then fills it exactly.
                                val own = if (pixels in 1 until width.pixels.value || natural in 1..pixels) pixels else 0
                                val actual = state.painter.intrinsicSize.proportions()
                                place[0]?.let { now ->
                                    val shown = if (own > 0) minOf(now.size.width.toFloat(), own * density) else now.size.width.toFloat()
                                    val high = shown / (actual ?: proportions).coerceIn(Proportions)
                                    // A mat that comes or goes moves the text below as well.
                                    val matNow = isSmall(listOfNotNull(picture.width, own.takeIf { it > 0 }).minOrNull(), frame, density)
                                    val matMore = (if (matNow) 2 else 0) - (if (mat) 2 else 0)
                                    val more = high - now.size.height + matMore * MAT.value * density
                                    if (abs(more) > 0.5f) actions.onResize(now, more)
                                }
                                natural = own
                                actual?.let { proportions = it }
                            }

                            is AsyncImagePainter.State.Error -> failed = true

                            else -> Unit
                        }
                    },
                )
            }
            if (loading) Declassifying(Modifier.matchParentSize())
            // Says the picture opens larger; the tap is the picture's own.
            if (!loading) {
                Glyph(
                    Glyphs.EXPAND,
                    null,
                    Modifier.align(Alignment.BottomEnd).testTag("expand").padding(2.dp),
                    size = 22.dp,
                    color = ViewerInk,
                    shadow = Shadow(ViewerGround, blurRadius = 6f),
                )
            }
        }
    }
    if (alone) Enlarged(picture, actions, loader) { alone = false }
}

/** The [picture] full screen, among the others of the file. */
@Composable
internal fun Enlarged(picture: Block.Image, actions: BlockActions, loader: ImageLoader, onClose: () -> Unit) {
    val exhibits = LocalExhibits.current
    val shown = remember(exhibits, picture, actions.showOthers) { viewable(exhibits, picture, actions.showOthers) }
    val onLink = { target: LinkTarget ->
        // The card about a page of the wiki comes up on the page, behind this picture.
        if (target is LinkTarget.File) onClose()
        actions.onLink(target)
    }
    PictureScreen(shown, shown.pictures.indexOfFirst { it === picture }.coerceAtLeast(0), loader, onLink, onClose)
}

/** A picture as one line, "Picture: what it shows", that shows the picture in its place when tapped. */
@Composable
private fun PictureLine(picture: Block.Image, modifier: Modifier, onShow: () -> Unit) {
    val about = picture.caption.plainText().trim().ifEmpty { picture.altText ?: picture.src.substringAfterLast('/') }
    TextAction(stringResource(R.string.picture_line, about), onShow, modifier, glyph = Glyphs.PICTURE, inLine = true)
}

/** The even mat round a picture smaller than its frame. */
private val MAT = 12.dp

/** Whether a picture at most [widest] CSS pixels wide is narrower than a frame [frame] pixels wide. */
private fun isSmall(widest: Int?, frame: Int, density: Float) = widest != null && frame > 0 && widest * density < frame

/**
 * The file's exhibits the viewer may show, with [opened] among them: pictures from other servers only when the reader
 * lets them load, as on the page, and never one that the page obscures and nobody asked for.
 */
internal fun viewable(exhibits: Exhibits?, opened: Block.Image, showOthers: Boolean): Exhibits {
    val allowed = exhibits?.pictures.orEmpty().filter {
        it === opened ||
            (!it.obscured && pictureAddress(it.src)?.let { address -> address.onWiki || showOthers } == true)
    }
    return if (allowed.any { it === opened }) Exhibits(exhibits?.file, allowed) else Exhibits(exhibits?.file, listOf(opened))
}

/** Asks for a picture in full width: its proportions, and so its height, are known only once it is there. */
private class FullWidth : SizeResolver {
    val pixels = MutableStateFlow(0)

    override suspend fun size() = pixels.first { it > 0 }.let { CoilSize(it, (it / Proportions.start).toInt()) }
}

private fun Modifier.atLeast(proportions: Float) = layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minHeight = (constraints.maxWidth / proportions).roundToInt()))
    layout(content.width, content.height) { content.place(0, 0) }
}

internal fun Size.proportions(): Float? = if (isSpecified && width > 0 && height > 0) width / height else null

/**
 * For what is on the page and doesn't come, in the page's own place: a [stamp], another try, and where the app can't do more
 * the way to the original.
 */
@Composable
internal fun CannotShow(
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
    stamp: Int = R.string.no_picture,
    onOriginal: (() -> Unit)? = null,
) = Message(modifier, endsInWords = onRetry != null || onOriginal != null) {
    Stamp(stringResource(stamp), MaterialTheme.colorScheme.error, small = true)
    if (onRetry != null) TextAction(stringResource(R.string.try_again), onRetry)
    if (onOriginal != null) TextAction(stringResource(R.string.access_original), onOriginal, glyph = Glyphs.FILE, centred = true)
}

@Composable
internal fun Elsewhere(host: String, onShow: () -> Unit, onAlways: () -> Unit) = Message {
    Glyph(Glyphs.PICTURE, null, size = 28.dp)
    Text(
        stringResource(R.string.picture_from, host.uppercase()),
        fontFamily = FactFont,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        letterSpacing = 1.sp,
        textAlign = TextAlign.Center,
    )
    Text(
        stringResource(R.string.picture_elsewhere),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
    TextAction(stringResource(R.string.show_picture), onShow)
    TextAction(stringResource(R.string.always_show), onAlways)
}

@Composable
private fun Message(modifier: Modifier = Modifier, endsInWords: Boolean = true, content: @Composable () -> Unit) = Column(
    // Words to tap at the end bring room of their own under them: the card adds the rest of what is above.
    modifier.fillMaxWidth().heightIn(
        min = 160.dp,
    ).padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = if (endsInWords) 6.dp else 20.dp),
    Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    Alignment.CenterHorizontally,
) { content() }

/** Who made it, its license and where it is from, as far as the page says. */
@Composable
internal fun creditLine(credit: PictureCredit?, unknown: Int = R.string.no_picture_author): String {
    val author = credit?.author?.let { stringResource(R.string.picture_by, it) } ?: stringResource(unknown)
    val from = siteOf(credit?.sourceUrl)?.let { stringResource(R.string.picture_source, it) }
    return listOfNotNull(author, credit?.license, from).joinToString(" · ")
}

/** Who made a picture, in typewriter capitals; a screen reader hears in plain words when the page doesn't say. */
@Composable
internal fun CreditLine(credit: PictureCredit?, color: Color, modifier: Modifier = Modifier) {
    val said = if (credit?.author == null) creditLine(credit, R.string.no_picture_author_said) else null
    Text(
        creditLine(credit),
        if (said == null) modifier else modifier.semantics { contentDescription = said },
        color = color,
        fontFamily = FactFont,
        fontSize = 11.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.6.sp,
    )
}
