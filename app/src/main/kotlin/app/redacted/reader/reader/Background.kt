package app.redacted.reader.reader

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Inject

/** Where work goes that would hold up the screen. Tests bring their own. */
class Background(val dispatcher: CoroutineDispatcher) {
    @Inject constructor() : this(Dispatchers.Default)
}
