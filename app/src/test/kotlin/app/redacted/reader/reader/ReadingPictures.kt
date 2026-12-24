package app.redacted.reader.reader

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.model.Acs
import app.redacted.reader.model.Block
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.LogField
import app.redacted.reader.model.LogLine
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.RiskClass
import app.redacted.reader.model.Scheme
import app.redacted.reader.model.Span
import app.redacted.reader.model.Tab
import app.redacted.reader.model.TableCell
import app.redacted.reader.room.Deck
import app.redacted.reader.room.Player
import app.redacted.reader.screenshots.Screenshots
import org.junit.Test
import org.robolectric.annotation.Config

@Config(application = Application::class)
class ReadingPictures : Screenshots() {
    private fun fact(name: String, value: String) = Block.Paragraph(listOf(Span.Bold(words(name)), Span.Text(" $value")))

    private val page = listOf(
        fact("Item #:", "SCP-0000"),
        fact("Object Class:", "Euclid"),
        Block.Paragraph(
            listOf(
                Span.Bold(words("Special Containment Procedures:")),
                Span.Text(" The lamp is kept in a dry room. Dr. ██████ signed the form, see "),
                Span.Link("/scp-096", words("the form")),
                Span.Text(" for more. Whoever enters writes down the time, even if the lamp is dark."),
            ),
        ),
        bold("Description:"),
        Block.Quote(listOf(text("\"It hums when nobody listens,\" said ██████████."))),
        Block.Collapsible("+ Interview log", "- Close", emptyList()),
    )

    @Composable
    private fun Page(blocks: List<Block>, name: String = "SCP-0000", label: ClassLabel? = ClassLabel(ObjectClass.EUCLID)) = Column(Modifier.fillMaxWidth()) {
        TopBar(name, label, onBack = {}, onSettings = {})
        Column(Modifier.padding(24.dp), Arrangement.spacedBy(18.dp)) { blocks.forEach { BlockView(it, actions()) } }
    }

    @Test
    fun page() = listOf(true, false).forEach { dark -> screenshot("page-${if (dark) "dark" else "light"}", dark = dark) { Page(page) } }

    @Test
    fun largeText() = screenshot("page-200", fontScale = 2f) { Page(page.take(3)) }

    private val parted = listOf(
        text("The lamp hummed all night."),
        Block.Part(2, 3),
        text("Then the glass broke."),
        Block.Part(3, 3, missing = true),
    )

    @Test
    fun parts() = listOf(true, false).forEach { dark -> screenshot("parts-${if (dark) "dark" else "light"}", dark = dark) { Page(parted) } }

    @Test
    fun partsLargeText() = screenshot("parts-200", fontScale = 2f) { Page(parted) }

    @Test
    fun rightToLeft() = screenshot("page-rtl", direction = LayoutDirection.Rtl) { Page(page) }

    @Test
    fun schemes() = Scheme.entries.forEach { screenshot("page-${it.name.lowercase()}", it) { Page(page.take(3)) } }

    @Test
    fun longName() = screenshot("page-long-name") {
        Page(
            listOf(picture("a.jpg", server = "pictures.example.org"), Block.Image("data:x", words("Nothing to load."))),
            "Sixty characters are as long as the name of a file ever gets",
            null,
        )
    }

    @Test
    fun footnotes() = listOf(true, false).forEach { dark ->
        val note =
            Footnote(1, listOf(Span.Text("The room has no windows and no "), Span.Link("/scp-0001", words("water pipes")), Span.Text(".")))
        screenshot("footnotes-${if (dark) "dark" else "light"}", dark = dark) {
            Column {
                Page(
                    listOf(
                        Block.Paragraph(
                            listOf(
                                Span.Text("One guard reported a smell of rain"),
                                Span.FootnoteRef(1),
                                Span.Text(". The room stays shut."),
                            ),
                        ),
                        Block.Footnotes(listOf(note, Footnote(2, words("Twice.")))),
                    ),
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = Rounding.Sheet,
                ) {
                    FootnoteContent(1, "a smell of rain", note, actions()) {}
                }
            }
        }
    }

