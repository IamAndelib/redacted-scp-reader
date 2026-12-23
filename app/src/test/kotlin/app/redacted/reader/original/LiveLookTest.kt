package app.redacted.reader.original

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveLookTest {
    private fun fit(answer: String) = LiveLook.of(answer)?.fit

    @Test
    fun `a drawing narrower than its frame gets a page as wide as itself, its margins on both sides`() = assertEquals(316, fit("[371,8,308,300,241]"))

    @Test
    fun `a drawing as wide as its frame, or wider, stays as it is`() {
        assertNull(fit("[371,0,371,371,500]"))
        assertNull(fit("[371,8,363,355,500]"))
        assertNull(fit("[371,0,645,640,500]"))
    }

    @Test
    fun `a few words or a button are not blown up`() = assertNull(fit("[371,8,144,100,60]"))

    @Test
    fun `a page that isn't there yet says nothing`() {
        listOf("null", "", "[0,0,0,0,0]", "[371,8]").forEach { assertNull(it, LiveLook.of(it)) }
    }
}
