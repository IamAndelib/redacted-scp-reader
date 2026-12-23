package app.redacted.reader.reader

import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.core.util.Consumer
import app.redacted.reader.R
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import java.util.WeakHashMap

/** Narrower than this at its narrowest, a screen is a phone's: wider ones are tablets and unfolded phones. */
private const val TABLET_DP = 600

/**
 * While this is shown on a phone, the window is landscape and follows the phone between its two sides, also with
 * auto-rotate off, or upright when not [sideways]; on leaving, it gets back the way up it had. The system's swipes then lie where the reader sees the
 * sides, which a picture drawn turned in an upright window can't give. A tablet keeps its way up: there is room
 * already, and Android 16 ignores the request there.
 */
@Composable
internal fun Landscape(sideways: Boolean) {
    val activity = LocalActivity.current ?: return
    val phone = turnsHere()
    DisposableEffect(activity, phone) {
        if (!phone) return@DisposableEffect onDispose {}
        val hold = holds.getOrPut(activity) { Hold(activity) }
        hold.take(sideways)
        onDispose {
            // Two may be shown at once (a table's feed opening over the table): the last to go gives the way up back.
            if (hold.release()) holds.remove(activity)
        }
    }
    // The reader's own choice, by the turn mark: upright for a while, and sideways again.
    LaunchedEffect(activity, phone, sideways) { if (phone) holds[activity]?.ask(sideways) }
}

/** How a page over the screen lies: [sideways] or upright, and [turn] to set it the other way. */
internal class WayUp(val sideways: Boolean, val turn: () -> Unit)

/**
 * The way up of a full table or a video: it opens the way the phone is held and follows it, until the reader turns it
 * with its [TurnMark]; from then on it lies as chosen, also with auto-rotate off, until it closes.
 */
@Composable
internal fun rememberWayUp(): WayUp {
    var chosen by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val sideways = chosen ?: (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE)
    chosen?.let { Landscape(it) }
    return WayUp(sideways) { chosen = !sideways }
}

/** Whether [Landscape] turns the screen here: on a phone, not on a tablet. */
@Composable
@ReadOnlyComposable
internal fun turnsHere(): Boolean = LocalConfiguration.current.smallestScreenWidthDp < TABLET_DP

/** The mark that turns a page upright, or to lying [sideways]; shown on a phone only. */
@Composable
internal fun TurnMark(sideways: Boolean, onTurn: () -> Unit, color: Color = Color.Unspecified) {
    if (!turnsHere()) return
    IconButton(onTurn) {
        Glyph(
            if (sideways) Glyphs.TURN_UPRIGHT else Glyphs.TURN_SIDEWAYS,
            stringResource(if (sideways) R.string.turn_upright else R.string.turn_sideways),
            color = color,
        )
    }
}

/** How many hold one screen to a way up, and the way up it had before the first. */
private class Hold(private val activity: Activity) {
    private val before = activity.requestedOrientation
    private val upright = activity.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    private var count = 0

    /** The way the screen lies now, as each turn is told to the screen (the app turns it itself). */
    private var orientation = activity.resources.configuration.orientation
    private var turningBack = false
    private val turns = Consumer<Configuration> { turned(it.orientation) }

    init {
        (activity as? ComponentActivity)?.addOnConfigurationChangedListener(turns)
    }

    /** One more page holds the screen, at once [sideways] or upright. */
    fun take(sideways: Boolean) {
        turningBack = false
        count++
        ask(sideways)
    }

    /**
     * Sideways, or upright as the reader chose. Upright is asked for as such, not left to the phone: with auto-rotate
     * off, that also sets the locked way up back.
     */
    fun ask(sideways: Boolean) {
        activity.requestedOrientation =
            if (sideways) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    /** Gives the way up back when the last one goes; true when it was the last. */
    // Only to hand the screen back upright after a sideways table or video; the reader turns it again freely.
    @SuppressLint("SourceLockedOrientationActivity")
    fun release(): Boolean {
        if (--count > 0) return false
        if (upright && orientation == Configuration.ORIENTATION_LANDSCAPE && rotationLocked() && activity is ComponentActivity) {
            // With auto-rotate off, Android keeps the landscape it was asked for as the locked way up: asking for
            // upright sets that back, and once the screen is upright, nothing in particular is asked again.
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            turningBack = true
            return false
        }
        end()
        return true
    }

    private fun turned(now: Int) {
        orientation = now
        if (turningBack && now == Configuration.ORIENTATION_PORTRAIT) {
            end()
            holds.remove(activity)
        }
    }

    private fun end() {
        turningBack = false
        (activity as? ComponentActivity)?.removeOnConfigurationChangedListener(turns)
        activity.requestedOrientation = before
    }

    private fun rotationLocked() = Settings.System.getInt(activity.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 0
}

private val holds = WeakHashMap<Activity, Hold>()
