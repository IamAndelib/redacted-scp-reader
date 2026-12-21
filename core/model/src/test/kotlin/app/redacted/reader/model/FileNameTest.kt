package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FileNameTest {
    @Test
    fun `a file is known by its number`() = mapOf(
        "scp-173" to "173",
        "scp-001" to "001",
        "scp-3000-j" to "3000-J",
        "scp-8900-ex" to "8900-EX",
        "taboo" to null,
        "scp-series" to null,
        "experiment-log-914" to null,
    ).forEach { (slug, number) -> assertEquals(slug, number, fileNumber(slug)) }

    @Test
    fun `or by the name in its address`() = mapOf(
        "scp-173" to "SCP-173",
        "taboo" to "Taboo",
        "experiment-log-914" to "Experiment log 914",
    ).forEach { (slug, name) -> assertEquals(name, fileName(slug)) }

    @Test
    fun `finds pictures wherever they are`() {
        fun image(name: String) = Block.Image(name)
        val blocks =
            listOf(
                image("a"),
                Block.Quote(listOf(Block.Collapsible("x", "y", listOf(image("b"))))),
                Block.ListBlock(false, listOf(listOf(image("c")))),
            )
        assertEquals(listOf("a", "b", "c"), pictures(blocks).map { it.src })
    }

    @Test
    fun `the file after and before is a step away`() {
        assertEquals(1, steps("scp-173", "scp-174"))
        assertEquals(-1, steps("scp-1000", "scp-999"))
        assertEquals(-1, steps("scp-010", "scp-009"))
        assertEquals(828, steps("scp-173", "scp-1001"))
    }

    @Test
    fun `pages with a name or a suffix aren't counted`() {
        assertEquals(null, steps("scp-173", "the-sculpture"))
        assertEquals(null, steps("scp-3000-j", "scp-3001"))
        assertEquals(null, steps("scp-173", "scp-174-ex"))
    }
}
