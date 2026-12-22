package app.redacted.reader.original

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.redacted.reader.data.ReadingRecord
import app.redacted.reader.model.outsideFile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Puts the files of other wikis, which are read as web pages, on the record like any other file. */
@HiltViewModel
class OutsideViewModel @Inject constructor(private val record: ReadingRecord) : ViewModel() {
    /** The page [url] came up. A page that is no file isn't noted. */
    fun shown(url: String) {
        val file = outsideFile(url) ?: return
        viewModelScope.launch { withContext(NonCancellable) { record.open(file, null) } }
    }
}
