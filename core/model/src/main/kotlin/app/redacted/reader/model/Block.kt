package app.redacted.reader.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A piece of an article, from top to bottom. The reader draws these instead of the wiki's HTML. */
@Serializable
sealed interface Block {
    @Serializable
    @SerialName("heading")
    data class Heading(val level: Int, val spans: List<Span>) : Block

    @Serializable
    @SerialName("paragraph")
    data class Paragraph(val spans: List<Span>) : Block

    @Serializable
    @SerialName("image")
    data class Image(
        val src: String,
        val caption: List<Span> = emptyList(),
        val credit: PictureCredit? = null,
        /** What it shows, for readers who can't see it. */
        val altText: String? = null,
        /** How wide the wiki shows it, in CSS pixels; null when the page doesn't say. */
        val width: Int? = null,
        /** The page covers it until a touch, mostly because it is hard to look at. */
        val obscured: Boolean = false,
    ) : Block

    /** Two pictures laid over each other: the [first] is what the page shows, the [second] what a touch turns it into. */
    @Serializable
    @SerialName("compare")
    data class Compare(val first: Image, val second: Image, val caption: List<Span> = emptyList()) : Block

    /** Pictures the page shows one after another in the same place. */
    @Serializable
    @SerialName("row")
    data class PictureRow(val pictures: List<Image>, val caption: List<Span> = emptyList()) : Block

    @Serializable
    @SerialName("quote")
    data class Quote(val blocks: List<Block>) : Block

    @Serializable
    @SerialName("list")
    data class ListBlock(
        val ordered: Boolean,
        val items: List<List<Block>>,
        /** Whether the page shows a dot or a number before the items. */
        val marked: Boolean = true,
    ) : Block

    @Serializable
    @SerialName("table")
    data class Table(val rows: List<List<TableCell>>) : Block

    @Serializable
    @SerialName("collapsible")
    data class Collapsible(
        val showLabel: String,
        val hideLabel: String,
        val blocks: List<Block>,
        /** The form in front of it, on pages that play a login. */
        val login: Login? = null,
        /** The lock in front of it, on pages whose readers have to find a passcode. */
        val passcode: Passcode? = null,
    ) : Block

    /** An order or a warning that the page sets apart under a large [title]. */
    @Serializable
    @SerialName("notice")
    data class Notice(val title: List<Span>, val blocks: List<Block>) : Block

    /** An Anomaly Classification System bar, or an older class header, where the page has it. */
    @Serializable
    @SerialName("class-bar")
    data class ClassBar(val acs: Acs) : Block

    @Serializable
    @SerialName("tabs")
    data class Tabs(
        val tabs: List<Tab>,
        /** Lists the page set side by side in a table (More by, hubs): shown one at a time, full width. */
        val columns: Boolean = false,
    ) : Block

    /** Where the page has its own table of contents: the outline holds the same names. */
    @Serializable
    @SerialName("contents")
    data object Contents : Block

    @Serializable
    @SerialName("divider")
    data object Divider : Block

    @Serializable
    @SerialName("code")
    data class Code(val text: String) : Block

    @Serializable
    @SerialName("footnotes")
    data class Footnotes(val notes: List<Footnote>) : Block

    /** A video from a site that shows videos; the reader is asked before it plays, as the site then learns who watches. */
    @Serializable
    @SerialName("video")
    data class Video(val site: String, val id: String) : Block {
        companion object {
            const val YOUTUBE = "youtube"
            const val VIMEO = "vimeo"
        }
    }

    /** A sound the page plays in a player of its own, which stands in the page's frame with the address [frame]. */
    @Serializable
    @SerialName("sound")
    data class Sound(val url: String, val frame: String) : Block

    /** A video on the wiki's own servers, with the picture that stands for it when the page names one. */
    @Serializable
    @SerialName("footage")
    data class Footage(val url: String, val poster: String? = null) : Block

    /** What the author built as a small page of its own and set into this one: read like the rest of it. Empty when it shows nothing. */
    @Serializable
    @SerialName("framed")
    data class Framed(val blocks: List<Block>) : Block

    /** A small page of the author's that runs a program, in the page's frame with the address [frame]. */
    @Serializable
    @SerialName("live")
    data class Live(val frame: String) : Block

    /** A newspaper cutting: the paper's name, a line under it, the dateline between rules, headlines, and its story. */
    @Serializable
    @SerialName("clipping")
    data class Clipping(
        val masthead: List<Span>,
        val subtitle: List<Span> = emptyList(),
        val dateline: List<List<Span>> = emptyList(),
        val headlines: List<List<Span>> = emptyList(),
        val body: List<Block> = emptyList(),
    ) : Block

    /** A recorded interview or exchange: who said what, in order, with what happened between. */
    @Serializable
    @SerialName("log")
    data class Log(
        /** The line above it that names it, such as "Interview log 12"; null when there is none. */
        val title: String? = null,
        /** What the page says about it before it starts: who, when, why. */
        val fields: List<LogField> = emptyList(),
        val lines: List<LogLine>,
    ) : Block

    /** Where the next part begins of a file that the wiki gives in several, or would if it weren't [missing]. */
    @Serializable
    @SerialName("part")
    data class Part(val number: Int, val of: Int, val missing: Boolean = false) : Block

