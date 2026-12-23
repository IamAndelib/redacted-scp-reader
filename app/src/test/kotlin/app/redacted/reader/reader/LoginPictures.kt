package app.redacted.reader.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.redacted.reader.model.Block
import app.redacted.reader.model.Login
import app.redacted.reader.model.LoginField
import app.redacted.reader.model.Passcode
import app.redacted.reader.screenshots.Screenshots
import org.junit.Test

/** Behind a form of the page. */
internal val loginForm = Block.Collapsible(
    "Login",
    "Logout",
    listOf(text("The lamp hums at night.")),
    Login("SHEDNET LOGIN", listOf(LoginField("name", ""), LoginField("password", "・・・・・"))),
)

/** Only its label asks. */
internal val asksCredentials = Block.Collapsible("+ Enter level 3/0000 credentials", "- Close", listOf(text("The second room is never lit.")))

/** Behind a passcode of the story. */
internal val locked = Block.Collapsible("", "", listOf(text("The lamp was never lit.")), passcode = Passcode("LAMP"))

class LoginPictures : Screenshots() {
    private fun picture(name: String, dark: Boolean = true, fontScale: Float = 1f, open: List<String> = emptyList()) = screenshot(name, dark = dark, fontScale = fontScale) {
        val folds = Folds(open)
        CompositionLocalProvider(LocalFolds provides folds) {
            Column(Modifier.fillMaxWidth().padding(horizontal = PageMargin, vertical = 16.dp)) {
                val blocks = listOf(text("The room stays shut."), loginForm, text("One guard reported a smell of rain."), asksCredentials, locked)
                pageRows(blocks) { folds.isOpen(it) }.forEach { PageRowView(it, actions()) }
            }
        }
    }

    @Test
    fun pictures() {
        listOf(true, false).forEach { dark ->
            val name = if (dark) "dark" else "light"
            picture("login-$name", dark)
            picture("login-open-$name", dark, open = listOf("1", "3", "4"))
        }
        picture("login-200", fontScale = 2f)
        picture("login-open-200", fontScale = 2f, open = listOf("1", "3", "4"))
    }

    /** The terminal of a passcode as it goes: a refusal, a code half typed, shut after the third, and one whose code isn't on file. */
    private fun terminal(name: String, dark: Boolean = true, fontScale: Float = 1f) = screenshot(name, dark = dark, fontScale = fontScale) {
        Column(Modifier.fillMaxWidth().padding(PageMargin), Arrangement.spacedBy(16.dp)) {
            listOf(0 to "", 1 to "", 2 to "moth", 3 to "").forEach { (refused, code) ->
                Terminal(0, {
                    val says = if (refused > 0) "ACCESS DENIED" else "Passcode"
                    if (refused == 3) ShutLine(says) else CodeLine(rememberTextFieldState(code), says) {}
                }) {
                    Lamps(refused, 3)
                    TerminalKey(if (refused == 3) "Override" else "Enter") {}
                }
            }
            BlockView(locked.copy(passcode = Passcode(null)), actions())
        }
    }

    @Test
    fun terminals() {
        terminal("passcode-dark")
        terminal("passcode-light", dark = false)
        terminal("passcode-200", fontScale = 2f)
    }
}
