package app.redacted.reader.archive

import app.redacted.reader.data.Opened
import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.ObjectClass.EUCLID
import app.redacted.reader.model.ObjectClass.KETER
import app.redacted.reader.model.ObjectClass.SAFE
import app.redacted.reader.model.Proposal
import org.junit.Assert.assertEquals
import org.junit.Test

class StacksTest {
    private val listed = listOf(
        ListedFile(2, "The Humming Shed"),
        ListedFile(3, "Lamp"),
        ListedFile(5, "", written = false),
        ListedFile(902, "Well", slug = "902-warning"),
    ).associateBy { it.number }

    private fun stacks(vararg opened: Pair<String, app.redacted.reader.model.ObjectClass?>) = Stacks(listed, Opened(opened.map { it.first }, opened.toMap())) { mapOf(2 to EUCLID, 902 to SAFE)[it] }

    @Test
    fun `a file has its title and the class the app came with`() = assertEquals(StackFile("scp-002", 2, "The Humming Shed", EUCLID), stacks().file(2))

    @Test
    fun `the class an opened page gave wins, none leaves the known one`() {
        assertEquals(StackFile("scp-002", 2, "The Humming Shed", KETER, opened = true), stacks("scp-002" to KETER).file(2))
        assertEquals(EUCLID, stacks("scp-002" to null).file(2).objectClass)
    }

    @Test
    fun `a number whose list isn't there yet is a file all the same`() = assertEquals(StackFile("scp-4000", 4000, "", null), stacks().file(4000))

    @Test
    fun `an unwritten number says so`() = assertEquals(false, stacks().file(5).written)

    @Test
    fun `a file behind a warning opens there and counts as opened by either address`() {
        assertEquals("902-warning", stacks().file(902).slug)
        assertEquals(true, stacks("scp-902" to KETER).file(902).opened)
        assertEquals(true, stacks("902-warning" to null).file(902).opened)
    }

    @Test
    fun `the last opened have their titles, a tale goes by its name`() = assertEquals(
        listOf(
            StackFile("a-quiet-tale", null, "A quiet tale", null, opened = true),
            StackFile("scp-003", 3, "Lamp", SAFE, opened = true),
            StackFile("scp-003-j", null, "SCP-003-J", null, opened = true),
        ),
        stacks("a-quiet-tale" to null, "scp-003" to SAFE, "scp-003-j" to null).last,
    )

    @Test
    fun `a joke has its title and its number with the letter, and is no neighbour of the file it borrows from`() {
        val stacks = Stacks(listed, Opened(listOf("scp-003-j"), mapOf("scp-003-j" to KETER)), jokes = listOf(ListedFile(3, "Lamp Lamp", slug = "scp-003-j"))) { null }
        val joke = stacks.jokes.single()
        assertEquals(StackFile("scp-003-j", null, "Lamp Lamp", KETER, opened = true), joke)
        assertEquals(listOf("003-J", "SCP-003-J", "Lamp Lamp"), listOf(joke.mark, joke.name, joke.calledToo))
        assertEquals(false, stacks.file(3).opened)
    }

    @Test
    fun `a joke that isn't on the list has no title beside its name`() = assertEquals(null, stacks().file("scp-900-j").calledToo)

    @Test
    fun `the file before and after skip unwritten numbers and stop at the ends`() {
        assertEquals("scp-006", stacks().near(4, 1)?.slug)
        assertEquals("902-warning", stacks().near(903, -1)?.slug)
        assertEquals(null, stacks().near(1, -1))
        assertEquals(null, stacks().near(9999, 1))
    }

    @Test
    fun `a file behind a warning keeps its number, title and class, whichever address is asked for`() {
        listOf("scp-902", "902-warning").forEach {
            assertEquals(StackFile(it, 902, "Well", SAFE), stacks().file(it))
        }
        assertEquals(902, stacks("902-warning" to null).last.single().number)
    }

    @Test
    fun `a file that was opened is there, whatever an older list says`() = assertEquals(true, stacks("scp-005" to KETER).file(5).written)

    @Test
    fun `a file of 001 has its number and title, and 001 counts as opened with it`() {
        val list = listOf(Proposal("lamp-duty", "Lamp Duty", "Dr. Lamp", 0), Proposal("shed", "Shed", "B. Shed", 1))
        val stacks = Stacks(emptyMap(), Opened(listOf("lamp-duty"), mapOf("lamp-duty" to null)), list) { null }
        val file = stacks.file("lamp-duty")
        assertEquals(listOf("lamp-duty", 1, "Lamp Duty", true), listOf(file.slug, file.number, file.title, file.opened))
        assertEquals("001" to "SCP-001", file.mark to file.name)
        assertEquals(false, stacks.file("shed").opened)
        assertEquals(true, stacks.file(1).opened)
        assertEquals("scp-001", stacks.file(1).slug)
        assertEquals("3000-J" to "SCP-3000-J", stacks.file("scp-3000-j").let { it.mark to it.name })
        assertEquals(null to "A quiet tale", stacks.file("a-quiet-tale").let { it.mark to it.name })
    }
}
