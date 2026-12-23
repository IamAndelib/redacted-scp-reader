package app.redacted.reader.room

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.RecordingRed
import app.redacted.reader.designsystem.ViewerGround
import app.redacted.reader.designsystem.ViewerInk
import app.redacted.reader.designsystem.ViewerQuiet
import app.redacted.reader.designsystem.ViewerWords
import app.redacted.reader.designsystem.onViewerAccent
import app.redacted.reader.designsystem.viewerAccent
import app.redacted.reader.reader.Declassifying
import app.redacted.reader.reader.LocalBarIcons
import app.redacted.reader.reader.TextAction
import app.redacted.reader.reader.TurnMark
import app.redacted.reader.reader.rememberWayUp
import app.redacted.reader.reader.steady
import kotlinx.coroutines.delay

/** How often the deck looks whether its controls should fade. */
private const val TICK_MS = 250L

/**
 * The viewing room: a recording alone on black, in the middle of the screen. A bar over it says what it is ([kind]:
 * recovered footage or an outside feed) and whose ([name]); the deck lies over its foot. The controls fade three seconds
 * after the last touch while it plays, and a tap brings them back; a double tap on either side skips ten seconds and
 * says so beside the time code; Back, the side swipe or ✕ closes the room. At the end: END OF RECORDING; a lost feed:
 * FEED LOST, and the wiki's page in the app ([onOriginal]) when the feed may not play in apps. A feed with a [still]
 * shows it while linking, with a blinking LINKING and a running line, until the first frame; one without shows the
 * loader; [grow] lets the stage grow from the card it was opened from. It opens the way the phone is held; the turn mark
 * lays it sideways or upright.
 */
@Composable
internal fun ViewingRoom(
    kind: String,
    name: String,
    deck: Deck,
    stage: @Composable (Modifier) -> Unit,
    onOriginal: () -> Unit,
    onClose: () -> Unit,
    still: (@Composable (Modifier) -> Unit)? = null,
    grow: Modifier = Modifier,
    clock: () -> Long = { SystemClock.uptimeMillis() },
) {
    LocalBarIcons.current.Follow(light = false)
    val feed = steady(deck.feed, waiting = deck.feed == Feed.LOADING)
    val wayUp = rememberWayUp()
    var now by remember { mutableLongStateOf(clock()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = clock()
            delay(TICK_MS)
        }
    }
    val shown = deck.controlsShown(now)
    val touch = {
        deck.touched(clock())
        now = clock()
    }
    // A recording that starts shows its controls for a while, as after a touch.
    LaunchedEffect(deck.feed) { if (deck.feed == Feed.PLAYING) touch() }
    // How far the last double taps jumped, shown beside the time code for a moment; quick ones add up.
    var jump by remember { mutableStateOf(Jump(0, 0L)) }
    val tap = {
        deck.tapped(clock())
        now = clock()
    }
    val gestures = Modifier.roomGestures(deck, tap, touch) { forward ->
        val at = clock()
        val step = (if (forward) SKIP_MS else -SKIP_MS).toInt() / 1000
        jump = Jump(if (at - jump.at < JUMP_SHOWN_MS && jump.seconds * step > 0) jump.seconds + step else step, at)
    }
    // Held sideways, the bar lies over the picture's top: the time code moves below it while it shows.
    var barBottom by remember { mutableFloatStateOf(0f) }
    var monitorTop by remember { mutableFloatStateOf(0f) }
    val playing = deck.feed == Feed.PLAYING || deck.feed == Feed.PAUSED
    val barShown = shown || !playing
    val under = with(LocalDensity.current) { (barBottom - monitorTop).toDp() }
    val timeTop by animateDpAsState(if (barShown) max(TIME_MARGIN, under + 4.dp) else TIME_MARGIN, label = "time code")
    val showControls = stringResource(R.string.show_controls)
    // TalkBack has no taps on the picture: the room itself calls the controls back.
    val room = Modifier.semantics {
        onClick(showControls) {
            touch()
            true
        }
    }
    Box(Modifier.fillMaxSize().background(ViewerGround).testTag("room").then(room).then(gestures)) {
        Box(Modifier.fillMaxSize()) {
            // The picture in the middle of the whole screen; the bar and the deck lie over it, so it never moves.
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                Box(
                    Modifier.aspectRatio(16f / 9f).then(grow).testTag("monitor").scanLines().onGloballyPositioned {
                        monitorTop =
                            it.boundsInRoot().top
                    },
                ) {
                    stage(Modifier.fillMaxSize())
                    // Over the stage, so a player's own page never takes the room's taps.
                    Box(Modifier.matchParentSize().then(gestures))
                    if (feed.now == Feed.LOADING) {
                        if (still ==
                            null
                        ) {
                            Declassifying(
                                Modifier.matchParentSize().background(ViewerGround),
                                ink = ViewerWords,
                                words = ViewerQuiet,
                                waited = feed.waited,
                            )
                        } else {
                            Linking(still, timeTop)
                        }
                    }
                    if (playing) {
                        TimeCode(
                            deck.position,
                            jump.seconds.takeIf {
                                now - jump.at < JUMP_SHOWN_MS
                            },
                            Modifier.align(Alignment.TopStart).padding(start = TIME_MARGIN, top = timeTop),
                        )
                    }
                }
                when (feed.now) {
                    Feed.ENDED -> Ended(deck, name, onClose)
                    Feed.LOST -> Lost(deck, onOriginal)
                    else -> Unit
                }
            }
            // Everything but the picture fades while it plays.
            Box(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().testTag("room-bar").onGloballyPositioned {
                    barBottom =
                        it.boundsInRoot().bottom
                }
                    .alpha(if (barShown) 1f else 0f)
                    .background(Brush.verticalGradient(listOf(ViewerGround.copy(alpha = 0.7f), Color.Transparent)))
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            ) {
                // Hidden, the bar is out of TalkBack's reach too.
                Box(if (barShown) Modifier else Modifier.clearAndSetSemantics {}) {
                    RoomBar(kind, name, onClose) {
                        TurnMark(wayUp.sideways, {
                            wayUp.turn()
                            touch()
                        }, color = ViewerInk)
                    }
                }
                // Hidden, the bar's buttons don't act: a tap there only brings the controls back.
                if (!barShown) Box(Modifier.matchParentSize().then(gestures))
            }
            AnimatedVisibility(
                shown && playing,
                Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(
                    Modifier.background(Brush.verticalGradient(listOf(Color.Transparent, ViewerGround.copy(alpha = 0.7f))))
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
                ) { Controls(deck, touch) }
            }
        }
    }
}

