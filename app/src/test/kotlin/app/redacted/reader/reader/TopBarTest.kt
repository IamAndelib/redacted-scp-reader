package app.redacted.reader.reader

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import org.junit.Assert.assertEquals
import org.junit.Test

class TopBarTest : ScreenTest() {
    @Test
    fun `the name stands in the middle of the bar, its edge included`() {
        screen.setContent { RedactedTheme { TopBar("SCP-0102", null, {}) } }
        val name = screen.onNodeWithText("SCP-0102").getUnclippedBoundsInRoot()
        val back = screen.onNodeWithContentDescription("Back").getUnclippedBoundsInRoot()
        assertEquals(29f, ((name.top + name.bottom) / 2).value, 1f)
        assertEquals(29f, ((back.top + back.bottom) / 2).value, 1f)
    }
}
