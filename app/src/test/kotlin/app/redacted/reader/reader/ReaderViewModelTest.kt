package app.redacted.reader.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import app.redacted.reader.archive.NoLists
import app.redacted.reader.archive.stackSource
import app.redacted.reader.data.ArchiveSource
import app.redacted.reader.data.ArticleResult
import app.redacted.reader.data.ArticleSource
import app.redacted.reader.data.Opened
import app.redacted.reader.data.ReadingRecord
import app.redacted.reader.data.SettingsSource
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Span
import app.redacted.reader.query.FakeRecord
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModelTest {
    private val main = StandardTestDispatcher()
    private val article = Article("scp-173", "SCP-173", "https://scpwiki.com/scp-173")

    private val record = FakeRecord()
    private val stackSource = stackSource(record)

    @Test
    fun `an opened file goes on the record with its class, one that can't be read doesn't`() = runTest(main) {
        val euclid = article.copy(classes = listOf(ClassLabel(ObjectClass.EUCLID)))
        reader { ArticleResult.Offline }
        runCurrent()
        assertEquals(emptyList<String>(), record.opened.value.last)
        val viewModel = reader { ArticleResult.Ready(euclid) }
        viewModel.refer("scp-131")
        runCurrent()
        assertEquals(Opened(listOf("scp-173"), mapOf("scp-173" to ObjectClass.EUCLID)), record.opened.value)
    }

    @Test
    fun `the archive's lists are read after the file, its own series first`() = runTest(main) {
        val asked = mutableListOf<String>()
        val lists = object : ArchiveSource by NoLists {
            override suspend fun refresh(first: Int) {
                asked += "lists from $first"
            }
        }
        val source = ArticleSource {
            asked += it
            ArticleResult.Ready(article.copy(slug = it))
        }
        ReaderViewModel(source, settings, record, stackSource(record, lists), SavedStateHandle(), Background(main), "scp-6001")
        runCurrent()
        assertEquals(listOf("scp-6001", "lists from 6"), asked)
    }

    @Test
    fun `the text shows before its sounds, which then take their places`() = runTest(main) {
        val article = article.copy(blocks = listOf(text("The tape was copied."), Block.Unsupported("<iframe>", "/scp-173/html/1")))
        val sounds = CompletableDeferred<Article?>()
        val steps = mutableListOf<String>()
        val source = object : ArticleSource {
            override suspend fun open(slug: String) = ArticleResult.Ready(article, version = 7)

            override suspend fun withFrames(slug: String) = sounds.await().also { steps += "sounds" }

            override suspend fun refresh(slug: String): Long? = null.also { steps += "newer text" }
        }
        val viewModel = reader(source = source)
        runCurrent()
        assertEquals(ReaderState.Shown(article, version = 7), viewModel.state.value)
        assertTrue("the wiki is still asked", viewModel.declassifying.value)
        val heard = article.copy(blocks = article.blocks.dropLast(1) + Block.Sound("https://sounds.example.org/hum.mp3", "/scp-173/html/1"))
        sounds.complete(heard)
        runCurrent()
        assertEquals("the same version: the page isn't built anew", ReaderState.Shown(heard, version = 7), viewModel.state.value)
        assertFalse(viewModel.declassifying.value)
        assertEquals(listOf("sounds", "newer text"), steps)
    }

    @Test
    fun `a missing part is asked for while the file stays, whatever the answer`() = runTest(main) {
        val answer = CompletableDeferred<ArticleResult>()
        val longer = article.copy(title = "Longer")
        val answers = ArrayDeque(listOf<suspend () -> ArticleResult>({ ArticleResult.Ready(article) }, { ArticleResult.Offline }, { answer.await() }))
        val viewModel = ReaderViewModel({ answers.removeFirst()() }, settings, record, stackSource, SavedStateHandle(), Background(main), "scp-173")
        runCurrent()
        viewModel.retrieve()
        assertEquals(ReaderState.Shown(article), viewModel.state.value)
        val asking = launch { viewModel.retrieve() }
        runCurrent()
        assertEquals(ReaderState.Shown(article), viewModel.state.value)
        assertTrue(asking.isActive)
        answer.complete(ArticleResult.Ready(longer))
        runCurrent()
        assertEquals(ReaderState.Shown(longer), viewModel.state.value)
        assertFalse(asking.isActive)
    }

    @Test
    fun `what the frames of a part hold comes too when the part came only after asking again`() = runTest(main) {
        val whole = article.copy(blocks = listOf(text("The tape was copied."), Block.Unsupported("<iframe>", "/scp-173/html/1")))
        val heard = whole.copy(blocks = whole.blocks.dropLast(1) + Block.Sound("https://sounds.example.org/hum.mp3", "/scp-173/html/1"))
        val texts = ArrayDeque(listOf(article, whole))
        val frames = ArrayDeque(listOf(null, heard))
        val source = object : ArticleSource {
            override suspend fun open(slug: String) = ArticleResult.Ready(texts.removeFirst())

            override suspend fun withFrames(slug: String) = frames.removeFirst()
        }
        val viewModel = reader(source = source)
        runCurrent()
        viewModel.retrieve()
        runCurrent()
        assertEquals(ReaderState.Shown(heard), viewModel.state.value)
        assertFalse(viewModel.declassifying.value)
    }

    @Test
    fun `trying again works while the lists are still on their way`() = runTest(main) {
        val slow = object : ArchiveSource by NoLists {
            override suspend fun refresh(first: Int) = awaitCancellation()
        }
        val answers = ArrayDeque(listOf(ArticleResult.Offline, ArticleResult.Ready(article)))
        val source = stackSource(record, slow)
        val viewModel = ReaderViewModel({ answers.removeFirst() }, settings, record, source, SavedStateHandle(), Background(main), "scp-173")
        runCurrent()
        viewModel.load()
        runCurrent()
        assertEquals(ReaderState.Shown(article), viewModel.state.value)
    }

    private val settings = object : SettingsSource {
        override val settings = MutableStateFlow(ReaderSettings())
        override suspend fun update(change: (ReaderSettings) -> ReaderSettings) = settings.update(change)
    }

    @Test
    fun `says that the settings aren't there yet, instead of showing a wrong color`() {
        val late = object : SettingsSource {
            override val settings = emptyFlow<ReaderSettings>()
            override suspend fun update(change: (ReaderSettings) -> ReaderSettings) = Unit
        }
        assertNull(ReaderViewModel({ ArticleResult.NotFound }, late, record, stackSource, SavedStateHandle(), Background(main), "scp-173").settings.value)
    }

    private fun reader(saved: SavedStateHandle = SavedStateHandle(), source: ArticleSource) = ReaderViewModel(source, settings, record, stackSource, saved, Background(main), "scp-173")

    @Before
    fun start() = Dispatchers.setMain(main)

    @After
    fun stop() = Dispatchers.resetMain()

    @Test
    fun `shows what came of opening a file`() = runTest(main) {
        mapOf(
            ArticleResult.Ready(article) to ReaderState.Shown(article),
            ArticleResult.NotFound to ReaderState.Problem(ProblemKind.NOT_FOUND),
            ArticleResult.Offline to ReaderState.Problem(ProblemKind.OFFLINE),
            ArticleResult.Failed to ReaderState.Problem(ProblemKind.FAILED),
        ).forEach { (result, state) ->
            val viewModel = reader { result }
            assertEquals(ReaderState.Loading, viewModel.state.value)
            runCurrent()
            assertEquals(state, viewModel.state.value)
        }
    }

    @Test
    fun `the file is shown without doubled lines and empty paragraphs`() = runTest(main) {
        val words = Block.Paragraph(listOf(Span.Text("It hums.")))
        val messy = article.copy(blocks = listOf(Block.Divider, Block.Divider, Block.Paragraph(emptyList()), words))
        val viewModel = reader { ArticleResult.Ready(messy) }
        runCurrent()
        assertEquals(ReaderState.Shown(article.copy(blocks = listOf(Block.Divider, words))), viewModel.state.value)
    }

    @Test
    fun `trying again loads again`() = runTest(main) {
        val answers = ArrayDeque(listOf(ArticleResult.Offline, ArticleResult.Ready(article)))
        val viewModel = reader { answers.removeFirst() }
        runCurrent()
        viewModel.load()
        assertEquals(ReaderState.Loading, viewModel.state.value)
        runCurrent()
        assertEquals(ReaderState.Shown(article), viewModel.state.value)
    }

    @Test
    fun `tapping try again twice asks once`() = runTest(main) {
        var asked = 0
        val never = CompletableDeferred<ArticleResult>()
        val viewModel = reader {
            asked++
            never.await()
        }
        runCurrent()
        viewModel.load()
        runCurrent()
        assertEquals(1, asked)
    }

    @Test
    fun `leaving the page stops loading`() = runTest(main) {
        var stopped = false
        val source = ArticleSource {
            try {
                awaitCancellation()
            } finally {
                stopped = true
            }
        }
        val store = ViewModelStore().apply { put("reader", reader(source = source)) }
        runCurrent()
        store.clear()
        runCurrent()
        assertTrue(stopped)
    }

    private val other = Article("scp-131", "SCP-131", "https://scpwiki.com/scp-131")

    @Test
    fun `a link shows its number at once, the rest follows`() = runTest(main) {
        val page = CompletableDeferred<ArticleResult>()
        val viewModel = reader { if (it == "scp-131") page.await() else ArticleResult.Ready(article) }
        runCurrent()
        viewModel.refer("scp-131")
        assertEquals(Reference("scp-131", ReaderState.Loading), viewModel.reference.value)
        page.complete(ArticleResult.Ready(other))
        runCurrent()
        assertEquals(Reference("scp-131", ReaderState.Shown(other)), viewModel.reference.value)
        assertEquals(ReaderState.Shown(article), viewModel.state.value)
    }

    @Test
    fun `a closed card stops loading`() = runTest(main) {
        var stopped = false
        val viewModel = reader {
            if (it ==
                "scp-131"
            ) {
                try {
                    awaitCancellation()
                } finally {
                    stopped = true
                }
            } else {
                ArticleResult.Ready(article)
            }
        }
        runCurrent()
        viewModel.refer("scp-131")
        runCurrent()
        viewModel.closeReference()
        runCurrent()
        assertNull(viewModel.reference.value)
        assertTrue(stopped)
    }

    @Test
    fun `going to the file goes on loading, so it is fetched once`() = runTest(main) {
        var stopped = false
        val viewModel = reader {
            if (it ==
                "scp-131"
            ) {
                try {
                    awaitCancellation()
                } finally {
                    stopped = true
                }
            } else {
                ArticleResult.Ready(article)
            }
        }
        runCurrent()
        viewModel.refer("scp-131")
        runCurrent()
        viewModel.followReference()
        runCurrent()
        assertNull(viewModel.reference.value)
        assertFalse(stopped)
    }

    @Test
    fun `the card is there again after Android closed the app`() = runTest(main) {
        val saved = SavedStateHandle()
        reader(saved) { ArticleResult.Ready(article) }.refer("scp-131")
        val viewModel = reader(saved) { ArticleResult.Ready(if (it == "scp-131") other else article) }
        runCurrent()
        assertEquals(Reference("scp-131", ReaderState.Shown(other)), viewModel.reference.value)
        viewModel.closeReference()
        assertNull(reader(saved) { ArticleResult.Ready(article) }.reference.value)
    }

    @Test
    fun `the card can try again`() = runTest(main) {
        val answers = ArrayDeque(listOf(ArticleResult.Ready(article), ArticleResult.Offline, ArticleResult.Ready(other)))
        val viewModel = reader { answers.removeFirst() }
        runCurrent()
        viewModel.refer("scp-131")
        runCurrent()
        assertEquals(ReaderState.Problem(ProblemKind.OFFLINE), viewModel.reference.value?.state)
        viewModel.refer("scp-131")
        runCurrent()
        assertEquals(ReaderState.Shown(other), viewModel.reference.value?.state)
    }

    @Test
    fun `a file that is opened again knows where the reader was, and asks for a newer text`() = runTest(main) {
        val long = article.copy(blocks = List(20) { text("Night $it was quiet, and the lamp of row $it burned.") })
        val refreshed = mutableListOf<String>()
        val source = object : ArticleSource {
            override suspend fun open(slug: String) = ArticleResult.Ready(long, revised = true)

            override suspend fun refresh(slug: String): Long? = 5L.also { refreshed += slug }
        }
        val first = reader(source = source)
        runCurrent()
        assertEquals(ReaderState.Shown(long, null, revised = true), first.state.value)
        assertEquals(5L, first.copyFrom.value)
        first.reached(ReachedPlace(listOf(9), 0.5f, emptyList(), false))
        runCurrent()
        val second = reader(source = source)
        runCurrent()
        assertEquals(listOf(9), (second.state.value as ReaderState.Shown).resume?.path)
        assertEquals("scp-173", refreshed.first())
    }

    @Test
    fun `a file that is left while it goes on the record is there with how far it was read`() = runTest(main) {
        val phone = CompletableDeferred<Unit>()
        val slow = object : ReadingRecord by record {
            override suspend fun open(slug: String, objectClass: ObjectClass?) {
                phone.await()
                record.open(slug, objectClass)
            }
        }
        val long = article.copy(blocks = List(20) { Block.Paragraph(listOf(Span.Text("The lamp of shelf $it hums."))) })
        val viewModel = ReaderViewModel(
            { ArticleResult.Ready(long) },
            settings,
            slow,
            stackSource,
            SavedStateHandle(),
            Background(main),
            "scp-173",
        )
        val store = ViewModelStore().apply { put("reader", viewModel) }
        runCurrent()
        viewModel.reached(ReachedPlace(listOf(10), 0f, emptyList(), false))
        runCurrent()
        store.clear()
        phone.complete(Unit)
        runCurrent()
        assertEquals(45, record.log.value.single().progress?.percent)
    }
}
