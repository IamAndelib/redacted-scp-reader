package app.redacted.reader.query

import android.app.Application
import androidx.compose.foundation.text.input.TextFieldState
import app.redacted.reader.archive.madeUpStacks
import app.redacted.reader.screenshots.Screenshots
import org.junit.Test
import org.robolectric.annotation.Config

@Config(application = Application::class)
class QueryPictures : Screenshots() {
    private val stacks = madeUpStacks("scp-006")

    @Test
    fun last() = screenshot("query-last") { QueryPage(QueryState(last = listOf("humming shed", "173", "lamp")), TextFieldState(), QueryActions()) }

    @Test
    fun number() = listOf(true, false).forEach { dark ->
        screenshot("query-number-${if (dark) "dark" else "light"}", dark = dark) {
            QueryPage(QueryState(stacks.file(17), (170..175).map(stacks::file), asked = "17"), TextFieldState("17"), QueryActions())
        }
    }

    @Test
    fun corrected() = screenshot("query-corrected-200", fontScale = 2f) {
        QueryPage(QueryState(files = listOf(6, 11, 16).map(stacks::file), readAs = "lamp", asked = "lapm"), TextFieldState("lapm"), QueryActions())
    }
}
