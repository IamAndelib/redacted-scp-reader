package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.measureTime

/** The titles are made up. */
class FileSearchTest {
    private val search = FileSearch(
        listOf(
            ListedFile(17, "The Lantern Keeper's Boat"),
            ListedFile(40, "Boat"),
            ListedFile(41, "A Boat of Glass"),
            ListedFile(52, "The Glass Boat"),
            ListedFile(171, "Ticket Collector"),
            ListedFile(172, "The Tickle Beast"),
            ListedFile(173, "The Orchard - Reissued"),
            ListedFile(174, "Old Orchard"),
            ListedFile(175, "Orchardist"),
            ListedFile(1730, "Ice Fair"),
            ListedFile(1731, "", written = false),
            ListedFile(2001, "Café \"Zero\""),
        ),
    )

    private fun numbers(query: String) = search.find(query).files.map { it.number }

    @Test
    fun `a number opens its file, however it is typed`() {
        listOf("173", "scp 173", "SCP-173", " 0173 ").forEach { assertEquals(it, "scp-173", search.find(it).exact) }
        assertEquals("scp-002", search.find("2").exact)
        assertEquals("scp-1730-j", search.find("1730-J").exact)
    }

    @Test
    fun `a number opens where the wiki's list leads`() {
        val search = FileSearch(listOf(ListedFile(902, "Well", slug = "902-warning")))
        assertEquals("902-warning", search.find("902").exact)
    }

    @Test
    fun `a number lists the written files that begin with it`() {
        assertEquals(listOf(1730), numbers("173"))
        assertEquals(listOf(171, 172, 173, 174, 175, 1730), numbers("17"))
        assertEquals(emptyList<Int>(), numbers("1730-J"))
    }

    @Test
    fun `whole titles, then titles that begin so, then the others by number`() = assertEquals(listOf(40, 41, 17, 52), numbers("boat"))

    @Test
    fun `articles don't count for the beginning`() = assertEquals(listOf(173, 174), numbers("orchard").take(2))

    @Test
    fun `the last word may be unfinished, whole words first`() {
        assertEquals(listOf(173, 174, 175), numbers("orchard"))
        assertEquals(listOf(173, 175, 174), numbers("orch"))
        assertEquals(emptyList<Int>(), numbers("orch old"))
    }

    @Test
    fun `every word must be in the title, in any order`() {
        assertEquals(listOf(52, 41), numbers("glass boat"))
        assertEquals(listOf(41, 52), numbers("boat glass"))
    }

    @Test
    fun `accents, case and apostrophes don't matter`() {
        assertEquals(listOf(2001), numbers("cafe zero"))
        assertEquals(listOf(17), numbers("LANTERN keepers"))
        assertEquals(listOf(17), numbers("keeper’s boat"))
    }

    @Test
    fun `a typing mistake is corrected and said`() {
        assertEquals(Found(files = listOf(ListedFile(17, "The Lantern Keeper's Boat")), readAs = "lantern"), search.find("lanturn"))
        assertNull(search.find("lantern").readAs)
        assertEquals(listOf(173, 174, 175), numbers("orhcard"))
    }

    @Test
    fun `the likeliest correction that finds something wins`() {
        // "ticket" is as near as "tickle", but no title has it beside "beast".
        assertEquals(listOf(172), numbers("tickel beast"))
        assertEquals("tickle beast", search.find("tickel beast").readAs)
    }

    @Test
    fun `short words are taken as they are`() {
        assertEquals(emptyList<Int>(), numbers("icy"))
        assertEquals("one mistake under six letters", listOf(40, 41, 17, 52), numbers("boet"))
        assertEquals("not two", emptyList<Int>(), numbers("boett"))
    }

    @Test
    fun `odd queries find nothing and break nothing`() {
        listOf("", "   ", "!?", "\"", "\u202Eabc", "重", "a".repeat(200), "x ".repeat(200), "99999999999999999999").forEach {
            assertEquals(it.take(20), emptyList<ListedFile>(), search.find(it).files)
        }
        assertEquals(Found(), FileSearch(emptyList()).find("boat"))
    }

    @Test
    fun `ten thousand titles are searched within a blink`() {
        val words = (0 until 10_000).map { n -> (0..4).map { 'a' + (n * 7 + n / 26 * it + it * 11) % 26 }.joinToString("") }
        val large = FileSearch((1..9999).map { ListedFile(it, "The ${words[it]} of ${words[(it * 31) % 10_000]} ${words[it / 3]}") })
        large.find("warm up")
        listOf("the", "qwertz asdfgh yxcvbn", "a", "${words[5000]}x ${words[70]}", "z".repeat(200)).forEach { query ->
            // The fastest of three: a busy machine can hold up one, slow code holds up all.
            val took = (1..3).minOf { measureTime { assertTrue(large.find(query).files.size <= 50) } }
            assertTrue("$query took $took", took.inWholeMilliseconds < 300)
        }
    }

    @Test
    fun `zeros typed first count as digits, and there is no file 000`() {
        assertEquals("scp-017", search.find("017").exact)
        assertEquals(listOf(17), numbers("01"))
        assertEquals(Found(), search.find("000"))
        assertEquals(listOf(17, 40, 41, 52), numbers("0").take(4))
    }

    @Test
    fun `a wrong letter in a word of three is forgiven beside other words, not alone`() {
        assertEquals(listOf(1730), numbers("the ise fair"))
        assertEquals(emptyList<Int>(), numbers("ixe"))
    }

    @Test
    fun `the right word is found however many others are as near`() {
        val others = ('a'..'z').filter { it != 'o' }.mapIndexed { i, letter -> ListedFile(3000 + i, "B${letter}x of Nails") }
        val search = FileSearch(others + ListedFile(3100, "Box of Rain"))
        assertEquals(Found(files = listOf(ListedFile(3100, "Box of Rain")), readAs = "box rain"), search.find("b0x rain"))
    }

    @Test
    fun `an article too many doesn't matter`() = assertEquals(listOf(1730), numbers("the ice fair"))

    @Test
    fun `a joke comes after the file whose number it borrows, claims to 001 only by their words`() {
        val search = FileSearch(
            listOf(ListedFile(1, "Awaiting"), ListedFile(17, "Boat"), ListedFile(170, "Shed")),
            jokes = listOf(ListedFile(17, "Boat Boat", slug = "scp-017-j"), ListedFile(170, "Shed Shed", slug = "scp-170-j")),
            claims = listOf(ListedFile(1, "The First Boat", slug = "first-boat")),
        )
        fun slugs(query: String) = search.find(query).files.map { it.slug }
        assertEquals(listOf("scp-170", "scp-170-j"), slugs("17"))
        assertEquals(listOf("scp-017-j"), slugs("017"))
        assertEquals(listOf("scp-017", "scp-017-j", "first-boat"), slugs("boat").sortedBy { it != "scp-017" }.sortedBy { it == "first-boat" })
        assertEquals(emptyList<String>(), slugs("001"))
    }
}
