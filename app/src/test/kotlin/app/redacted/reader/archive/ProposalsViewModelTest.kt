package app.redacted.reader.archive

import app.redacted.reader.data.ListAnswer
import app.redacted.reader.data.ListSource
import app.redacted.reader.model.Proposal
import app.redacted.reader.reader.ProblemKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProposalsViewModelTest {
    private var answer = ListAnswer.OFFLINE
    private val source = object : ListSource<Proposal> {
        override val entries = MutableStateFlow(emptyList<Proposal>())

        override suspend fun refresh(): ListAnswer {
            if (answer == ListAnswer.HERE) entries.value = madeUpProposals
            return answer
        }
    }

    @Before
    fun start() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun stop() = Dispatchers.resetMain()

    @Test
    fun `a missing list says why, until it comes`() {
        val model = ProposalsViewModel(source)
        assertEquals(ProposalsState(emptyList(), ProblemKind.OFFLINE), model.state.value)
        answer = ListAnswer.FAILED
        model.ask()
        assertEquals(ProblemKind.FAILED, model.state.value.problem)
        answer = ListAnswer.HERE
        model.ask()
        assertEquals(ProposalsState(madeUpProposals, null), model.state.value)
    }
}
