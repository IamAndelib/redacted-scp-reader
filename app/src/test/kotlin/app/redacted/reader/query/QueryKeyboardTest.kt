package app.redacted.reader.query

import android.view.View
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import org.junit.Assert.assertEquals
import org.junit.Test

/** With the keyboard up, the query field sits just above the keys. */
class QueryKeyboardTest : ScreenTest() {
    @Test
    fun `the query field sits 12 dp above the keyboard`() {
        lateinit var view: View
        screen.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(screen.activity.window, false) }
        screen.setContent {
            view = LocalView.current
            RedactedTheme { QueryPage(QueryState(), TextFieldState(), QueryActions()) }
        }
        val keys = with(screen.density) { 300.dp.roundToPx() }
        screen.runOnUiThread {
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keys))
                .setVisible(WindowInsetsCompat.Type.ime(), true)
                .build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        screen.waitForIdle()
        val window = screen.onRoot().getBoundsInRoot()
        val field = screen.onNode(hasSetTextAction()).getBoundsInRoot()
        assertEquals((window.bottom - 300.dp - 12.dp).value, field.bottom.value, 1f)
    }
}
