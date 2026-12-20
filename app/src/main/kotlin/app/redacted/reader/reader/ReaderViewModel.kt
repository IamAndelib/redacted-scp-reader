package app.redacted.reader.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.redacted.reader.data.ArticleResult
import app.redacted.reader.data.ArticleSource
import app.redacted.reader.model.Article
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ReaderState {
    data object Loading : ReaderState

    data class Shown(val article: Article) : ReaderState

    data class Problem(val kind: ProblemKind) : ReaderState
}

enum class ProblemKind { NOT_FOUND, OFFLINE, FAILED }

@HiltViewModel(assistedFactory = ReaderViewModel.Factory::class)
class ReaderViewModel @AssistedInject constructor(
    private val articles: ArticleSource,
    @Assisted private val slug: String,
) : ViewModel() {
    private val current = MutableStateFlow<ReaderState>(ReaderState.Loading)
    val state: StateFlow<ReaderState> = current.asStateFlow()
    private var loading: Job? = null

    init {
        load()
    }

    /** Loads the file, again after a problem. While it is loading, nothing more happens. */
    fun load() {
        if (loading?.isActive == true) return
        current.value = ReaderState.Loading
        loading = viewModelScope.launch {
            current.value = when (val result = articles.open(slug)) {
                is ArticleResult.Ready -> ReaderState.Shown(result.article)
                ArticleResult.NotFound -> ReaderState.Problem(ProblemKind.NOT_FOUND)
                ArticleResult.Offline -> ReaderState.Problem(ProblemKind.OFFLINE)
                ArticleResult.Failed -> ReaderState.Problem(ProblemKind.FAILED)
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(slug: String): ReaderViewModel
    }
}
