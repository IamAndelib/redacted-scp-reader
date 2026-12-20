package app.redacted.reader.reader

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BacktrackTest {
    private val backtrack = Backtrack()

    @Test
    fun `goes back jump by jump`() {
        assertFalse(backtrack.canGoBack)
        backtrack.jumped(Place(1, 0.5f))
        backtrack.jumped(Place(7, 0f))
        assertEquals(Place(7, 0f), backtrack.back())
        assertTrue(backtrack.canGoBack)
        assertEquals(Place(1, 0.5f), backtrack.back())
        assertFalse(backtrack.canGoBack)
        assertNull(backtrack.back())
    }

    @Test
    fun `keeps the last twenty`() {
        repeat(25) { backtrack.jumped(Place(it, 0f)) }
        assertEquals((24 downTo 5).toList(), generateSequence { backtrack.back()?.index }.toList())
    }

    @Test
    fun `two screens of reading end it`() {
        backtrack.jumped(Place(1, 0f))
        repeat(3) { backtrack.read(0.6f) }
        assertTrue(backtrack.canGoBack)
        backtrack.read(0.6f)
        assertFalse(backtrack.canGoBack)
    }

    @Test
    fun `turning the phone forgets neither the jumps nor how far was read`() {
        backtrack.jumped(Place(3, 0.25f, listOf("3", "3.1")))
        backtrack.read(1.8f)
        val restored = with(Backtrack.Saver) { restore(SaverScope { true }.save(backtrack)!!)!! }
        restored.read(0.3f)
        assertFalse(restored.canGoBack)
        assertEquals(Place(3, 0.25f, listOf("3", "3.1")), with(Backtrack.Saver) { restore(SaverScope { true }.save(backtrack)!!)!! }.back())
    }

    @Test
    fun `a new jump counts from the start, and looking back isn't reading on`() {
        backtrack.jumped(Place(1, 0f))
        backtrack.read(1.9f)
        backtrack.jumped(Place(2, 0f))
        backtrack.read(1.9f)
        assertTrue(backtrack.canGoBack)
        backtrack.read(-1f)
        backtrack.read(1f)
        assertTrue(backtrack.canGoBack)
        backtrack.read(0.2f)
        assertFalse(backtrack.canGoBack)
    }
}
