package app.redacted.reader.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.ReaderTheme
import app.redacted.reader.model.ReadingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Where the screens get the reader's settings. */
interface SettingsSource {
    val settings: Flow<ReaderSettings>

    suspend fun update(change: (ReaderSettings) -> ReaderSettings)
}

/** The reader's settings, saved on the phone. */
@Singleton
class ReaderSettingsRepository @Inject constructor(private val store: DataStore<Preferences>) : SettingsSource {
    override val settings: Flow<ReaderSettings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map(::read)

    override suspend fun update(change: (ReaderSettings) -> ReaderSettings) {
        store.edit { saved ->
            val new = change(read(saved))
            new.theme?.let { saved[THEME] = it.name } ?: saved.remove(THEME)
            saved[MODE] = new.mode.name
            saved[OTHER_PICTURES] = new.otherPictures
            saved[PLAIN_CLIPPINGS] = new.plainClippings
            saved[TEXT_SIZE] = new.textSize.coerceIn(ReaderSettings.TEXT_SIZES)
        }
    }

    /** A value this version doesn't know, such as a removed theme, falls back to the default. */
    private fun read(saved: Preferences): ReaderSettings {
        val default = ReaderSettings()
        return ReaderSettings(
            theme = ReaderTheme.entries.find { it.name == saved[THEME] },
            mode = ReadingMode.entries.find { it.name == saved[MODE] } ?: default.mode,
            textSize = saved[TEXT_SIZE]?.coerceIn(ReaderSettings.TEXT_SIZES) ?: default.textSize,
            otherPictures = saved[OTHER_PICTURES] ?: default.otherPictures,
            plainClippings = saved[PLAIN_CLIPPINGS] ?: default.plainClippings,
        )
    }

    internal companion object {
        val THEME = stringPreferencesKey("theme")
        val MODE = stringPreferencesKey("mode")
        val OTHER_PICTURES = booleanPreferencesKey("other_pictures")
        val PLAIN_CLIPPINGS = booleanPreferencesKey("plain_clippings")
        val TEXT_SIZE = intPreferencesKey("text_size")
    }
}
