package app.redacted.reader.model

import java.text.Normalizer
import kotlin.math.abs

/** What a query finds. [exact] is the address of a typed number, [readAs] the words searched for when some were corrected. */
data class Found(val exact: String? = null, val files: List<ListedFile> = emptyList(), val readAs: String? = null)

/** Finds files by number, or by the words of their titles, with typing mistakes forgiven. */
class FileSearch(files: Collection<ListedFile>) {
    private class Title(val file: ListedFile) {
        val words = words(file.title)
        val bare = words.withoutArticles()
    }

    private val byNumber = files.associateBy { it.number }
    private val written = files.filter { it.written }.sortedBy { it.number }

    /** The titles that have a word, by that word. */
    private val titles: Map<String, List<Title>> = buildMap<String, MutableList<Title>> {
        written.map(::Title).forEach { title -> title.words.toSet().forEach { getOrPut(it, ::mutableListOf) += title } }
    }

    fun find(query: String): Found = slugFor(query)?.let { byNumber(query, it) } ?: byWords(words(query.take(LONGEST)).take(MOST_WORDS))

    private fun byNumber(query: String, slug: String): Found {
        val number = fileNumber(slug)?.toIntOrNull() ?: return Found(slug)
        // The digits as they were typed: 17 leads to 170 and 1700, 01 to 010.
        val typed = query.filter(Char::isDigit)
        val begun = written.filter { it.number != number && numberText(it.number).startsWith(typed) }
        // There is no file 000.
        val exact = if (number == 0) null else byNumber[number]?.slug ?: slugOf(number)
        return Found(exact, begun.take(MOST))
    }

    private fun byWords(typed: List<String>): Found {
        if (typed.isEmpty()) return Found()
        val readings = typed.mapIndexed { index, word -> if (isKnown(word, last = index == typed.lastIndex)) listOf(word) else near(word) }
        if (readings.any { it.isEmpty() }) return Found()
        likeliest(readings).take(MOST_READINGS).forEach { words ->
            val files = having(words)
            if (files.isNotEmpty()) return Found(files = files, readAs = words.joinToString(" ").takeIf { words != typed })
        }
        return Found()
    }

    private fun isKnown(word: String, last: Boolean) = word in titles || (last && titles.keys.any { it.startsWith(word) })

    /** The words of the titles that [typed] may stand for, the likeliest first. */
    private fun near(typed: String): List<String> {
        val most = mistakesAllowed(typed)
        if (most == 0) return emptyList()
        return titles.keys.mapNotNull { word -> mistakes(typed, word, most)?.let { word to it } }
            .sortedWith(compareBy({ it.second }, { it.first[0] != typed[0] }, { -titles.getValue(it.first).size }, { it.first }))
            .take(MOST_NEAR).map { it.first }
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
        const val MOST_NEAR = 8
        const val MOST_READINGS = 64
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

/** One word of each list, the combinations of the likeliest words first. */
private fun likeliest(readings: List<List<String>>): Sequence<List<String>> =
    (0..readings.sumOf { it.lastIndex }).asSequence().flatMap { withRanks(readings, it) }

private fun withRanks(readings: List<List<String>>, sum: Int): Sequence<List<String>> {
    if (readings.isEmpty()) return if (sum == 0) sequenceOf(emptyList()) else emptySequence()
    val (first, rest) = readings.first() to readings.drop(1)
    return (0..minOf(sum, first.lastIndex)).asSequence().flatMap { rank -> withRanks(rest, sum - rank).map { listOf(first[rank]) + it } }
}

private fun mistakesAllowed(word: String) = when {
    word.length < 4 -> 0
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