/** A run of double taps: how many seconds they jumped in all, and when the last came. */
private class Jump(val seconds: Int, val at: Long)

/** How far the time code sits in from the picture's corner. */
private val TIME_MARGIN = 10.dp

/** How long a jump stays beside the time code. */
private const val JUMP_SHOWN_MS = 1_200L

/** A tap shows or hides the controls, a double tap on either half skips ten seconds that way. */
private fun Modifier.roomGestures(deck: Deck, onTap: () -> Unit, onTouch: () -> Unit, onJump: (forward: Boolean) -> Unit) =
    pointerInput(deck) {
        detectTapGestures(
            onTap = { onTap() },
            onDoubleTap = { at ->
                onTouch()
                val forward = at.x > size.width / 2
                deck.skip(forward)
                onJump(forward)
            },
        )
    }

/** ✕, what is playing and whose, and at the end what [more] there is (the turn mark). */
@Composable
private fun RoomBar(kind: String, name: String, onClose: () -> Unit, more: @Composable () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClose) { Glyph(Glyphs.CLOSE, stringResource(R.string.close), color = ViewerInk) }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Text(kind, color = ViewerQuiet, fontFamily = FactFont, fontSize = 11.sp, letterSpacing = 1.sp)
            Text(name, color = ViewerWords, fontFamily = FactFont, fontSize = 13.sp)
        }
        more()
    }

/**
 * A red dot and the time in typewriter figures, on the picture, as a recorder writes it; after a double tap, how far it
 * [jumped] beside it ("+10", "−20").
 */
