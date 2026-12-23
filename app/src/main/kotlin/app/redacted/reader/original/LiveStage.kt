package app.redacted.reader.original

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.redacted.reader.R
import app.redacted.reader.designsystem.ViewerGround
import app.redacted.reader.designsystem.ViewerInk
import app.redacted.reader.reader.Declassifying
import app.redacted.reader.reader.PageDialog
import app.redacted.reader.reader.TurnMark
import app.redacted.reader.reader.rememberWayUp
import app.redacted.reader.room.RoomBar

private const val FIRST_HIGH = 200
private const val LEAST_HIGH = 120

/** At most so much of the screen, so that the page around it can always be reached. */
private const val MOST_OF_SCREEN = 0.8f

/** The [program] in its place on the page, as high as it needs; while it is [away], over the whole screen, its room stays dark. */
@Composable
internal fun LiveStage(program: LiveProgram, away: Boolean) {
    val most = (LocalConfiguration.current.screenHeightDp * MOST_OF_SCREEN).toInt()
    val density = LocalDensity.current
    var high by rememberSaveable { mutableIntStateOf(FIRST_HIGH) }
    var wide by remember { mutableIntStateOf(0) }
    val height = remember(program, most) { LiveHeight(high, LEAST_HIGH, most) }
    val look = program.look
    LaunchedEffect(look, wide, away) {
        if (look == null || wide == 0 || away) return@LaunchedEffect
        height.ask(with(density) { (wide.toDp().value * look.high / look.wide).toInt() })
        high = height.now
    }
    Box(Modifier.fillMaxWidth().height(high.dp).background(ViewerGround).onSizeChanged { wide = it.width }) {
        if (!away) Running(program, Modifier.matchParentSize())
    }
}

/** The [program] over the whole screen: one of a set size as large as it fits, any other all over it. */
@Composable
internal fun LiveScreen(program: LiveProgram, name: String, onClose: () -> Unit) = PageDialog(onClose, ViewerGround) {
    val wayUp = rememberWayUp()
    Column(Modifier.fillMaxSize().background(ViewerGround).windowInsetsPadding(WindowInsets.safeDrawing).testTag("live-screen")) {
        RoomBar(stringResource(R.string.live), name, onClose) { TurnMark(wayUp.sideways, wayUp.turn, color = ViewerInk) }
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            val shape = program.look?.takeIf { program.fit != null && it.high > 0 }?.let { it.wide.toFloat() / it.high }
            Running(program, shape?.let { Modifier.aspectRatio(it) } ?: Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun Running(program: LiveProgram, modifier: Modifier) = Box(modifier.onSizeChanged { program.shownAt(it.width) }) {
    AndroidView(
        factory = {
            // It may still hang where it was shown before.
            (program.view.parent as? ViewGroup)?.removeView(program.view)
            program.view
        },
        // Unclipped, a web view still loading paints over the whole window.
        modifier = Modifier.matchParentSize().clipToBounds(),
    )
    if (!program.there) Surface(Modifier.matchParentSize()) { Declassifying(Modifier.matchParentSize()) }
}
