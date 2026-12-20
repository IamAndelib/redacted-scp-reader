package app.redacted.reader.designsystem

import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.Scheme
import org.junit.Assert.assertEquals
import org.junit.Test

class ClassColorsTest {
    @Test
    fun `every class has a color of its own`() {
        assertEquals(ObjectClass.entries.size, ObjectClass.entries.map { it.fill }.toSet().size)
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