@Composable
private fun TimeCode(position: Long, jumped: Int?, modifier: Modifier) =
    Row(modifier.testTag("time-code"), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(RecordingRed, CircleShape))
        Text(deckTime(position), color = ViewerInk, fontFamily = FactFont, fontSize = 12.sp, letterSpacing = 1.sp)
        if (jumped != null && jumped != 0) {
            Text(
                if (jumped >
                    0
                ) {
                    "+$jumped"
                } else {
                    "\u2212${-jumped}"
                },
                color = ViewerInk,
                fontFamily = FactFont,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }

@Composable
private fun Controls(deck: Deck, onTouch: () -> Unit) = Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
    // The reader's accent, as on the dark side of their look: it reads on the black in light mode too.
    val accent = viewerAccent()
    val timeLine = stringResource(R.string.time_line)
    Slider(
        value = if (deck.length > 0) deck.position.toFloat() / deck.length else 0f,
        onValueChange = {
            onTouch()
            deck.seekTo((it * deck.length).toLong())
        },
        modifier = Modifier.semantics { contentDescription = timeLine }.testTag("timeline"),
        colors = SliderDefaults.colors(
            thumbColor = accent,
            activeTrackColor = accent,
            inactiveTrackColor = ViewerQuiet.copy(alpha = 0.4f),
        ),
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(deckTime(deck.position), color = ViewerQuiet, fontFamily = FactFont, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        val back = stringResource(R.string.skip_back)
        IconButton({
            onTouch()
            deck.skip(forward = false)
        }, Modifier.semantics { contentDescription = back }) { Text("↺10", color = ViewerInk, fontFamily = FactFont, fontSize = 14.sp) }
        Spacer(Modifier.width(SKIP_GAP))
        IconButton({
            onTouch()
            deck.toggle()
        }, Modifier.size(56.dp).background(accent, CircleShape)) {
            val playing = deck.feed == Feed.PLAYING
            Glyph(
                if (playing) Glyphs.PAUSE else Glyphs.PLAY,
                stringResource(if (playing) R.string.pause else R.string.play),
                size = 24.dp,
                color = onViewerAccent(),
            )
        }
        Spacer(Modifier.width(SKIP_GAP))
        val on = stringResource(R.string.skip_forward)
        IconButton({
            onTouch()
            deck.skip(forward = true)
        }, Modifier.semantics { contentDescription = on }) { Text("10↻", color = ViewerInk, fontFamily = FactFont, fontSize = 14.sp) }
        Spacer(Modifier.weight(1f))
        Text(deckTime(deck.length), color = ViewerQuiet, fontFamily = FactFont, fontSize = 12.sp)
    }
}

/** Between the skip buttons and the play button, so a thumb doesn't land on the wrong one. */
private val SKIP_GAP = 24.dp

/** While a feed links: its [still], a blinking red dot and LINKING where the time code will be ([top] down), a line running under it. */
@Composable
private fun BoxScope.Linking(still: @Composable (Modifier) -> Unit, top: Dp) {
    still(Modifier.matchParentSize())
    val blink by rememberInfiniteTransition(label = "blink").animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(BLINK_MS), RepeatMode.Reverse),
        label = "dot",
    )
    Row(
        Modifier.align(Alignment.TopStart).padding(start = TIME_MARGIN, top = top),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).alpha(blink).background(RecordingRed, CircleShape))
        Text(stringResource(R.string.linking), color = ViewerInk, fontFamily = FactFont, fontSize = 12.sp, letterSpacing = 1.sp)
    }
    LinearProgressIndicator(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).testTag("running-line"),
        color = viewerAccent(),
        trackColor = Color.Transparent,
    )
}

/** Half a blink of the red dot while a feed links. */
private const val BLINK_MS = 600

@Composable
private fun Ended(deck: Deck, name: String, onReturn: () -> Unit) = Panel {
    Text(
        stringResource(R.string.end_of_recording),
        Modifier.semantics {
            heading()
        },
        color = ViewerInk,
        fontFamily = FactFont,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
    )
    Text("${deckTime(deck.length)} · ${name.substringAfterLast(" · ")}", color = ViewerQuiet, fontFamily = FactFont, fontSize = 12.sp)
    Button(
        deck::replay,
        Modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = viewerAccent(), contentColor = onViewerAccent()),
    ) {
        Glyph(Glyphs.AGAIN, null, size = 16.dp, color = onViewerAccent())
        Text(stringResource(R.string.replay), Modifier.padding(start = 8.dp))
    }
    TextAction(stringResource(R.string.return_to_file), onReturn, glyph = Glyphs.RETURN, color = ViewerInk)
}

@Composable
private fun Lost(deck: Deck, onOriginal: () -> Unit) = Panel {
    Text(
        stringResource(R.string.feed_lost),
        Modifier.semantics {
            heading()
        },
        color = ViewerInk,
        fontFamily = FactFont,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
    )
    Text(stringResource(R.string.feed_lost_why), color = ViewerQuiet, fontSize = 14.sp)
    Button(
        deck::retry,
        Modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = viewerAccent(), contentColor = onViewerAccent()),
    ) {
        Glyph(Glyphs.AGAIN, null, size = 16.dp, color = onViewerAccent())
        Text(stringResource(R.string.try_again), Modifier.padding(start = 8.dp))
    }
    if (!deck.canPlayHere) TextAction(stringResource(R.string.open_wiki_page), onOriginal, glyph = Glyphs.GLOBE, color = ViewerInk)
}

@Composable
private fun Panel(content: @Composable () -> Unit) = Column(
    Modifier.fillMaxSize().background(ViewerGround.copy(alpha = 0.85f)).padding(24.dp),
    Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    Alignment.CenterHorizontally,
) { content() }

/** 01:05 as a recorder writes it, or 1:02:05 past an hour. */
internal fun deckTime(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}
