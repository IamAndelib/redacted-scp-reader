package app.redacted.reader.archive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.redacted.reader.data.ListAnswer
import app.redacted.reader.data.ProposalSource
import app.redacted.reader.model.Proposal
import app.redacted.reader.reader.ProblemKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The files of 001, or why there are none. With neither, they are on their way. */
data class ProposalsState(val proposals: List<Proposal>, val problem: ProblemKind?)

@HiltViewModel
class ProposalsViewModel @Inject constructor(private val source: ProposalSource) : ViewModel() {
    private val problem = MutableStateFlow<ProblemKind?>(null)
    val state: StateFlow<ProposalsState> = combine(source.proposals, problem, ::ProposalsState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProposalsState(source.proposals.value, null))

    init {
        ask()
    }

    /** What was said stays until there is a new answer. */
    fun ask() {
        viewModelScope.launch {
            problem.value = when (source.refresh()) {
                ListAnswer.HERE -> null
                ListAnswer.OFFLINE -> ProblemKind.OFFLINE
                ListAnswer.FAILED -> ProblemKind.FAILED
            }
        }
    }
}

/** The one number that is many files: all of them, or any one. */
@Composable
fun ProposalsScreen(onBack: () -> Unit, onQuery: () -> Unit, onOpen: OpenFile) {
    val model = hiltViewModel<ProposalsViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    ProposalsPage(state, ArchiveActions(onOpen = onOpen, onQuery = onQuery, onBack = onBack), model::ask)
}
