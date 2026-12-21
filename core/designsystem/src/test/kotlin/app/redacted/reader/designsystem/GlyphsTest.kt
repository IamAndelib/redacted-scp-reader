package app.redacted.reader.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

class GlyphsTest {
    private val fonts = File("src/main/res/font").listFiles { file -> file.name.startsWith("interface") }.orEmpty()

    @Test
    fun `the interface font comes in four weights`() {
        assertEquals(
            listOf("interface_bold.ttf", "interface_medium.ttf", "interface_regular.ttf", "interface_semibold.ttf"),
            fonts.map {
                it.name
            }.sorted(),
        )
    }

    @Test
    fun `every icon is in every weight of the interface font`() {
        assertTrue(Glyphs.all.isNotEmpty())
        for (font in fonts) {
            val drawn = characters(font.readBytes())
            val missing = Glyphs.all.filterValues { it.codePointAt(0) !in drawn }.keys
            assertTrue("${font.name} lacks $missing", missing.isEmpty())
        }
    }

    @Test
    fun `every icon is one character`() {
        Glyphs.all.forEach { (name, glyph) -> assertEquals(name, 1, glyph.codePointCount(0, glyph.length)) }
    }

    /** The characters a TrueType file draws, from its cmap table (formats 4 and 12). */
    private fun characters(bytes: ByteArray): Set<Int> {
        val data = ByteBuffer.wrap(bytes)
        val tables = data.getShort(4).toInt() and 0xFFFF
        val cmap = (0 until tables).map { 12 + it * 16 }.first { String(bytes, it, 4) == "cmap" }.let { data.getInt(it + 8) }
        val found = mutableSetOf<Int>()
        repeat(data.getShort(cmap + 2).toInt() and 0xFFFF) { index ->
            val at = cmap + data.getInt(cmap + 4 + index * 8 + 4)
            when (data.getShort(at).toInt()) {
                4 -> {
                    val segments = (data.getShort(at + 6).toInt() and 0xFFFF) / 2
                    repeat(segments) { s ->
                        val end = data.getShort(at + 14 + s * 2).toInt() and 0xFFFF
                        val start = data.getShort(at + 16 + segments * 2 + s * 2).toInt() and 0xFFFF
                        if (start != 0xFFFF) found += start..end
                    }
                }

                12 -> repeat(data.getInt(at + 12)) { g ->
                    found += data.getInt(at + 16 + g * 12)..data.getInt(at + 20 + g * 12)
                }
            }
        }
        return found
    }
}
