package app.redacted.reader.reader

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.redacted.reader.R
import app.redacted.reader.archive.StackSource
import app.redacted.reader.archive.Stacks
import app.redacted.reader.data.ArticleResult
import app.redacted.reader.data.ArticleSource
import app.redacted.reader.data.ReadingRecord
import app.redacted.reader.data.SettingsSource
import app.redacted.reader.model.Article
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.fileNumber
import app.redacted.reader.model.seriesOf
import app.redacted.reader.model.tidied
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ReaderState {
    data object Loading : ReaderState

    /** [resume] is where the reader stopped, if they started it; [revised] says the text changed since they opened it.
     * Another [version] is another page from the wiki: rows and pixels of one mean nothing in the other. */
    data class Shown(val article: Article, val resume: Resume? = null, val revised: Boolean = false, val version: Int = 0) : ReaderState

    data class Problem(val kind: ProblemKind) : ReaderState
}

/** What went wrong, as the archive stamps it, and in a short line under the stamp. */
enum class ProblemKind(@param:StringRes val stamp: Int, @param:StringRes val message: Int) {
    NOT_FOUND(R.string.stamp_not_found, R.string.problem_not_found),
    OFFLINE(R.string.stamp_offline, R.string.problem_offline),
    FAILED(R.string.stamp_failed, R.string.problem_failed),
}

/** A file is opened at its summary, or at its text when the reader has seen what it is. */
enum class Stage { SUMMARY, READING }

/** Another file that a link in this one leads to. */
data class Reference(val slug: String, val state: ReaderState)

@HiltViewModel(assistedFactory = ReaderViewModel.Factory::class)
class ReaderViewModel @AssistedInject constructor(
    private val articles: ArticleSource,
    private val settingsSource: SettingsSource,
    private val record: ReadingRecord,
    private val source: StackSource,
    private val saved: SavedStateHandle,
    private val background: Background,
    @Assisted private val slug: String,
) : ViewModel() {
    /** Null until they are read. */
    val settings: StateFlow<ReaderSettings?> = settingsSource.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val current = MutableStateFlow<ReaderState>(ReaderState.Loading)
    val state: StateFlow<ReaderState> = current.asStateFlow()
    private var loading: Job? = null

    /** Done once the shown file is on the record. */
    private val noted = Job()
    private val progress = ReadingProgress(record, background, slug)

    private val copy = MutableStateFlow<Long?>(null)

    /** From when the shown text is, in milliseconds, when the wiki couldn't be asked for a newer one. */
    val copyFrom: StateFlow<Long?> = copy.asStateFlow()

    private val asking = MutableStateFlow(true)

    /** Whether something of the page may still come from the wiki, such as the code of a lock. */
    val declassifying: StateFlow<Boolean> = asking.asStateFlow()

    /** What the archive knows of the files this one names. Null until it is read. */
    val stacks: StateFlow<Stacks?> = source.stacks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STAYS), null)
    private val card = MutableStateFlow<Reference?>(null)

    /** What the card about a link shows, null when there is no card. */
    val reference: StateFlow<Reference?> = card.asStateFlow()
    private var referring: Job? = null

    init {
        load()
        saved.get<String>(REFERENCE)?.let(::refer)
    }

    /** Loads the file, again after a problem. While it is loading, nothing more happens. */
    fun load() {
        if (loading?.isActive == true) return
        current.value = ReaderState.Loading
        asking.value = true
        loading = viewModelScope.launch {
            val state = stateOf(slug, progress)
            current.value = state
            // Also when the reader leaves at once: a file they saw is on the record.
            if (state is ReaderState.Shown) {
                withContext(NonCancellable) {
                    record.open(slug, state.article.classes.firstOrNull()?.main)
                    noted.complete()
                }
            }
            // Only now, so that the file itself doesn't share the connection with ten lists; apart, so that it can be tried again.
            viewModelScope.launch {
                if (state is ReaderState.Shown) {
                    // First: a newer text that comes is for the next time, and its frames are not this one's.
                    showFrames()
                    copy.value = articles.refresh(slug)
                }
                source.refresh(fileNumber(slug)?.toIntOrNull()?.let(::seriesOf) ?: 0)
            }
        }
    }

    /** Puts what the authors' own frames hold in its place when it comes. The rows stay the same, so the reader stays where they are. */
    private suspend fun showFrames() {
        asking.value = true
        try {
            val article = articles.withFrames(slug)?.run { copy(blocks = blocks.tidied()) } ?: return
            // A missing part can have come in the meantime.
            current.update {
                if (it is ReaderState.Shown &&
                    it.article.blocks.size == article.blocks.size
                ) {
                    it.copy(article = article)
                } else {
                    it
                }
            }
        } finally {
            asking.value = false
        }
    }

    /** Asks again for the part that is missing. What is shown stays until there is more of it. */
    suspend fun retrieve() {
        if (loading?.isActive == true) return
        viewModelScope.launch {
            val state = stateOf(slug, progress)
            if (state is ReaderState.Shown) {
                current.value = state
                // Apart: the part is there, whatever its frames hold.
                viewModelScope.launch { showFrames() }
            }
        }.also { loading = it }.join()
    }

    /** The page came to rest at [spot], or is being left: then this still ends what it began. */
    fun reached(spot: ReachedPlace) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                // How far they are is noted beside the file, which has to be on the record first.
                noted.join()
                progress.reached(spot)
            }
        }
    }

    fun change(settings: (ReaderSettings) -> ReaderSettings) {
        viewModelScope.launch { settingsSource.update(settings) }
    }

    private suspend fun stateOf(slug: String, progress: ReadingProgress): ReaderState = when (val result = articles.open(slug)) {
        is ArticleResult.Ready -> {
            val article = result.article.run { copy(blocks = blocks.tidied()) }
            ReaderState.Shown(article, progress.resume(article), result.revised, result.version)
        }

        ArticleResult.NotFound -> ReaderState.Problem(ProblemKind.NOT_FOUND)

        ArticleResult.Offline -> ReaderState.Problem(ProblemKind.OFFLINE)

        ArticleResult.Failed -> ReaderState.Problem(ProblemKind.FAILED)
    }

    /** Shows the card about another file, or tries again to load it. */
    fun refer(to: String) {
        referring?.cancel()
        saved[REFERENCE] = to
        card.value = Reference(to, ReaderState.Loading)
        referring = viewModelScope.launch {
            val state = stateOf(to, ReadingProgress(record, background, to))
            card.update { if (it?.slug == to) Reference(to, state) else it }
        }
    }

    fun closeReference() {
        referring?.cancel()
        followReference()
    }

    /** The reader goes to that file. It goes on loading, and its own screen gets what comes of it. */
    fun followReference() {
        saved.remove<String>(REFERENCE)
        card.value = null
    }

    @AssistedFactory
    interface Factory {
        fun create(slug: String): ReaderViewModel
    }

    private companion object {
        const val REFERENCE = "reference"
        const val STAYS = 5_000L
    }
}
