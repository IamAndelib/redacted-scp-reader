package app.redacted.reader.reader

import android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
import android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
import android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
import android.content.res.Configuration
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.redacted.reader.ScreenTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.Robolectric

class LandscapeTest : ScreenTest() {
    private var first by mutableStateOf(false)
    private var second by mutableStateOf(false)

    private fun show() = screen.setContent {
        if (first) Landscape(sideways = true)
        if (second) Landscape(sideways = true)
    }

    private fun set(a: Boolean, b: Boolean) {
        screen.runOnUiThread {
            first = a
            second = b
        }
        screen.waitForIdle()
    }

    private val asked get() = screen.activity.requestedOrientation

    @Test
    fun `with two at once, the window stays landscape until the last one goes, then gets its way up back`() {
        show()
        set(a = true, b = false)
        set(a = true, b = true)
        set(a = false, b = true)
        assertEquals(SCREEN_ORIENTATION_SENSOR_LANDSCAPE, asked)
        set(a = false, b = false)
        assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, asked)
    }

    @Test
    fun `the later one going first changes nothing either`() {
        show()
        set(a = true, b = false)
        set(a = true, b = true)
        set(a = true, b = false)
        assertEquals(SCREEN_ORIENTATION_SENSOR_LANDSCAPE, asked)
        set(a = false, b = false)
        assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, asked)
    }

    /** What Android does when the screen turns and the app handles it itself. */
    private fun turned(orientation: Int) = screen.runOnUiThread {
        screen.activity.onConfigurationChanged(
            Configuration(screen.activity.resources.configuration).apply {
                this.orientation = orientation
            },
        )
    }

    @Test
    fun `with auto-rotate off, leaving asks for upright until the screen is upright, then for nothing in particular`() {
        // Android keeps the landscape it was asked for as the locked way up: only asking for upright sets it back.
        show()
        set(a = true, b = false)
        turned(Configuration.ORIENTATION_LANDSCAPE)
        set(a = false, b = false)
        assertEquals(SCREEN_ORIENTATION_PORTRAIT, asked)
        turned(Configuration.ORIENTATION_PORTRAIT)
        screen.waitForIdle()
        assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, asked)
    }

    @Test
    fun `asked again while turning back, it stays landscape, and the first way up is kept for the end`() {
        show()
        set(a = true, b = false)
        turned(Configuration.ORIENTATION_LANDSCAPE)
        set(a = false, b = false)
        set(a = true, b = false)
        assertEquals(SCREEN_ORIENTATION_SENSOR_LANDSCAPE, asked)
        turned(Configuration.ORIENTATION_PORTRAIT)
        assertEquals(SCREEN_ORIENTATION_SENSOR_LANDSCAPE, asked)
        turned(Configuration.ORIENTATION_LANDSCAPE)
        set(a = false, b = false)
        turned(Configuration.ORIENTATION_PORTRAIT)
        screen.waitForIdle()
        assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, asked)
    }

    @Test
    fun `with auto-rotate on, leaving gives the way up back at once`() {
        Settings.System.putInt(screen.activity.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1)
        show()
        set(a = true, b = false)
        turned(Configuration.ORIENTATION_LANDSCAPE)
        set(a = false, b = false)
        assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, asked)
    }

    /** Notes every way up it is asked for, also one that is taken back at once. */
    class NotingActivity : ComponentActivity() {
        val asked = mutableListOf<Int>()

        override fun setRequestedOrientation(requestedOrientation: Int) {
            asked += requestedOrientation
            super.setRequestedOrientation(requestedOrientation)
        }
    }

    @Test
    fun `shown upright, as the reader left it, it never asks for landscape first`() {
        val activity = Robolectric.buildActivity(NotingActivity::class.java).get()
        screen.setContent { CompositionLocalProvider(LocalActivity provides activity) { Landscape(sideways = false) } }
        screen.waitForIdle()
        assertEquals(setOf(SCREEN_ORIENTATION_PORTRAIT), activity.asked.toSet())
    }
}
