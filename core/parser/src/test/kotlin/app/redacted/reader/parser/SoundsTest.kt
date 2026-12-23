package app.redacted.reader.parser

import app.redacted.reader.model.Block
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The players the wiki's authors put into frames; their forms are the wiki's, the names made up. */
class SoundsTest {
    private val address = "/scp-0000/html/63d4a27-42509"
    private val hum = "https://scp-wiki.wdfiles.com/local--files/scp-0000/hum.mp3"
    private val page = """<div id="page-content"><div class="audio"><iframe src="$address" class="html-block-iframe"></iframe></div>
        <iframe src="//interwiki.example.org/frame.html"></iframe></div>"""

    private fun plain(source: String, beside: String = "") = """<html><body> <audio preload="metadata" controls {${'$'}autoplay}> <source src="$source"> </audio> $beside</body></html>"""

    @Test
    fun `the wiki's two players give their sound`() {
        assertEquals(hum, soundIn(plain(hum)))
        val drawn = """<html><head><style>.player{color:red}</style></head><body><div class="player-wrapper"><audio-player file="$hum">
            </audio-player></div><script>const template = `<div>Play</div>`</script></body></html>"""
        assertEquals(hum, soundIn(drawn))
    }

    @Test
    fun `a sound is only fetched encrypted`() = assertEquals(hum, soundIn(plain(hum.replace("https:", "http:"))))

    @Test
    fun `a frame with more than a player is not only a sound`() {
        listOf("<p>The lamp answers.</p>", "<img src=\"lamp.png\">", plain(hum), "<button></button>").forEach { assertNull(it, soundIn(plain(hum, it))) }
        assertNull(soundIn("<html><body><script>play()</script></body></html>"))
        assertNull(soundIn(plain("")))
    }

    @Test
    fun `what a player plays is a sound, whatever its name ends with`() {
        assertEquals("https://sounds.example.org/night.mpga", soundIn(plain("http://sounds.example.org/night.mpga")))
        assertEquals("https://sounds.example.org/files/Night", soundIn(plain("https://sounds.example.org/files/Night")))
    }

    @Test
    fun `only the author's own frames are looked into`() = assertEquals(setOf(address), ownFrames(page))

    @Test
    fun `a frame whose sound is known is a sound, where it stands`() {
        val odd = "$hum?a=1&b=\"2\""
        val known = withSounds(page, mapOf(address to odd))
        assertEquals(mapOf(address to odd), knownSounds(known))
        assertEquals(known, withSounds(known, mapOf(address to "another")))
        assertEquals(Block.Sound(odd, address), WikidotParser().parse(known).first())
    }

    @Test
    fun `any other frame can be found in the original by its address`() {
        assertEquals(address, (WikidotParser().parse(page).first() as Block.Unsupported).hint)
    }
}
