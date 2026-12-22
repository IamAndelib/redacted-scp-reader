package app.redacted.reader.data

import app.redacted.reader.model.ReadingMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class KeptMarksTest {
    @get:Rule
    val temporary = TemporaryFolder()
    private val folder get() = File(temporary.root, "places")
    private val marks by lazy { KeptMarks { folder } }

    private fun mark(block: Int) = ReadingMark(listOf(block), 0.5f, "the lamp burned until morning", 0.3f, 7)

    @Test
    fun `each file has a place of its own, the last one`() {
        marks.write("scp-2", mark(1))
        marks.write("scp-2", mark(4))
        marks.write("scp-3", mark(2))
        val restarted = KeptMarks { folder }
        assertEquals(mark(4), restarted.read("scp-2"))
        assertEquals(mark(2), restarted.read("scp-3"))
        assertNull(restarted.read("scp-4"))
    }

    @Test
    fun `a finished file has none, and all can be forgotten`() {
        listOf("scp-2", "scp-3").forEach { marks.write(it, mark(1)) }
        marks.write("scp-2", null)
        assertNull(marks.read("scp-2"))
        marks.forgetAll()
        assertNull(marks.read("scp-3"))
    }

    @Test
    fun `a stop halfway leaves the place before`() {
        marks.write("scp-2", mark(1))
        File(folder, "scp-2.json.new").writeText(mark(2).toJson().take(20))
        assertEquals(mark(1), marks.read("scp-2"))
        File(folder, "scp-2.json").writeText("{")
        assertNull(marks.read("scp-2"))
        marks.write("scp-2", mark(3))
        assertEquals(mark(3), marks.read("scp-2"))
    }

    @Test
    fun `nothing is written where it can't be, or outside the folder`() {
        marks.write("../scp-2", mark(1))
        assertEquals(emptyList<String>(), temporary.root.walk().filter { it.isFile }.map { it.name }.toList())
        val blocked = temporary.newFile("blocked")
        KeptMarks { blocked }.run {
            write("scp-2", mark(1))
            assertNull(read("scp-2"))
        }
    }
}
