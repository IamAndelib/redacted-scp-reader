package app.redacted.reader.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.redacted.reader.model.ReaderAlignment
import app.redacted.reader.model.ReaderFont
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
            val new = change(read(saved)).inRange()
            new.theme?.let { saved[THEME] = it.name } ?: saved.remove(THEME)
            saved[MODE] = new.mode.name
            saved[OTHER_PICTURES] = new.otherPictures
            saved[TEXT_SIZE] = new.textSize
            saved[FONT] = new.font.name
            saved[ALIGNMENT] = new.alignment.name
            saved[LINE_SPACING] = new.lineSpacing
            saved[LETTER_SPACING] = new.letterSpacing
            saved[MARGINS] = new.margins
            saved[PARAGRAPH_GAP] = new.paragraphGap
            saved[BRIGHTNESS] = new.brightness
            saved[WARMTH] = new.warmth
        }
    }

    /** A value this version doesn't know, such as a removed theme, falls back to the default. */
    private fun read(saved: Preferences): ReaderSettings {
        val default = ReaderSettings()
        return ReaderSettings(
            theme = ReaderTheme.entries.find { it.name == saved[THEME] },
            mode = ReadingMode.entries.find { it.name == saved[MODE] } ?: default.mode,
            textSize = saved[TEXT_SIZE] ?: default.textSize,
            otherPictures = saved[OTHER_PICTURES] ?: default.otherPictures,
            font = ReaderFont.entries.find { it.name == saved[FONT] } ?: default.font,
            alignment = ReaderAlignment.entries.find { it.name == saved[ALIGNMENT] } ?: default.alignment,
            lineSpacing = saved[LINE_SPACING] ?: default.lineSpacing,
            letterSpacing = saved[LETTER_SPACING] ?: default.letterSpacing,
            margins = saved[MARGINS] ?: default.margins,
            paragraphGap = saved[PARAGRAPH_GAP] ?: default.paragraphGap,
            brightness = saved[BRIGHTNESS] ?: default.brightness,
            warmth = saved[WARMTH] ?: default.warmth,
        ).inRange()
    }

    internal companion object {
        val THEME = stringPreferencesKey("theme")
        val MODE = stringPreferencesKey("mode")
        val OTHER_PICTURES = booleanPreferencesKey("other_pictures")
        val TEXT_SIZE = intPreferencesKey("text_size")
        val FONT = stringPreferencesKey("font")
        val ALIGNMENT = stringPreferencesKey("alignment")
        val LINE_SPACING = intPreferencesKey("line_spacing")
        val LETTER_SPACING = intPreferencesKey("letter_spacing")
        val MARGINS = intPreferencesKey("margins")
        val PARAGRAPH_GAP = intPreferencesKey("paragraph_gap")
        val BRIGHTNESS = intPreferencesKey("brightness")
        val WARMTH = intPreferencesKey("warmth")
    }
}
