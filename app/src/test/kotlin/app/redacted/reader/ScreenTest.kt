package app.redacted.reader

import android.app.Application
import android.content.ComponentName
import android.view.View
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** For tests that tap through a screen without a phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
abstract class ScreenTest {
    @get:Rule(order = 0)
    val emptyActivity = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        }
    }

    @get:Rule(order = 1)
    val screen = createAndroidComposeRule<ComponentActivity>()

    /** A touch inside gives a web page the focus. A web view has none of its own here, so a part inside it takes it. */
    protected fun touch(page: WebView) = screen.runOnUiThread {
        val inside = View(page.context).apply { isFocusableInTouchMode = true }
        page.addView(inside)
        generateSequence(page as View) { it.parent as? View }.takeWhile { it !is ViewRootForTest }.forEach { it.layout(0, 0, 300, 200) }
        inside.layout(0, 0, 100, 100)
        assertTrue(inside.requestFocus())
        assertTrue(page.hasFocus())
    }
}
