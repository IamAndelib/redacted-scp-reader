package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PartsTest {
    private fun words(text: String) = Block.Paragraph(listOf(Span.Text(text)))

    private fun hidden(hint: String) = Block.Unsupported("<x>", hint)

    private val file = listOf(words("a"), hidden("one"), Block.Part(2, 3), words("b"), Block.Quote(listOf(hidden("two"))), Block.Part(3, 3, missing = true))

    @Test
    fun `finds where a part begins`() {
        assertEquals(listOf(0, 2, null, null), (0..3).map { file.startOfPart(it) })
        assertNull("no parts, no beginning", listOf(words("a")).startOfPart(0))
    }

    @Test
    fun `knows on which of the wiki's pages a withheld part is`() {
        assertEquals(PageOfPart(0, listOf("one")), pageWith("one", file))
        assertEquals(PageOfPart(1, listOf("two")), pageWith("two", file))
        assertEquals(PageOfPart(0, listOf("one")), pageWith(null, file))
        assertEquals("https://scpwiki.com/scp-0000/offset/1", sourceUrl("scp-0000", part = 1))
        assertEquals("https://scpwiki.com/scp-0000", sourceUrl("scp-0000"))
    }

    @Test
    fun `finds the sounds of every part, also inside a quote`() {
        val (hum, knock) = listOf("hum", "knock").map { Block.Sound("https://sounds.example.org/$it.mp3", "/scp-0000/html/$it") }
        assertEquals(listOf(hum, knock), framedSounds(listOf(words("a"), hum, Block.Part(2, 2), Block.Quote(listOf(knock)))))
    }

    @Test
    fun `reads which part a link leads to`() {
        assertEquals(2, partLinked("/scp-0000/offset/2", "scp-0000"))
        assertEquals(0, partLinked("http://www.scpwiki.com/SCP-0000/offset/0", "scp-0000"))
        for (other in listOf("/scp-0001/offset/2", "/scp-0000", "/scp-0000/offset/x", "https://example.com/scp-0000/offset/2", "a b", "#offset")) {
            assertNull(other, partLinked(other, "scp-0000"))
        }
    }
}
