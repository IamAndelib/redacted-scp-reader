package app.redacted.reader.query

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.redacted.reader.archive.OpenFile

/** Finds a file by its number or the words of its title. */
@Composable
fun QueryScreen(onOpen: OpenFile, onBack: () -> Unit) {
    val model = hiltViewModel<QueryViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val field = rememberTextFieldState()
    LaunchedEffect(model) { snapshotFlow { field.text.toString() }.collect(model::type) }
    val actions = QueryActions(
        onOpen = { slug, from ->
            keyboard?.hide()
            model.opened()
            onOpen(slug, from)
        },
        model::forget,
        model::forgetAll,
        onBack,
    )
    // The field is there at once, also while the titles are being read.
    QueryPage(state ?: QueryState(last = null), field, actions)
}
