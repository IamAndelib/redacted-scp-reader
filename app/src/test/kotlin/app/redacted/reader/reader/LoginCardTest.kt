package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import org.junit.Test

class LoginCardTest : ScreenTest() {
    private fun show(fold: Block.Collapsible) = screen.setContent {
        RedactedTheme { Column { BlockView(fold, actions()) } }
    }

    @Test
    fun `a form logs in at a touch, shows the text, and logs out`() {
        show(loginForm)
        screen.onNodeWithText("PASSWORD", substring = true).assertIsDisplayed()
        screen.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        screen.onNodeWithText("Log in").performClick()
        screen.onNodeWithText("ACCESS GRANTED").assertIsDisplayed()
        screen.onNodeWithText("The lamp hums at night.").assertIsDisplayed()
        screen.onNodeWithText("Log out").performClick()
        screen.onAllNodesWithText("The lamp hums at night.").assertCountEquals(0)
    }

    @Test
    fun `a fold that asks for credentials logs in too, and says what it holds`() {
        show(asksCredentials)
        screen.onNodeWithText("6 WORDS").assertIsDisplayed()
        screen.onNodeWithText("Log in").performClick()
        screen.onNodeWithText("The second room is never lit.").assertIsDisplayed()
    }

    @Test
    fun `a page that refuses the login isn't stamped as granted`() {
        show(asksCredentials.copy(hideLabel = "- Password invalid"))
        screen.onNodeWithText("Log in").performClick()
        screen.onNodeWithText("PASSWORD INVALID", substring = true).assertIsDisplayed()
        screen.onAllNodesWithText("ACCESS GRANTED", substring = true).assertCountEquals(0)
    }

    @Test
    fun `the button says what the page calls it`() {
        show(loginForm.copy(showLabel = "Access Lamp Log"))
        screen.onNodeWithText("Access Lamp Log", substring = true).performClick()
        screen.onNodeWithText("The lamp hums at night.").assertIsDisplayed()
    }
}