    /** Something the parser can't convert yet. The reader offers the original page instead. */
    @Serializable
    @SerialName("unsupported")
    data class Unsupported(
        val html: String,
        /** Where it is in the original: the start of its text, or its picture's file name. */
        val hint: String? = null,
    ) : Block
}

/**
 * A "Label: value" line at the head of a log, such as who was interviewed. [written] is the label as the page writes it
 * when it holds a link or a footnote's number, else empty.
 */
@Serializable
data class LogField(val label: String, val spans: List<Span>, val written: List<Span> = emptyList())

@Serializable
sealed interface LogLine {
    /**
     * Words of one speaker; [continued] when the same speaker goes on in a new paragraph. [written] is the speaker's name
     * as the page writes it when it holds a link or a footnote's number, else empty.
     */
    @Serializable
    @SerialName("said")
    data class Said(val speaker: String, val spans: List<Span>, val continued: Boolean = false, val written: List<Span> = emptyList()) :
        LogLine

    /** What happens, in brackets: "[Subject sits down.]" */
    @Serializable
    @SerialName("action")
    data class Action(val spans: List<Span>) : LogLine

    /**
     * Where the recording begins or ends, in the page's own words. [written] is the same with its links and footnote
     * numbers when it holds any, else empty.
     */
    @Serializable
    @SerialName("marker")
    data class Marker(val text: String, val written: List<Span> = emptyList()) : LogLine
}

@Serializable
data class TableCell(val blocks: List<Block>, val header: Boolean = false, val columnSpan: Int = 1, val rowSpan: Int = 1)

/** A form that only plays a login: its [title], and the fields as the author filled them in. */
@Serializable
data class Login(val title: String, val fields: List<LoginField>)

/** The [code] that opens a part of the page; null when the wiki hasn't told it. */
@Serializable
data class Passcode(val code: String?) {
    /** Whether [typed] is the code. Capitals and spaces around it don't matter: on a phone they come by themselves. */
    fun opens(typed: String): Boolean = code != null && typed.trim().equals(code.trim(), ignoreCase = true)
}

/** [value] is empty where the page leaves it to the reader. */
@Serializable
data class LoginField(val name: String, val value: String)

@Serializable
data class Tab(val title: String, val blocks: List<Block>)

@Serializable
data class Footnote(val number: Int, val spans: List<Span>, val more: List<Block> = emptyList())

/** A run of text inside a [Block]. */
@Serializable
sealed interface Span {
    @Serializable
    @SerialName("text")
    data class Text(
        val text: String,
        /** The marks of the page that stand before these words, for the links that lead to them. */
        val marks: List<String> = emptyList(),
    ) : Span

    @Serializable
    @SerialName("bold")
    data class Bold(val spans: List<Span>) : Span

    @Serializable
    @SerialName("italic")
    data class Italic(val spans: List<Span>) : Span

    @Serializable
    @SerialName("strike")
    data class Strike(val spans: List<Span>) : Span

    @Serializable
    @SerialName("underline")
    data class Underline(val spans: List<Span>) : Span

    @Serializable
    @SerialName("link")
    data class Link(val href: String, val spans: List<Span>) : Span

    /** Words that others take the place of at a touch: [shown] at first, [under] after it, and back at the next. */
    @Serializable
    @SerialName("swap")
    data class Swap(val shown: List<Span>, val under: List<Span>) : Span

    @Serializable
    @SerialName("footnote")
    data class FootnoteRef(val number: Int) : Span

    @Serializable
    @SerialName("break")
    data object LineBreak : Span

    /** A kind of text added after this version of the app. */
    @Serializable
    @SerialName("unsupported")
    data object Unsupported : Span
}

/** The text without its formatting and as it first shows, for search, reading time and screen readers. */
fun List<Span>.plainText(): String = joinToString("") { span ->
    when (span) {
        is Span.Text -> span.text
        is Span.Bold -> span.spans.plainText()
        is Span.Italic -> span.spans.plainText()
        is Span.Strike -> span.spans.plainText()
        is Span.Underline -> span.spans.plainText()
        is Span.Link -> span.spans.plainText()
        is Span.Swap -> span.shown.plainText()
        is Span.FootnoteRef, Span.Unsupported -> ""
        Span.LineBreak -> "\n"
    }
}

/** The same spans with every piece of text changed. Links and formatting stay. */
fun List<Span>.mapText(change: (String) -> String): List<Span> = map { span ->
    when (span) {
        is Span.Text -> span.copy(text = change(span.text))
        is Span.Bold -> Span.Bold(span.spans.mapText(change))
        is Span.Italic -> Span.Italic(span.spans.mapText(change))
        is Span.Strike -> Span.Strike(span.spans.mapText(change))
        is Span.Underline -> Span.Underline(span.spans.mapText(change))
        is Span.Link -> Span.Link(span.href, span.spans.mapText(change))
        is Span.Swap -> Span.Swap(span.shown.mapText(change), span.under.mapText(change))
        is Span.FootnoteRef, Span.LineBreak, Span.Unsupported -> span
    }
}
