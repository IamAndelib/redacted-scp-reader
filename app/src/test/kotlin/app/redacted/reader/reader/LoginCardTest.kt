package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.Passcode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun `a login with nothing behind it is logged in already, and has no button`() {
        show(loginForm.copy(blocks = emptyList()))
        screen.onNodeWithText("PASSWORD", substring = true).assertIsDisplayed()
        screen.onNodeWithText("ACCESS GRANTED").assertIsDisplayed()
        screen.onNodeWithText("Log in").assertDoesNotExist()
        screen.onNodeWithText("Log out").assertDoesNotExist()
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

    @Test
    fun `a passcode opens its part, a wrong one is refused, and logging out locks it again`() {
        show(locked)
        screen.onNodeWithContentDescription("Passcode").performTextInput("moth")
        screen.onNodeWithText("Enter").performClick()
        screen.onNodeWithText("ACCESS DENIED").assertIsDisplayed()
        screen.onNodeWithContentDescription("1 of 3 refused").assertIsDisplayed()
        screen.onAllNodesWithText("The lamp was never lit.").assertCountEquals(0)
        screen.onNodeWithContentDescription("Passcode").performTextReplacement("lamp")
        screen.onNodeWithContentDescription("Passcode").performImeAction()
        screen.onNodeWithText("ACCESS GRANTED").assertIsDisplayed()
        screen.onNodeWithText("The lamp was never lit.").assertIsDisplayed()
        screen.onNodeWithText("Log out").performClick()
        screen.onNodeWithText("Enter").assertIsDisplayed()
        screen.onAllNodesWithText("The lamp was never lit.").assertCountEquals(0)
    }

    private fun attempt(code: String) {
        screen.onNodeWithContentDescription("Passcode").performTextReplacement(code)
        screen.onNodeWithText("Enter").performClick()
    }

    @Test
    fun `a lock can be passed without the code only after three wrong ones`() {
        show(locked)
        (1..3).forEach {
            screen.onNodeWithText("Override").assertDoesNotExist()
            attempt("moth")
            screen.onNodeWithText("ACCESS DENIED").assertIsDisplayed()
            screen.onNodeWithContentDescription("$it of 3 refused").assertIsDisplayed()
        }
        // Shut: nothing to type in, and nothing to enter.
        screen.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        screen.onNodeWithText("Enter").assertDoesNotExist()
        screen.onNodeWithText("Override").performClick()
        screen.onNodeWithText("ACCESS OVERRIDDEN").assertIsDisplayed()
    }

    @Test
    fun `what is typed shows as asterisks, and a refusal empties the field to type again`() {
        show(locked)
        val field = screen.onNodeWithContentDescription("Passcode")
        field.performTextInput("moth")
        field.assert(hasText("****"))
        screen.onNodeWithText("Enter").performClick()
        field.assert(hasText("****").not())
        screen.onNodeWithText("ACCESS DENIED").assertIsDisplayed()
        field.performTextInput("l")
        screen.onNodeWithText("ACCESS DENIED").assertDoesNotExist()
    }

    @Test
    fun `a screen reader hears every refusal`() {
        show(locked)
        (1..3).forEach {
            attempt("moth")
            screen.onNodeWithContentDescription("$it of 3 refused")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        }
    }

    @Test
    fun `the terminal lights up at a refusal, not again when it is made anew`() {
        screen.mainClock.autoAdvance = false
        var refused by mutableIntStateOf(1)
        var made by mutableIntStateOf(0)
        screen.setContent { key(made) { Terminal(refused, { Line("") }) { Lamps(refused, 3) } } }
        fun light(): Int {
            // A change made just now has to arrive before the clock goes on.
            screen.waitForIdle()
            screen.mainClock.advanceTimeBy(100)
            val picture = screen.onRoot().captureToImage().asAndroidBitmap()
            return picture.getPixel(picture.width / 2, 20).let { (it shr 16) and 255 }
        }
        screen.mainClock.advanceTimeBy(1000)
        val dark = light()
        screen.runOnUiThread { refused = 2 }
        assertTrue("refused", light() > dark + 40)
        screen.mainClock.advanceTimeBy(1000)
        screen.runOnUiThread { made++ }
        assertEquals("made anew", dark, light())
    }

    @Test
    fun `an empty field is no attempt`() {
        show(locked)
        repeat(3) { attempt(" ") }
        screen.onAllNodesWithText("ACCESS DENIED", substring = true).assertCountEquals(0)
        screen.onNodeWithText("Override").assertDoesNotExist()
        // Spaces don't stay as asterisks that Enter does nothing with.
        screen.onNodeWithContentDescription("Passcode").assert(hasText("*").not())
    }

    @Test
    fun `only the button answers a touch, and once in only Log out`() {
        show(loginForm)
        screen.onNodeWithText("SHEDNET LOGIN").performTouchInput { click() }
        screen.onNodeWithText("Log in").assertIsDisplayed()
        screen.onAllNodes(hasClickAction()).assertCountEquals(1)
        screen.onNodeWithText("Log in").performClick()
        screen.onNodeWithText("ACCESS GRANTED").performTouchInput { click() }
        screen.onNodeWithText("The lamp hums at night.").assertIsDisplayed()
        screen.onAllNodes(hasClickAction()).assertCountEquals(1)
    }

    @Test
    fun `a lock the app doesn't know the code of can be passed at once`() {
        show(locked.copy(passcode = Passcode(null)))
        screen.onNodeWithText("Enter").assertDoesNotExist()
        screen.onNodeWithText("CODE NOT ON FILE").assertIsDisplayed()
        screen.onNodeWithText("Override").performClick()
        screen.onNodeWithText("ACCESS OVERRIDDEN").assertIsDisplayed()
        screen.onNodeWithText("The lamp was never lit.").assertIsDisplayed()
    }

    @Test
    fun `while its code is on the way, a lock says so and can't be passed`() {
        var coming by mutableStateOf(true)
        var fold by mutableStateOf(locked.copy(passcode = Passcode(null)))
        screen.setContent {
            RedactedTheme { CompositionLocalProvider(LocalDeclassifying provides coming) { Column { BlockView(fold, actions()) } } }
        }
        screen.onNodeWithText("DECLASSIFYING…").assertIsDisplayed()
        screen.onNodeWithText("CODE NOT ON FILE").assertDoesNotExist()
        screen.onNodeWithText("Override").assertDoesNotExist()
        fold = locked
        coming = false
        attempt("lamp")
        screen.onNodeWithText("ACCESS GRANTED").assertIsDisplayed()
    }

    @Test
    fun `with the keyboard up, the whole lock comes into view, the refusal too`() {
        screen.setContent {
            RedactedTheme {
                // What a keyboard leaves of the screen.
                Column(Modifier.height(230.dp).verticalScroll(rememberScrollState())) {
                    BlockColumn(listOf(text("The room stays shut. ".repeat(12)), locked), actions())
                }
            }
        }
        screen.onNodeWithContentDescription("Passcode").performScrollTo().performClick()
        screen.onNodeWithText("Enter").assertIsDisplayed()
        screen.onNodeWithContentDescription("Passcode").performTextInput("moth")
        screen.onNodeWithContentDescription("Passcode").performImeAction()
        screen.onNodeWithContentDescription("1 of 3 refused").assertIsDisplayed()
    }
}
