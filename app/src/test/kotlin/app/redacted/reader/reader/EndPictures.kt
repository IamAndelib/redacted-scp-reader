package app.redacted.reader.reader

import android.app.Application
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.redacted.reader.archive.LocalStacks
import app.redacted.reader.archive.madeUpStacks
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.Credit
import app.redacted.reader.model.CreditRole
import app.redacted.reader.model.FileLink
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.Span
import app.redacted.reader.screenshots.Screenshots
import org.junit.Test
import org.robolectric.annotation.Config

@Config(application = Application::class)
class EndPictures : Screenshots() {
    private val article = Article(
        "scp-0000",
        "SCP-0000",
        "https://scpwiki.com/scp-0000",
        classes = listOf(ClassLabel(ObjectClass.EUCLID)),
        credits = listOf(Credit("Ann Vale", CreditRole.AUTHOR), Credit("Bo Reed", CreditRole.REWRITE)),
        pictureCredits = listOf(PictureCredit("a.jpg", "Cy Lane", "CC BY 2.0", "https://photos.example.org/a"), PictureCredit("b.jpg")),
        blocks = listOf(Block.Paragraph(listOf(Span.Link("/scp-096", words("one")), Span.Link("/scp-3000-j", words("two"))))),
    )

    @Test
    fun end() = listOf(true, false).forEach { dark ->
        screenshot("end-${if (dark) "dark" else "light"}", dark = dark) { EndOfFile(article, {}, {}, {}, Modifier.padding(24.dp)) }
    }

    @Test
    fun keter() = screenshot("end-keter-neighbours") {
        EndOfFile(
            article.copy(
                classes = listOf(ClassLabel(ObjectClass.KETER)),
                previous = FileLink("scp-0099", "SCP-0099"),
                next = FileLink("lamp-part-two", "Continued in part two, where the lamp goes out"),
            ),
            {},
            {},
            {},
            Modifier.padding(24.dp),
        )
    }

    @Test
    fun listed() = listOf(1f, 2f).forEach { size ->
        screenshot("end-listed-${(size * 100).toInt()}", fontScale = size) {
            CompositionLocalProvider(LocalStacks provides madeUpStacks()) {
                val cited = listOf("/scp-006", "/scp-010", "/scp-003", "/a-quiet-tale").map { Span.Link(it, words("one")) }
                EndOfFile(article.copy(slug = "scp-1000", credits = emptyList(), pictureCredits = emptyList(), blocks = listOf(Block.Paragraph(cited))), {}, {}, {}, Modifier.padding(24.dp))
            }
        }
    }

    @Test
    fun unnamed() = screenshot("end-unnamed-200", fontScale = 2f) {
        EndOfFile(article.copy(classes = emptyList(), credits = emptyList(), pictureCredits = emptyList()), {
        }, {}, {}, Modifier.padding(24.dp))
    }
}
