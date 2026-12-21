package app.redacted.reader.reader

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.util.Consumer
import java.util.WeakHashMap

/** Narrower than this at its narrowest, a screen is a phone's: wider ones are tablets and unfolded phones. */
private const val TABLET_DP = 600

/**
 * While this is shown on a phone, the window is landscape and follows the phone between its two sides, also with
 * auto-rotate off; on leaving, it gets back the way up it had. The system's swipes then lie where the reader sees the
 * sides, which a picture drawn turned in an upright window can't give. A tablet keeps its way up: there is room
 * already, and Android 16 ignores the request there.
 */
@Composable
internal fun Landscape() {
    val activity = LocalActivity.current ?: return
    val phone = LocalConfiguration.current.smallestScreenWidthDp < TABLET_DP
    DisposableEffect(activity, phone) {
        if (!phone) return@DisposableEffect onDispose {}
        val hold = holds.getOrPut(activity) { Hold(activity) }
        hold.take()
        onDispose {
            // Two may be shown at once (a table's feed opening over the table): the last to go gives the way up back.
            if (hold.release()) holds.remove(activity)
        }
    }
}

/** How many ask for landscape on one screen, and the way up it had before the first. */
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

    fun take() {
        turningBack = false
        count++
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    /** Gives the way up back when the last one goes; true when it was the last. */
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
