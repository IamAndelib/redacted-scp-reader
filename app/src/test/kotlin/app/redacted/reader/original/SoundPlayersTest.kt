package app.redacted.reader.original

import app.redacted.reader.model.Block
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundPlayersTest {
    private val hum = Block.Sound("https://scp-wiki.wdfiles.com/local--files/scp-0000/hum.mp3", "/scp-0000/html/1")

    @Test
    fun `a sound the reader knows gets a player in its frame's place`() {
        val script = playersScript(listOf(hum))
        assertTrue(script, script.contains("{\"${hum.frame}\":\"${hum.url}\"}"))
        assertTrue(script, script.contains("a.preload='none'"))
    }

    @Test
    fun `a sound from anywhere else never loads on the wiki's page`() {
        val elsewhere = Block.Sound("https://sounds.example.org/hum.mp3", "/scp-0000/html/2")
        assertEquals("", playersScript(listOf(elsewhere)))
        assertFalse("example.org" in playersScript(listOf(hum, elsewhere)))
    }
}
