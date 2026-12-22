package app.redacted.reader.model

import kotlinx.serialization.Serializable

/** How many series of a thousand numbers the wiki has. */
const val SERIES = 10

private const val PER_SERIES = 1000

/**
 * A numbered file as the wiki's list of its series has it. Not [written]: the number is still free. [slug] is where the
 * list leads, for a few files a warning before the file.
 */
@Serializable
data class ListedFile(val number: Int, val title: String, val written: Boolean = true, val slug: String = slugOf(number))

/** The series a number is in, counted from 0. */
fun seriesOf(number: Int): Int = number / PER_SERIES

/** The numbers of a series. The first has no 0. */
fun numbersIn(series: Int): IntRange = maxOf(1, series * PER_SERIES) until (series + 1) * PER_SERIES

/** The numbers of a series, a hundred at a time. */
fun hundredsIn(series: Int): List<IntRange> = numbersIn(series).groupBy { it / 100 }.values.map { it.first()..it.last() }

/** A number as the wiki writes it, such as 002. */
fun numberText(number: Int): String = number.toString().padStart(3, '0')

/** The address of a numbered file, such as `scp-002`. */
fun slugOf(number: Int): String = "scp-${numberText(number)}"
