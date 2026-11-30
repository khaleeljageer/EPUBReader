package com.jskaleel.epub.feature.appearance

import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.model.ReadingTheme
import com.jskaleel.epub.testing.FakeReadableBook
import com.jskaleel.epub.testing.FakeReaderSession
import com.jskaleel.epub.testing.FakeSettingsRepository
import com.jskaleel.epub.testing.MainDispatcherRule
import com.jskaleel.epub.testing.testBook
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppearanceViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private fun viewModel(repository: FakeSettingsRepository, language: String = "en") =
        AppearanceViewModel(repository, FakeReaderSession(FakeReadableBook(testBook(language))))

    @Test
    fun `changes show at once and are saved after the debounce`() = runTest(main.dispatcher) {
        val repository = FakeSettingsRepository()
        val vm = viewModel(repository)
        runCurrent()

        vm.update { it.copy(fontSizeSp = 20) }
        runCurrent()
        assertEquals(20, vm.uiState.value!!.settings.fontSizeSp)
        assertEquals(18, repository.state.value.fontSizeSp)

        advanceTimeBy(61)
        runCurrent()
        assertEquals(20, repository.state.value.fontSizeSp)
    }

    @Test
    fun `the page previews an edit at once and follows the saved settings after the write`() =
        runTest(main.dispatcher) {
            val repository = FakeSettingsRepository()
            val session = FakeReaderSession(FakeReadableBook(testBook("en")))
            val vm = AppearanceViewModel(repository, session)
            runCurrent()

            vm.update { it.copy(fontSizeSp = 20) }
            runCurrent()
            assertEquals(20, session.settingsPreview.value?.fontSizeSp)

            advanceUntilIdle()
            assertEquals(20, repository.state.value.fontSizeSp)
            assertNull(session.settingsPreview.value)
        }

    @Test
    fun `a newer edit keeps previewing while an older one is saved`() = runTest(main.dispatcher) {
        val repository = FakeSettingsRepository()
        val session = FakeReaderSession(FakeReadableBook(testBook("en")))
        val vm = AppearanceViewModel(repository, session)
        runCurrent()

        vm.update { it.copy(fontSizeSp = 20) }
        advanceTimeBy(61)
        runCurrent()
        vm.update { it.copy(fontSizeSp = 21) }
        runCurrent()
        assertEquals(21, session.settingsPreview.value?.fontSizeSp)
    }

    @Test
    fun `rapid repeats collapse into one write`() = runTest(main.dispatcher) {
        val repository = FakeSettingsRepository()
        val vm = viewModel(repository)
        runCurrent()

        repeat(5) { i ->
            vm.update { it.copy(fontSizeSp = 19 + i) }
            advanceTimeBy(20)
        }
        advanceUntilIdle()
        assertEquals(23, repository.state.value.fontSizeSp)
        assertEquals(1, repository.writes)
    }

    @Test
    fun `tamil books get tamil ranges and limits`() = runTest(main.dispatcher) {
        val repository = FakeSettingsRepository(ReaderSettings(lineHeight = 1.3, letterSpacingSp = -0.3))
        val vm = viewModel(repository, language = "ta")
        runCurrent()

        val state = vm.uiState.value!!
        assertEquals(1.6, state.ranges.lineHeight.min, 0.0)
        assertEquals(1.6, state.settings.lineHeight, 0.0)
        assertEquals(0.0, state.settings.letterSpacingSp, 0.0)
    }

    @Test
    fun `reset restores the reading defaults and keeps other preferences`() = runTest(main.dispatcher) {
        val repository = FakeSettingsRepository(
            ReaderSettings(theme = ReadingTheme.NIGHT, fontSizeSp = 26, volumeKeysTurnPages = true),
        )
        val vm = viewModel(repository)
        runCurrent()

        vm.reset()
        advanceUntilIdle()

        val saved = repository.state.value
        assertEquals(ReadingTheme.PAPER, saved.theme)
        assertEquals(18, saved.fontSizeSp)
        assertEquals(true, saved.volumeKeysTurnPages)
    }
}
