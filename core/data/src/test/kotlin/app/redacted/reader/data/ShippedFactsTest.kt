package app.redacted.reader.data

import app.redacted.reader.model.Credit
import app.redacted.reader.model.CreditRole
import app.redacted.reader.model.ObjectClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShippedFactsTest {
    private val facts = ShippedFacts { name ->
        if (name == "classes.txt") "-sek\ntarn\nxpo?\n" else "scp-002\tMara Vale\tAUTHOR\nscp-002\tIno\tREWRITE\na-tale\tIno\tHOLOGRAM\n"
    }

    @Test
    fun `each letter gives its class`() {
        val classes = listOf("SAFE", "EUCLID", "KETER", "THAUMIEL", "APOLLYON", "ARCHON", "NEUTRALIZED", "EXPLAINED", "PENDING", "ESOTERIC")
        assertEquals(classes, (1..10).map { facts.classOf(it)?.name })
    }

    @Test
    fun `no class for no letter, one this version doesn't know, or a number past the end`() {
        listOf(-1, 0, 11, 12, 99_999).forEach { assertNull("$it", facts.classOf(it)) }
    }

    @Test
    fun `an unnamed page has its authors, with what they did`() {
        assertEquals(listOf(Credit("Mara Vale"), Credit("Ino", CreditRole.REWRITE)), facts.authorsOf("scp-002"))
        assertEquals(listOf(Credit("Ino")), facts.authorsOf("a-tale"))
        assertEquals(emptyList<Credit>(), facts.authorsOf("scp-003"))
    }

    @Test
    fun `the lists in the app can be read`() {
        val shipped = ShippedFacts()
        assertEquals(ObjectClass.EUCLID, shipped.classOf(173))
        assertTrue((1..9999).count { shipped.classOf(it) != null } > 9_700)
        assertTrue(shipped.authorsOf("scp-364").isNotEmpty())
    }
}