    /** Where the page has its table of contents, and a login that is only a picture of one. */
    @Test
    fun outlineLineAndLogin() = listOf(true, false).forEach { dark ->
        screenshot("outline-line-${if (dark) "dark" else "light"}", dark = dark) {
            Column(Modifier.fillMaxWidth().padding(24.dp)) {
                val actions = actions().copy(sections = 84)
                listOf(text("Please count the lamps."), Block.Contents, text("The first night was quiet."), loginForm.copy(blocks = emptyList()))
                    .forEach { BlockView(it, actions, Modifier.padding(bottom = 16.dp)) }
            }
        }
    }

    /** An open fold with an open warning inside, as rows of the page's list. */
    @Test
    fun openFold() = listOf(true, false).forEach { dark ->
        val warning = Block.Collapsible("+ Warning: cognitohazard", "- Close", listOf(text("The second room is never lit.")))
        val log = Block.Collapsible(
            "+ Interview log",
            "- Close log",
            listOf(text("The lamp hums at night."), warning, text("Recorded twice, then not.")),
        )
        val blocks = listOf(text("One guard reported a smell of rain."), log, text("The room stays shut."))
        val folds = Folds(listOf("1", "1.1"))
        screenshot("fold-open-${if (dark) "dark" else "light"}", dark = dark) {
            CompositionLocalProvider(LocalFolds provides folds) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                    pageRows(blocks) { folds.isOpen(it) }.forEach { PageRowView(it, actions()) }
                }
            }
        }
    }

    private val bar = Acs(ObjectClass.EUCLID, 2, null, DisruptionClass.VLAM, RiskClass.CAUTION)

    @Composable
    private fun Bar(acs: Acs) = Column {
        Page(listOf(fact("Item #:", "SCP-0000")))
        Box(Modifier.padding(horizontal = 24.dp)) { ClassPanel(acs, {}) }
        Surface(
            Modifier.padding(top = 18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = Rounding.Sheet,
        ) {
            ThreatContent(acs) {}
        }
    }

    @Test
    fun classBar() = listOf(true, false).forEach { dark ->
        screenshot("class-bar-${if (dark) "dark" else "light"}", dark = dark) { Bar(bar) }
    }

    @Test
    fun classBarLargeText() = screenshot("class-bar-200", fontScale = 2f) { Box(Modifier.padding(24.dp)) { ClassPanel(bar, {}) } }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun classBarNarrow() = screenshot("class-bar-320") { Box(Modifier.padding(24.dp)) { ClassPanel(bar, {}) } }

    /** The oldest headers say who may read the file, and strike out what it was. */
    @Test
    fun classBarClearance() = listOf(Triple("dark", true, 1f), Triple("light", false, 1f), Triple("200", true, 2f)).forEach { (name, dark, scale) ->
        screenshot("class-bar-clearance-$name", dark = dark, fontScale = scale) {
            Bar(Acs(ObjectClass.SAFE, 2, access = "Classified", formerly = listOf("Euclid")))
        }
    }

    @Test
    fun classBarEsoteric() = screenshot("class-bar-esoteric") {
        Box(Modifier.padding(24.dp)) {
            ClassPanel(Acs(ObjectClass.ESOTERIC, 6, "Ticonderoga", DisruptionClass.AMIDA, RiskClass.CRITICAL), {})
        }
    }

    private fun cell(text: String, header: Boolean = false, columns: Int = 1) = TableCell(listOf(text(text)), header, columns)

    private val tests = Block.Table(
        listOf(listOf("Test", "Observers", "Light (lx)", "Time (s)", "Moved (m)").map { cell(it, true) }) +
            listOf(
                listOf("B-1", "2", "300", "60.0", "0.0"),
                listOf("B-2", "1", "300", "60.0", "0.0"),
                listOf("B-3", "2", "0", "1.0", "2.1"),
                listOf("B-4", "0", "300", "—", "—"),
            ).map { row -> row.map { cell(it) } } +
            listOf(
                listOf(
                    TableCell(
                        listOf(
                            Block.Paragraph(
                                listOf(Span.Text("Seen by Dr. ██████, see "), Span.Link("/scp-0001", words("the log")), Span.Text(".")),
                            ),
                        ),
                        columnSpan = 5,
                    ),
                ),
            ),
    )

    private val log = Block.Log(
        "Interview Log 0000-2",
        listOf(
            LogField("Interviewed", words("SCP-0000")),
            LogField("Interviewer", words("Dr. Vale")),
            LogField("Foreword", words("Held one hour after the rain test.")),
        ),
        listOf(
            LogLine.Marker("<Begin Log>"),
            LogLine.Said("Dr. Vale", words("What did you hear?")),
            LogLine.Said("SCP-0000", words("Nothing. That was the problem.")),
            LogLine.Action(words("[SCP-0000 is silent for eleven seconds.]")),
            LogLine.Said("Dr. Vale", words("And before that?")),
            LogLine.Said("SCP-0000", words("Someone was counting.")),
            LogLine.Said("SCP-0000", words("I think it was me."), continued = true),
            LogLine.Said("Agent Moss", words("The tape ran out here.")),
            LogLine.Marker("<End Log>"),
        ),
    )

    private val clipping = Block.Clipping(
        words("The Evening Lamp"),
        words("Since the first light"),
        listOf(words("Price two cents"), words("Third of May, 1962."), words("Late edition")),
        listOf(words("Lamp hums all night"), words("Neighbours on Elm Street cannot sleep")),
        listOf(text("The lamp was seen again on Tuesday, in the window of the dry room.")),
    )

    @Composable
    private fun Clippings(plain: Boolean) = Column(Modifier.fillMaxWidth()) {
        TopBar("SCP-0000", ClassLabel(ObjectClass.EUCLID), onBack = {}, onSettings = {})
        Column(Modifier.padding(24.dp)) { ClippingView(clipping, actions(), plainAtFirst = plain) }
    }

    @Test
    fun clipping() = listOf(false, true).forEach { plain ->
        screenshot("clipping-${if (plain) "plain" else "newsprint"}") { Clippings(plain) }
        screenshot("clipping-${if (plain) "plain" else "newsprint"}-light", dark = false) { Clippings(plain) }
    }

    @Test
    fun sound() = listOf(1f to "sound", 2f to "sound-200").forEach { (scale, name) ->
        screenshot(name, fontScale = scale) {
            Page(listOf(text("The tape was copied."), Block.Sound("https://sounds.example.org/night-watch.mp3", "/scp-0000/html/1"), text("It ends here.")))
        }
    }

    /** A sound's card on the page and in an open fold, and its bar while it plays. */
    @Test
    fun soundInFold() = listOf(true, false).forEach { dark ->
        val tape = Block.Sound("https://sounds.example.org/night-watch.mp3", "/scp-0000/html/1")
        val fold = Block.Collapsible("+ Transcript", "- Close", listOf(tape, Block.Quote(listOf(text("The lamp hums at night.")))))
        val deck = Deck(SilentPlayer).apply {
            ready(220_000)
            progress(72_000, 220_000)
        }
        screenshot("sound-fold-${if (dark) "dark" else "light"}", dark = dark) {
            CompositionLocalProvider(LocalFolds provides Folds(listOf("1"))) {
                Column(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 24.dp)) {
                        pageRows(listOf(tape, fold)) { true }.forEach { PageRowView(it, actions()) }
                    }
                    SoundControls(deck, "night-watch.mp3") {}
                }
            }
        }
    }

    /** What the author set into the page: a video of the wiki's own and a program that sleeps. */
    @Test
    fun framedParts() = listOf(
        Triple("framed-dark", true, 1f),
        Triple("framed-light", false, 1f),
        Triple("framed-200", true, 2f),
    ).forEach { (name, dark, scale) ->
        screenshot(name, dark = dark, fontScale = scale) {
            Page(listOf(Block.Footage("https://scp-wiki.wdfiles.com/local--files/scp-0000/shed.mp4"), Block.Live("/scp-0000/html/1"), text("It ends here.")))
        }
    }

    /** An order that the page sets apart. */
    @Test
    fun notices() = listOf(Triple("notice-dark", true, 1f), Triple("notice-light", false, 1f), Triple("notice-200", true, 2f)).forEach { (name, dark, scale) ->
        val lines = listOf(listOf(Span.Bold(words("THE LAMP IS OUT"))), words("Whoever reads on has already been counted."), listOf(Span.Bold(words("0000"))))
        val notice = Block.Notice(words("By order of the shed council"), lines.map(Block::Paragraph))
        screenshot(name, dark = dark, fontScale = scale) { Page(listOf(text("The room stays shut."), notice, text("One guard reported a smell of rain."))) }
    }

    /** Words that others take the place of, before and after a tap. */
    @Test
    fun swaps() = listOf(Triple("swaps-dark", true, 1f), Triple("swaps-light", false, 1f), Triple("swaps-200", true, 2f)).forEach { (name, dark, scale) ->
        val swap = Span.Swap(words("the lamp in the hall was taken down before noon by the keeper"), words("no lamp was ever there"))
        val spans = words("It is said that ") + swap + words(", as the moths told ") + Span.Swap(words("O5-0"), words("The Moth")) + words(".")
        screenshot(name, dark = dark, fontScale = scale) { Page(listOf(Block.Paragraph(spans), Block.Paragraph(listOf(swap) + words(", they say.")))) }
    }

    /** Pictures that do something at a touch: a covered one, two over each other, and a row. */
    @Test
    fun pictureSets() = listOf(
        Triple("sets-dark", true, 1f),
        Triple("sets-light", false, 1f),
        Triple("sets-200", true, 2f),
    ).forEach { (name, dark, scale) ->
        screenshot(name, dark = dark, fontScale = scale) {
            WithPictures(MadeUpPictures(LocalContext.current)) {
                Page(
                    listOf(
                        picture("wide.jpg", "The shed.").copy(obscured = true),
                        Block.Compare(picture("wide.jpg"), picture("other-wide.jpg"), words("Before and after.")),
                        Block.PictureRow(listOf(picture("wide.jpg"), picture("huge.jpg")), words("Two lamps.")),
                    ),
                )
            }
        }
    }

    @Test
    fun video() = screenshot("video") { Page(listOf(text("The tape was copied."), Block.Video(Block.Video.YOUTUBE, "abcDEF12_-x"))) }

    @Test
    fun interviewLog() = listOf(true, false).forEach { dark ->
        screenshot("log-${if (dark) "dark" else "light"}", dark = dark) { Page(listOf(bold("Addendum:"), log)) }
    }

    /** Footnote numbers and links in the log's names and markers, beside plain ones. */
    @Test
    fun interviewLogWithNotes() = listOf(true, false).forEach { dark ->
        val noted = Block.Log(
            fields = listOf(LogField("Foreword", words("Held at night."), listOf(Span.Text("Foreword"), Span.FootnoteRef(1)))),
            lines = listOf(
                LogLine.Marker("<Begin Log>", listOf(Span.Text("<Begin Log>"), Span.FootnoteRef(2))),
                LogLine.Said("Dr. Vale", words("What did you hear?"), written = listOf(Span.Text("Dr. Vale"), Span.FootnoteRef(3))),
                LogLine.Said("SCP-0001", words("Rain."), written = listOf(Span.Link("/scp-0001", words("SCP-0001")))),
                LogLine.Said("Agent Moss", words("The tape ran out here.")),
                LogLine.Marker("<End Log>"),
            ),
        )
        screenshot("log-notes-${if (dark) "dark" else "light"}", dark = dark) { Page(listOf(noted)) }
    }

    @Test
    fun interviewLogLargeText() = screenshot("log-200", fontScale = 2f) { Page(listOf(log)) }

    @Test
    fun table() = listOf(true, false).forEach { dark ->
        screenshot("table-${if (dark) "dark" else "light"}", dark = dark) {
            Page(listOf(text("Table 1. Movement under different conditions."), tests))
        }
    }

    @Test
    fun wideTable() = screenshot("table-wide") {
        Page(
            listOf(
                Block.Table(
                    listOf(listOf(cell("Name", true)) + (1..6).map { cell("Column number $it", true) }) +
                        listOf("Lamp", "Chair", "Door").map { name -> listOf(cell(name)) + (1..6).map { cell("A long cell, number $it") } },
                ),
            ),
        )
    }

    /** Lists the page set side by side, as tabs across the width. */
    @Test
    fun columnsOfLists() = screenshot("columns-of-lists") {
        Page(
            listOf(
                Block.Tabs(
                    listOf("Tales", "Files", "Art").map { name ->
                        Tab(name, listOf(Block.ListBlock(false, (1..4).map { listOf(text("$name, part $it")) })))
                    },
                    columns = true,
                ),
            ),
        )
    }

    /** The same with a title for each table and more pages than fit, in a fold: how "More by" looks. */
    @Test
    fun moreBy() = screenshot("more-by") {
        fun rows(name: String, count: Int) = Block.Table((1..count).map { listOf(cell("$name number $it"), cell("Rating: ${900 - it * 37}")) })
        Page(listOf(Block.Tabs(listOf(Tab("SCPs", listOf(rows("Lamp", 23))), Tab("Tales", listOf(rows("Stair", 9))), Tab("Art", listOf(rows("Ink", 2)))), columns = true)))
    }

    /** The whole table, as it opens over the page: hairlines, every other row shaded, row names that stay. */
    @Test
    fun fullTable() = listOf(true, false).forEach { dark ->
        screenshot("table-full-${if (dark) "dark" else "light"}", dark = dark) {
            Box(Modifier.size(411.dp, 360.dp).padding(12.dp)) {
                TableView(
                    Block.Table(
                        listOf(listOf(cell("Test", true)) + (1..6).map { cell("Reading $it", true) }) +
                            (1..9).map { r -> listOf(cell("B-$r")) + (1..6).map { cell("${r * 37 % 400}") } },
                    ),
                    actions(),
                    pan = true,
                )
            }
        }
    }

    @Test
    fun tableLargeText() = screenshot("table-200", fontScale = 2f) { Page(listOf(tests)) }

    @Test
    fun codeAndTabs() = listOf(true, false).forEach { dark ->
        screenshot("code-tabs-${if (dark) "dark" else "light"}", dark = dark) {
            Page(
                listOf(
                    Block.Tabs((1..5).map { Tab("B-$it", listOf(text("Test B-$it: the lamp hums for ${it * 10} seconds."))) }),
                    Block.Code("if (lamp.hums && nobody.listens) { room.seal(); log.write(\"sealed\") }\nend"),
                ),
            )
        }
    }

    /** Tabs in an open fold, as the page's rows draw it: the chosen one and its panel stand out from the fold. */
    @Test
    fun tabsInFold() = listOf(true, false).forEach { dark ->
        val tabs = Block.Tabs(
            listOf(
                Tab("Files", listOf(text("SCP-0001 · SCP-0002"))),
                Tab("Tales", listOf(text("A tale."))),
                Tab("Other", listOf(text("A hub."))),
            ),
        )
        val fold = Block.Collapsible("+ More by this author", "- Less", listOf(tabs))
        val folds = Folds(listOf("1"))
        screenshot("tabs-fold-${if (dark) "dark" else "light"}", dark = dark) {
            CompositionLocalProvider(LocalFolds provides folds) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                    pageRows(listOf(text("Written in the dark."), fold)) { folds.isOpen(it) }.forEach { PageRowView(it, actions()) }
                }
            }
        }
    }
}

/** A player that plays nothing, for pictures. */
private object SilentPlayer : Player {
    override fun play() = Unit

    override fun pause() = Unit

    override fun seekTo(ms: Long) = Unit

    override fun reload() = Unit
}
