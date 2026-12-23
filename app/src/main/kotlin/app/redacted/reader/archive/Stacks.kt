package app.redacted.reader.archive

import app.redacted.reader.data.Opened
import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.Proposal
import app.redacted.reader.model.SERIES
import app.redacted.reader.model.fileName
import app.redacted.reader.model.fileNumber
import app.redacted.reader.model.slugOf

/**
 * A file as the archive's screens show it. [number] is its place in the archive, null for a joke or a page that goes by a name. [site] is the other wiki it is
 * on: its [slug] is its address there, and it opens as that wiki's page.
 */
data class StackFile(
    val slug: String,
    val number: Int?,
    val title: String,
    val objectClass: ObjectClass?,
    val opened: Boolean = false,
    val written: Boolean = true,
    val site: String? = null,
    /** Who a file of 001 is by, as far as the list says it. */
    val codeName: String? = null,
)

/** Every file of the archive, put together from the wiki's lists, what was opened, and the classes the app knows. */
class Stacks(
    private val listed: Map<Int, ListedFile>,
    private val opened: Opened,
    proposals: List<Proposal> = emptyList(),
    jokes: List<ListedFile> = emptyList(),
    private val classOf: (Int) -> ObjectClass?,
) {
    /** The files opened last, newest first. */
    val last: List<StackFile> by lazy {
        opened.last.map(::file)
    }

    /** The few numbers whose list leads to an address without it. */
    private val byAddress by lazy { listed.values.filter { it.slug != slugOf(it.number) }.associate { it.slug to it.number } }

    /** The files of 001, which go by names. */
    private val claims by lazy { proposals.associateBy { it.slug } }

    private val jokeTitles by lazy { jokes.associate { it.slug to it.title } }

    /** The joke files with a number, by number. */
    val jokes: List<StackFile> by lazy { jokes.map { file(it.slug) } }

    /** Any page of the wiki, by its address, or one of another wiki by its address there. */
    fun file(slug: String): StackFile {
        if ('/' in
            slug
        ) {
            return StackFile(slug, null, fileName(slug.substringAfter('/')), null, opened = true, site = slug.substringBefore('/'))
        }
        claims[slug]?.let {
            return StackFile(slug, ONE, it.title, opened.classes[slug], opened = slug in opened.classes, codeName = it.codeName)
        }
        val number = fileNumber(slug)?.toIntOrNull() ?: byAddress[slug]
        return number?.let { file(it).copy(slug = slug) }
            ?: StackFile(slug, null, jokeTitles[slug] ?: fileName(slug), opened.classes[slug], opened = slug in opened.classes)
    }

    /** The nearest written file [step] numbers on, or null at the end of the archive. */
    fun near(number: Int, step: Int): StackFile? =
        generateSequence(number + step) { it + step }.takeWhile { it in 1 until SERIES * 1000 }.map(::file).firstOrNull { it.written }

    fun file(number: Int): StackFile {
        val file = listed[number]
        // A file behind a warning has two addresses: the list leads to the warning, that to the file.
        val slugs = setOf(slugOf(number), file?.slug ?: slugOf(number))
        val isOpened = slugs.any { it in opened.classes } || (number == ONE && claims.keys.any { it in opened.classes })
        return StackFile(
            slug = slugs.last(),
            number = number,
            title = file?.title.orEmpty(),
            objectClass = slugs.firstNotNullOfOrNull { opened.classes[it] } ?: classOf(number),
            opened = isOpened,
            // A file that could be opened is there, whatever an older list says.
            written = isOpened || file?.written != false,
        )
    }

    internal companion object {
        /** The number that is many files. */
        const val ONE = 1
    }
}
