package app.redacted.reader.data

import app.redacted.reader.model.Credit
import app.redacted.reader.model.CreditRole
import app.redacted.reader.model.ObjectClass

/**
 * What the app knows about files before it has read them, from two lists that come with it: the class of each numbered
 * file, and the authors of pages that don't name theirs. `docs/architecture.md` says where the lists come from. The first
 * use reads them, so it belongs in the background.
 */
class ShippedFacts internal constructor(private val read: (name: String) -> String) {
    constructor() : this({ name ->
        ShippedFacts::class.java.getResourceAsStream("/archive/$name")!!.use { it.reader().readText() }
    })

    /** A letter for each number, from 0, in lines of a hundred. */
    private val classes by lazy { read("classes.txt").filterNot(Char::isWhitespace) }

    /** A line for each credit: page, name, role. */
    private val authors by lazy {
        read("authors.tsv").lines().map { it.split('\t') }.filter { it.size == 3 }.groupBy({ it[0] }) { (_, name, role) ->
            Credit(name, CreditRole.entries.find { it.name == role } ?: CreditRole.AUTHOR)
        }
    }

    /** Null for a file without a class, or newer than the list. */
    fun classOf(number: Int): ObjectClass? = classes.getOrNull(number)?.let(LETTERS::get)

    fun authorsOf(slug: String): List<Credit> = authors[slug].orEmpty()

    private companion object {
        val LETTERS = mapOf(
            's' to ObjectClass.SAFE,
            'e' to ObjectClass.EUCLID,
            'k' to ObjectClass.KETER,
            't' to ObjectClass.THAUMIEL,
            'a' to ObjectClass.APOLLYON,
            'r' to ObjectClass.ARCHON,
            'n' to ObjectClass.NEUTRALIZED,
            'x' to ObjectClass.EXPLAINED,
            'p' to ObjectClass.PENDING,
            'o' to ObjectClass.ESOTERIC,
        )
    }
}
