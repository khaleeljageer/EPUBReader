package com.jskaleel.epub.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.jskaleel.epub.data.settings.DataStoreReaderSettingsRepository
import com.jskaleel.epub.model.BookFont
import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.model.ReadingTheme
import com.jskaleel.epub.model.TtsSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReaderSettingsRepositoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val scope = TestScope(UnconfinedTestDispatcher())
    private val dataStore = PreferenceDataStoreFactory.create(scope = scope.backgroundScope) {
        tmp.newFile("settings.preferences_pb")
    }
    private val repository = DataStoreReaderSettingsRepository(dataStore)

    @Test
    fun `defaults match the spec`() = scope.runTest {
        assertEquals(ReaderSettings.DEFAULT, repository.settings.first())
        assertEquals(BookFont.HIND_MADURAI, ReaderSettings.DEFAULT.font)
        assertEquals(18, ReaderSettings.DEFAULT.fontSizeSp)
        assertEquals(1.8, ReaderSettings.DEFAULT.lineHeight, 0.0)
        assertEquals(24, ReaderSettings.DEFAULT.marginDp)
    }

    @Test
    fun `updates are saved and clamped`() = scope.runTest {
        repository.update { it.copy(theme = ReadingTheme.NIGHT, fontSizeSp = 40, lineHeight = 0.5) }
        val saved = repository.settings.first()
        assertEquals(ReadingTheme.NIGHT, saved.theme)
        assertEquals(28, saved.fontSizeSp)
        assertEquals(1.2, saved.lineHeight, 0.0)
    }

    @Test
    fun `distraction free is off by default, saved, and kept on reset`() = scope.runTest {
        assertEquals(false, repository.settings.first().distractionFree)
        repository.update { it.copy(distractionFree = true) }
        assertEquals(true, repository.settings.first().distractionFree)
        repository.reset()
        assertEquals(true, repository.settings.first().distractionFree)
    }

    @Test
    fun `reset restores reading defaults but keeps tts settings`() = scope.runTest {
        repository.update { it.copy(theme = ReadingTheme.SEPIA, volumeKeysTurnPages = true) }
        repository.updateTts("ta") { it.copy(speed = 1.5) }

        repository.reset()

        val settings = repository.settings.first()
        assertEquals(ReadingTheme.PAPER, settings.theme)
        assertEquals(true, settings.volumeKeysTurnPages)
        assertEquals(1.5, repository.ttsSettings("ta").first().speed, 0.0)
    }

    @Test
    fun `tts settings are per language and region variants share them`() = scope.runTest {
        repository.updateTts("ta-IN") { it.copy(speed = 1.25, pitch = 0.9, voiceId = "voice-a") }
        assertEquals(TtsSettings(1.25, 0.9, "voice-a"), repository.ttsSettings("ta").first())
        assertEquals(TtsSettings.DEFAULT, repository.ttsSettings("en").first())

        repository.updateTts("en") { it.copy(speed = 9.0) }
        assertEquals(2.0, repository.ttsSettings("en").first().speed, 0.0)
    }

    @Test
    fun `unknown or corrupt stored values fall back to defaults`() = scope.runTest {
        dataStore.edit {
            it[stringPreferencesKey("theme")] = "NEON"
            it[stringPreferencesKey("tts_by_language")] = "{not json"
        }
        assertEquals(ReadingTheme.PAPER, repository.settings.first().theme)
        assertEquals(TtsSettings.DEFAULT, repository.ttsSettings("ta").first())
    }
}
