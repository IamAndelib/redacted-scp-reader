package app.redacted.reader.model

/** Every word of a log, as the page has it: its title, fields, speakers, lines and markers. */
fun Block.Log.plainText(): String = buildList {
    title?.let(::add)
    fields.forEach { add(it.label); add(it.spans.plainText()) }
    lines.forEach { line ->
        when (line) {
            is LogLine.Said -> { if (!line.continued) add(line.speaker); add(line.spans.plainText()) }
            is LogLine.Action -> add(line.spans.plainText())
            is LogLine.Marker -> add(line.text)
        }
    }
}.joinToString(" ")
