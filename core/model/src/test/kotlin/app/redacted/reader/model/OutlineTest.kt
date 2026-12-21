package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OutlineTest {
    private fun text(value: String) = Span.Text(value)

    private fun paragraph(bold: String, rest: String = " Words.") = Block.Paragraph(listOf(Span.Bold(listOf(text(bold))), text(rest)))

    private fun fold(label: String, vararg blocks: Block) = Block.Collapsible(label, "- Close", blocks.toList())

    private fun titles(vararg blocks: Block) = outline(blocks.toList()).map { it.title }

    @Test
    fun `finds bold names and headings in order`() = assertEquals(
        listOf(
            Section("Special Containment Procedures", listOf(1)),
            Section("Description", listOf(2)),
            Section("What the cleaner saw", listOf(4)),
            Section("Addendum 0000-1", listOf(5)),
        ),
        outline(
            listOf(
                paragraph("Item #:"),
                paragraph("Special Containment Procedures:"),
                paragraph("Description:"),
                Block.Paragraph(listOf(text("More."))),
                Block.Heading(2, listOf(text("What the cleaner saw"))),
                paragraph("Addendum 0000-1:"),
            ),
        ),
    )

    @Test
    fun `a name keeps its link`() {
        val link = Span.Link("/document-x", listOf(text("Document X:")))
        assertEquals(
            listOf(Span.Link("/document-x", listOf(text("Document X")))),
            Block.Paragraph(listOf(Span.Bold(listOf(link)), text(" Words."))).named()?.title,
        )
        assertEquals(listOf(text("Description")), paragraph("Description: ").named()?.title)
    }

    @Test
    fun `a speaker's name in a log is no section`() = assertEquals(emptyList<String>(), titles(paragraph("Dr. Vale:"), paragraph("Interviewer:"), paragraph("D-0001:")))

    @Test
    fun `Item and Object Class are no sections`() = assertEquals(emptyList<String>(), titles(paragraph("Item #:"), paragraph("Object Class:")))

    @Test
    fun `a whole bold paragraph is no section, even when it starts with a known name`() = assertEquals(emptyList<String>(), titles(paragraph("Description of what was lost that night. " + "It went on. ".repeat(10))))

    @Test
    fun `finds a section inside a fold, and a fold with a known name`() = assertEquals(
        listOf(Section("Interview Log 1", listOf(0)), Section("Description", listOf(1, 1))),
        outline(
            listOf(
                fold("+ Interview Log 1", Block.Paragraph(listOf(text("a")))),
                fold("[open]", Block.Divider, paragraph("Description:")),
            ),
        ),
    )

    @Test
    fun `finds sections inside tabs, and a tab with a known name`() = assertEquals(
        listOf(Section("Addendum 1", listOf(1, 0)), Section("Description", listOf(1, 1, 1))),
        outline(
            listOf(
                Block.Divider,
                Block.Tabs(
                    listOf(
                        Tab("Addendum 1", listOf(Block.Paragraph(listOf(text("a"))))),
                        Tab("Log", listOf(Block.Divider, paragraph("Description:"))),
                    ),
                ),
            ),
        ),
    )

    @Test
    fun `separates the name from the text, without the colon`() {
        assertEquals(NamedText("Description", listOf(text("It hums."))), paragraph("Description:", " It hums.").named())
        assertEquals(NamedText("Description", listOf(text("It hums."))), paragraph("Description", ": It hums.").named())
        assertEquals(NamedText("Addendum", emptyList()), Block.Paragraph(listOf(Span.Bold(listOf(text("Addendum:"))))).named())
        assertNull(Block.Paragraph(listOf(text("Description: plain words"))).named())
    }

    @Test
    fun `keeps the links and line breaks after a name`() {
        val link = Span.Link("/scp-0001", listOf(text("SCP-0001")))
        val paragraph = Block.Paragraph(listOf(Span.Bold(listOf(text("Note:"))), Span.LineBreak, link, text(" hums")))
        assertEquals(NamedText("Note", listOf(link, text(" hums"))), paragraph.named())
    }
}
