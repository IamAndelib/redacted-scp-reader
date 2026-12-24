package app.redacted.reader.data

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.redacted.reader.model.ReaderAlignment
import app.redacted.reader.model.ReaderFont
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.ReaderTheme
import app.redacted.reader.model.ReadingMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReaderSettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.store() = settingsStore(backgroundScope) { folder.root.resolve("test.preferences_pb") }

    @Test
    fun `starts with the defaults`() = runTest {
        assertEquals(ReaderSettings(), ReaderSettingsRepository(store()).settings.first())
    }

    @Test
    fun `saves a change and keeps the text size readable`() = runTest {
        val repository = ReaderSettingsRepository(store())
        repository.update { it.copy(theme = ReaderTheme.SEPIA, mode = ReadingMode.PAGES, textSize = 99) }
        assertEquals(ReaderSettings(ReaderTheme.SEPIA, ReadingMode.PAGES, 32), repository.settings.first())
    }

    @Test
    fun `pictures from other servers wait until the reader says so`() = runTest {
        val repository = ReaderSettingsRepository(store())
        assertFalse(repository.settings.first().otherPictures)
        repository.update { it.copy(otherPictures = true) }
        assertTrue(repository.settings.first().otherPictures)
    }

    @Test
    fun `every reading setting is still there after a restart`() = runTest {
        val store = store()
        val chosen = ReaderSettings(
            font = ReaderFont.ATKINSON,
            alignment = ReaderAlignment.JUSTIFIED,
            lineSpacing = 20,
            letterSpacing = 5,
            margins = 40,
            paragraphGap = 8,
            brightness = 30,
            warmth = 60,
        )
        ReaderSettingsRepository(store).update { chosen }
        assertEquals(chosen, ReaderSettingsRepository(store).settings.first())
    }

    @Test
    fun `a value out of its range or unknown never reaches the page`() = runTest {
        val store = store()
        store.edit {
            it[ReaderSettingsRepository.FONT] = "WINGDINGS"
            it[ReaderSettingsRepository.ALIGNMENT] = "DIAGONAL"
            it[ReaderSettingsRepository.BRIGHTNESS] = 0
            it[ReaderSettingsRepository.MARGINS] = 900
        }
        assertEquals(ReaderSettings(brightness = 10, margins = 48), ReaderSettingsRepository(store).settings.first())
    }

    @Test
    fun `ignores a saved theme it doesn't know`() = runTest {
        val store = store()
        store.edit { it[ReaderSettingsRepository.THEME] = "HOLOGRAM" }
        assertNull(ReaderSettingsRepository(store).settings.first().theme)
    }

    @Test
    fun `following the phone again forgets the choice`() = runTest {
        val repository = ReaderSettingsRepository(store())
        repository.update { it.copy(theme = ReaderTheme.SEPIA) }
        repository.update { it.copy(theme = null) }
        assertNull(repository.settings.first().theme)
    }

    @Test
    fun `a choice saved by an earlier version is still read`() = runTest {
        val store = store()
        store.edit { it[stringPreferencesKey("theme")] = "TERMINAL" }
        assertEquals(ReaderTheme.TERMINAL, ReaderSettingsRepository(store).settings.first().theme)
    }

    @Test
    fun `starts over when the saved file is damaged`() = runTest {
        val file = folder.root.resolve("damaged.preferences_pb").apply { writeBytes(ByteArray(64) { 0xFF.toByte() }) }
        val repository = ReaderSettingsRepository(settingsStore(backgroundScope) { file })
        assertEquals(ReaderSettings(), repository.settings.first())
        repository.update { it.copy(textSize = 20) }
        assertEquals(20, repository.settings.first().textSize)
    }
}
