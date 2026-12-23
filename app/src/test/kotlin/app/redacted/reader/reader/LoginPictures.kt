package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
}
