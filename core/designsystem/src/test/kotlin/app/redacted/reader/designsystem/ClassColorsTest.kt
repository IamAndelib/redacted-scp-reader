package app.redacted.reader.designsystem

import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.Scheme
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassColorsTest {
    @Test
    fun `every class has a color of its own`() {
        assertEquals(ObjectClass.entries.size, ObjectClass.entries.map { it.fill }.toSet().size)
    }

    @Test
    fun `every class has a symbol of its own`() {
        assertEquals(ObjectClass.entries.size, ObjectClass.entries.map { it.symbol }.toSet().size)
    }

    @Test
    fun `a folder's back is darker than its front`() = ObjectClass.entries.forEach {
        assertTrue("$it", it.back.luminance() < it.fill.luminance() / 2)
    }

    @Test
    fun `text on a class color is readable`() =
        ObjectClass.entries.forEach { assertReadable("$it", OnClassColor, it.fill) }

    @Test
    fun `text in a class color is readable in every scheme`() = Scheme.entries.forEach { scheme ->
        listOf(true, false).forEach { dark ->
            ObjectClass.entries.forEach {
                assertReadable("$it in $scheme, dark $dark", it.ink(scheme, dark), scheme.colors(dark).surface)
            }
        }
    }
}
