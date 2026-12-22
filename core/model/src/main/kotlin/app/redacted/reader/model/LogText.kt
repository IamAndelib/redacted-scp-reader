package app.redacted.reader.model

/** Every word of a log, as the page has it: its title, fields, speakers, lines and markers. */
internal fun Block.Log.words(): String = buildList {
    title?.let(::add)
    fields.forEach {
        add(it.label)
        add(it.spans.plainText())
    }
    lines.forEach { line ->
        when (line) {
            is LogLine.Said -> {
                if (!line.continued) add(line.speaker)
                add(line.spans.plainText())
            }

            is LogLine.Action -> add(line.spans.plainText())

            is LogLine.Marker -> add(line.text)
        }
    }
}.joinToString(" ")

/** The words of a clipping's head: paper, line under it, dateline and headlines. Its story is in [Block.Clipping.body]. */
fun Block.Clipping.headText(): String = (listOf(masthead, subtitle) + dateline + headlines).joinToString(" ") { it.plainText() }
