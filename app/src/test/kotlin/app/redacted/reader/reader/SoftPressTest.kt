package app.redacted.reader.reader

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Acs
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Section
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Test

/** Rows that do something tint in soft corners when pressed, never as a hard box. */
class SoftPressTest : ScreenTest() {
    private fun show(scrolls: Boolean = false, content: @Composable ColumnScope.() -> Unit) = screen.setContent {
        val scroll = if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier
        RedactedTheme {
            CompositionLocalProvider(LocalIndication provides SolidPress) { Column(Modifier.fillMaxWidth().then(scroll)) { content() } }
        }
    }

    /** The tint reaches the row's middle, not its corner. */
    private fun assertSoft(words: String, row: SemanticsNodeInteraction = screen.onNodeWithText(words)) = assertEquals("corner tinted, middle tinted", false to true, screen.pressReaches(row.performScrollTo()))

    private val sections = listOf(Section("Description", listOf(0)), Section("Addendum", listOf(1)))

    @Test
    fun `the tint reaches a little past what the row holds, which stays in line with the rest`() {
        show {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Row(Modifier.fillMaxWidth().rowClick {}) { Text("Page") }
                Row(Modifier.fillMaxWidth().rowChoice(true, Role.RadioButton) {}) { Text("Choice") }
            }
        }
        listOf("Page", "Choice").forEach {
            assertEquals(it, 12f, screen.onNodeWithText(it).getBoundsInRoot().left.value, 0.5f)
            assertEquals(it, 24f, screen.onNodeWithText(it, useUnmergedTree = true).getBoundsInRoot().left.value, 0.5f)
        }
        assertEquals("on the right too", screen.onRoot().getBoundsInRoot().right.value - 12f, screen.onNodeWithText("Choice").getBoundsInRoot().right.value, 0.5f)
    }

    @Test
    fun `an Outline row`() {
        show { SheetContent(SheetTab.OUTLINE, {}, sections, sections[0], {}, ReaderSettings()) {} }
        assertSoft("Addendum")
    }

    @Test
    fun `the page look that follows the app`() {
        show { SheetContent(SheetTab.LIGHT, {}, sections, sections[0], {}, ReaderSettings()) {} }
        assertSoft("Same as the app")
    }

    @Test
    fun `a step of the threat card's ladder, in the shape of its chip`() {
        show { ThreatContent(Acs(ObjectClass.KETER, disruption = DisruptionClass.EKHI)) {} }
        assertSoft("Amida, step 5", screen.onNodeWithContentDescription("Amida", substring = true))
    }

    @Test
    fun `a cross-reference`() {
        show(scrolls = true) {
            EndOfFile(
                Article(
                    "scp-0000",
                    "SCP-0000",
                    "https://scpwiki.com/scp-0000",
                    blocks = listOf(Block.Paragraph(listOf(Span.Link("/scp-096", listOf(Span.Text("one")))))),
                ),
                {
                },
                {},
                {},
                Modifier.padding(horizontal = 24.dp),
            )
        }
        assertSoft("SCP-096", screen.onNodeWithContentDescription("SCP-096"))
    }
}
