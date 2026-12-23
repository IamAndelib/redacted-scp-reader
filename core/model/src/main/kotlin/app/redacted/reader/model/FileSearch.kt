package app.redacted.reader.model

import java.text.Normalizer
import kotlin.math.abs

/** What a query finds. [exact] is the address of a typed number, [readAs] the words searched for when some were corrected. */
data class Found(val exact: String? = null, val files: List<ListedFile> = emptyList(), val readAs: String? = null)

/**
 * Finds files by number, or by the words of their titles, with typing mistakes forgiven. A number also leads to the [jokes]
 * that begin with it. The [claims] to the number 001 are found by their words only: there are too many of them.
 */
class FileSearch(files: Collection<ListedFile>, jokes: Collection<ListedFile> = emptyList(), claims: Collection<ListedFile> = emptyList()) {
    private class Title(val file: ListedFile) {
        val words = words(file.title)
        val bare = words.withoutArticles()
    }

    private val byNumber = files.associateBy { it.number }

    /** A joke comes after the file whose number it borrows. */
    private val written = (files + jokes).filter { it.written }.sortedBy { it.number }

    /** The titles that have a word, by that word. */
    private val titles: Map<String, List<Title>> = buildMap<String, MutableList<Title>> {
        (written + claims).map(::Title).forEach { title -> title.words.toSet().forEach { getOrPut(it, ::mutableListOf) += title } }
    }

    fun find(query: String): Found =
        slugFor(query)?.let { byNumber(query, it) } ?: byWords(words(query.take(LONGEST)).withoutArticles().take(MOST_WORDS))

    private fun byNumber(query: String, slug: String): Found {
        val number = fileNumber(slug)?.toIntOrNull() ?: return Found(slug)
        // The digits as they were typed: 17 leads to 170 and 1700, 01 to 010.
        val typed = query.filter(Char::isDigit)
        // There is no file 000.
        val exact = if (number == 0) null else byNumber[number]?.slug ?: slugOf(number)
        val begun = written.filter { it.slug != exact && numberText(it.number).startsWith(typed) }
        return Found(exact, begun.take(MOST))
    }

    /** [typed] comes without articles: "the" is easily added or forgotten. */
    private fun byWords(typed: List<String>): Found {
        if (typed.isEmpty()) return Found()
        val files = having(typed)
        if (files.isNotEmpty()) return Found(files = files)
        val read = corrected(typed) ?: return Found()
        return Found(files = having(read), readAs = read.joinToString(" "))
    }

    /** The words of the title that takes the fewest corrections in all; between equals, the one with the least besides. */
    private fun corrected(typed: List<String>): List<String>? {
        val near = typed.map { near(it, alone = typed.size == 1) }
        val readings = near.minBy { it.size }.keys.flatMap { titles[it].orEmpty() }.distinct().mapNotNull { title ->
            val words = near.map { words -> title.words.filter { it in words }.minByOrNull(words::getValue) ?: return@mapNotNull null }
            title to words
        }
        return readings.minWithOrNull(
            compareBy(
                { (_, words) -> words.indices.sumOf { near[it].getValue(words[it]) } },
                { (_, words) -> words.indices.count { words[it][0] != typed[it][0] } },
                { (title, _) -> title.bare.size },
                { (title, _) -> title.file.number },
            ),
        )?.second
    }

    /** The words of the titles that [typed] may stand for, each with its number of mistakes. */
    private fun near(typed: String, alone: Boolean): Map<String, Int> {
        val most = mistakesAllowed(typed, alone)
        return buildMap { titles.keys.forEach { word -> mistakes(typed, word, most)?.let { put(word, it) } } }
    }

    /** The files whose titles have all these words; the last word may be the beginning of one. */
    private fun having(words: List<String>): List<ListedFile> {
        val last = words.last()
        val whole = words.dropLast(1)
        val candidates = whole.map { titles[it].orEmpty() }.minByOrNull { it.size } ?: beginning(last)
        val bare = words.withoutArticles()
        return candidates.filter { title -> title.words.containsAll(whole) && title.words.any { it.startsWith(last) } }
            .sortedWith(compareBy({ it.bare != bare }, { last !in it.words }, { !it.bare.beginsWith(bare) }, { it.file.number }))
            .take(MOST).map { it.file }
    }

    private fun beginning(start: String) = titles.filterKeys { it.startsWith(start) }.values.flatten().distinct()

    private companion object {
        const val LONGEST = 100
        const val MOST_WORDS = 8
        const val MOST = 50
    }
}

private val Marks = Regex("""\p{M}+|['’ʼ]""")
private val Word = Regex("""[\p{L}\p{N}]+""")
private val Articles = setOf("the", "a", "an")

private fun words(text: String): List<String> =
    Word.findAll(Normalizer.normalize(text, Normalizer.Form.NFD).replace(Marks, "").lowercase()).map { it.value }.toList()

/** A title of nothing but articles keeps them. */
private fun List<String>.withoutArticles() = filterNot { it in Articles }.ifEmpty { this }

private fun List<String>.beginsWith(words: List<String>) =
    size >= words.size && take(words.size - 1) == words.dropLast(1) && get(words.lastIndex).startsWith(words.last())

/** A word of three letters is near too many others, unless the words beside it narrow them down. */
private fun mistakesAllowed(word: String, alone: Boolean) = when {
    word.length < 3 -> 0
    word.length == 3 && alone -> 0
    word.length < 6 -> 1
    else -> 2
}

/** How many letters are wrong, missing or too many; two swapped neighbours count once. Null for more than [most]. */
private fun mistakes(typed: String, word: String, most: Int): Int? {
    if (abs(typed.length - word.length) > most) return null
    var before = IntArray(0)
    var last = IntArray(word.length + 1) { it }
    for (i in 1..typed.length) {
        val row = IntArray(word.length + 1)
        row[0] = i
        for (j in 1..word.length) {
            val wrong = last[j - 1] + if (typed[i - 1] == word[j - 1]) 0 else 1
            row[j] = minOf(wrong, last[j] + 1, row[j - 1] + 1)
            val swapped = i > 1 && j > 1 && typed[i - 1] == word[j - 2] && typed[i - 2] == word[j - 1]
            if (swapped) row[j] = minOf(row[j], before[j - 2] + 1)
        }
        before = last
        last = row
    }
    return last[word.length].takeIf { it <= most }
}
