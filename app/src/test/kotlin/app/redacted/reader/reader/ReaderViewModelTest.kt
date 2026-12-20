package app.redacted.reader.reader

import androidx.lifecycle.ViewModelStore
import app.redacted.reader.data.ArticleResult
import app.redacted.reader.data.ArticleSource
import app.redacted.reader.model.Article
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModelTest {
    private val main = StandardTestDispatcher()
    private val article = Article("scp-173", "SCP-173", "https://scpwiki.com/scp-173")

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
            val viewModel = ReaderViewModel({ result }, "scp-173")
            assertEquals(ReaderState.Loading, viewModel.state.value)
            runCurrent()
            assertEquals(state, viewModel.state.value)
        }
    }

    @Test
    fun `trying again loads again`() = runTest(main) {
        val answers = ArrayDeque(listOf(ArticleResult.Offline, ArticleResult.Ready(article)))
        val viewModel = ReaderViewModel({ answers.removeFirst() }, "scp-173")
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
        val viewModel = ReaderViewModel({ asked++; never.await() }, "scp-173")
        runCurrent()
        viewModel.load()
        runCurrent()
        assertEquals(1, asked)
    }

    @Test
    fun `leaving the page stops loading`() = runTest(main) {
        var stopped = false
        val source = ArticleSource { try { awaitCancellation() } finally { stopped = true } }
        val store = ViewModelStore().apply { put("reader", ReaderViewModel(source, "scp-173")) }
        runCurrent()
        store.clear()
        runCurrent()
        assertTrue(stopped)
    }
}
