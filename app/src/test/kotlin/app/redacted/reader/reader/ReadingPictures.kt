package app.redacted.reader.reader

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.redacted.reader.model.Scheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.Span
import app.redacted.reader.screenshots.Screenshots
import org.junit.Test
import org.robolectric.annotation.Config

@Config(application = Application::class)
class ReadingPictures : Screenshots() {
    private fun fact(name: String, value: String) = Block.Paragraph(listOf(Span.Bold(words(name)), Span.Text(" $value")))

    private val page = listOf(
        fact("Item #:", "SCP-0000"),
        fact("Object Class:", "Euclid"),
        Block.Paragraph(
            listOf(
                Span.Bold(words("Special Containment Procedures:")),
                Span.Text(" The lamp is kept in a dry room. Dr. ██████ signed the form, see "),
                Span.Link("/scp-096", words("the form")),
                Span.Text(" for more. Whoever enters writes down the time, even if the lamp is dark."),
            ),
        ),
        bold("Description:"),
        Block.Quote(listOf(text("\"It hums when nobody listens,\" said ██████████."))),
        Block.Collapsible("+ Interview log", "- Close", emptyList()),
    )

    @Composable
    private fun Page(blocks: List<Block>, name: String = "SCP-0000", label: ClassLabel? = ClassLabel(ObjectClass.EUCLID)) = Column(Modifier.fillMaxWidth()) {
        TopBar(name, label, onBack = {}, onSettings = {})
        Column(Modifier.padding(24.dp), Arrangement.spacedBy(18.dp)) { blocks.forEach { BlockView(it, actions()) } }
    }

    @Test
    fun page() = listOf(true, false).forEach { dark -> screenshot("page-${if (dark) "dark" else "light"}", dark = dark) { Page(page) } }

    @Test
    fun largeText() = screenshot("page-200", fontScale = 2f) { Page(page.take(3)) }

    @Test
    fun rightToLeft() = screenshot("page-rtl", direction = LayoutDirection.Rtl) { Page(page) }

    @Test
    fun schemes() = Scheme.entries.forEach { screenshot("page-${it.name.lowercase()}", it) { Page(page.take(3)) } }

    @Test
    fun longName() = screenshot("page-long-name") {
        Page(
            listOf(picture("a.jpg", server = "pictures.example.org"), Block.Image("data:x", words("Nothing to load."))),
            "Sixty characters are as long as the name of a file ever gets",
            null,
        )
    }
}
