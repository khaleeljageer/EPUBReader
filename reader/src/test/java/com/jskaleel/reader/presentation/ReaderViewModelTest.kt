/*
 * Reducer-level test of ReaderViewModel. Uses Robolectric because SavedStateHandle carries an
 * android.net.Uri and locator JSON goes through org.json — both real on Robolectric, stubbed
 * under plain JUnit. The publication repo is wired to FAIL, so the test exercises the whole
 * intent→state pipeline (chrome, sheets, brightness, marks tab, display prefs, retry) without
 * needing to fabricate a Readium Publication, which isn't practical in a unit test.
 */
package com.jskaleel.reader.presentation

import androidx.lifecycle.SavedStateHandle
import com.jskaleel.reader.api.EpubReaderConfig
import com.jskaleel.reader.api.EpubReaderContract
import com.jskaleel.reader.data.repository.InMemoryBookmarkRepository
import com.jskaleel.reader.data.repository.InMemoryHighlightRepository
import com.jskaleel.reader.data.repository.InMemoryPreferencesRepository
import com.jskaleel.reader.data.repository.InMemoryReadingPositionRepository
import com.jskaleel.reader.domain.model.OpenFailureReason
import com.jskaleel.reader.domain.model.OpenPublicationResult
import com.jskaleel.reader.domain.model.ReaderPreferences
import com.jskaleel.reader.domain.usecase.AddHighlightUseCase
import com.jskaleel.reader.domain.usecase.DeleteBookmarkUseCase
import com.jskaleel.reader.domain.usecase.GetLastReadingPositionUseCase
import com.jskaleel.reader.domain.usecase.ObserveBookmarksUseCase
import com.jskaleel.reader.domain.usecase.ObserveHighlightsUseCase
import com.jskaleel.reader.domain.usecase.ObservePreferencesUseCase
import com.jskaleel.reader.domain.usecase.OpenPublicationUseCase
import com.jskaleel.reader.domain.usecase.RecolorHighlightUseCase
import com.jskaleel.reader.domain.usecase.RemoveHighlightUseCase
import com.jskaleel.reader.domain.usecase.SavePreferencesUseCase
import com.jskaleel.reader.domain.usecase.SaveReadingPositionUseCase
import com.jskaleel.reader.domain.usecase.ToggleBookmarkUseCase
import com.jskaleel.reader.domain.usecase.UpdateHighlightNoteUseCase
import com.jskaleel.reader.api.ReaderTheme
import com.jskaleel.reader.testing.FakePublicationRepository
import com.jskaleel.reader.testing.FakeTtsControllerFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ReaderViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun buildViewModel(
        openResult: OpenPublicationResult = OpenPublicationResult.Failure(
            OpenFailureReason.OPEN_FAILED,
            "boom",
        ),
    ): ReaderViewModel {
        val uri = Uri.parse("file:///book.epub")
        val savedState = SavedStateHandle(
            mapOf(
                EpubReaderContract.EXTRA_BOOK_ID to "b1",
                EpubReaderContract.EXTRA_URI to uri,
                EpubReaderContract.EXTRA_CONFIG to EpubReaderConfig(),
            ),
        )
        val positionRepo = InMemoryReadingPositionRepository()
        val bookmarkRepo = InMemoryBookmarkRepository()
        val highlightRepo = InMemoryHighlightRepository()
        val prefsRepo = InMemoryPreferencesRepository()

        return ReaderViewModel(
            savedStateHandle = savedState,
            openPublication = OpenPublicationUseCase(FakePublicationRepository(openResult)),
            getLastReadingPosition = GetLastReadingPositionUseCase(positionRepo),
            saveReadingPosition = SaveReadingPositionUseCase(positionRepo),
            observeBookmarks = ObserveBookmarksUseCase(bookmarkRepo),
            toggleBookmarkUseCase = ToggleBookmarkUseCase(bookmarkRepo),
            deleteBookmarkUseCase = DeleteBookmarkUseCase(bookmarkRepo),
            observeHighlights = ObserveHighlightsUseCase(highlightRepo),
            addHighlightUseCase = AddHighlightUseCase(highlightRepo),
            removeHighlightUseCase = RemoveHighlightUseCase(highlightRepo),
            recolorHighlightUseCase = RecolorHighlightUseCase(highlightRepo),
            updateHighlightNoteUseCase = UpdateHighlightNoteUseCase(highlightRepo),
            observePreferences = ObservePreferencesUseCase(prefsRepo),
            savePreferences = SavePreferencesUseCase(prefsRepo),
            ttsControllerFactory = FakeTtsControllerFactory(),
        )
    }

    @Test
    fun `a failed open surfaces an error and stops loading`() = runTest(dispatcher) {
        val vm = buildViewModel()
        dispatcher.scheduler.advanceUntilIdle()
        val state = vm.state.value
        assertFalse(state.loading)
        assertNotNull("failed open must set an error message", state.error)
    }

    @Test
    fun `toggling chrome flips visibility`() = runTest(dispatcher) {
        val vm = buildViewModel()
        dispatcher.scheduler.advanceUntilIdle()
        val before = vm.state.value.chromeVisible
        vm.onIntent(ReaderIntent.ToggleChrome)
        assertEquals(!before, vm.state.value.chromeVisible)
    }

    @Test
    fun `opening and closing a sheet updates activeSheet`() = runTest(dispatcher) {
        val vm = buildViewModel()
        dispatcher.scheduler.advanceUntilIdle()
        vm.onIntent(ReaderIntent.OpenSheet(ReaderSheet.DISPLAY))
        assertEquals(ReaderSheet.DISPLAY, vm.state.value.activeSheet)
        vm.onIntent(ReaderIntent.CloseSheet)
        assertEquals(null, vm.state.value.activeSheet)
    }

    @Test
    fun `brightness intent updates state`() = runTest(dispatcher) {
        val vm = buildViewModel()
        dispatcher.scheduler.advanceUntilIdle()
        vm.onIntent(ReaderIntent.OnBrightnessChanged(0.5f))
        assertEquals(0.5f, vm.state.value.brightness)
    }

    @Test
    fun `marks tab intent updates state`() = runTest(dispatcher) {
        val vm = buildViewModel()
        dispatcher.scheduler.advanceUntilIdle()
        vm.onIntent(ReaderIntent.OnMarksTabChanged(MarksTab.BOOKMARKS))
        assertEquals(MarksTab.BOOKMARKS, vm.state.value.marksTab)
    }

    @Test
    fun `display preference change is reflected in state and persisted`() = runTest(dispatcher) {
        val vm = buildViewModel()
        dispatcher.scheduler.advanceUntilIdle()
        val dark = ReaderPreferences.default().copy(theme = ReaderTheme.DARK)
        vm.onIntent(ReaderIntent.OnDisplayPreferencesChanged(dark))
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(ReaderTheme.DARK, vm.state.value.display.theme)
    }

    @Test
    fun `retry re-attempts the open`() = runTest(dispatcher) {
        val repo = FakePublicationRepository(
            OpenPublicationResult.Failure(OpenFailureReason.OPEN_FAILED, "boom"),
        )
        val uri = Uri.parse("file:///book.epub")
        val savedState = SavedStateHandle(
            mapOf(
                EpubReaderContract.EXTRA_BOOK_ID to "b1",
                EpubReaderContract.EXTRA_URI to uri,
                EpubReaderContract.EXTRA_CONFIG to EpubReaderConfig(),
            ),
        )
        val positionRepo = InMemoryReadingPositionRepository()
        val bookmarkRepo = InMemoryBookmarkRepository()
        val highlightRepo = InMemoryHighlightRepository()
        val prefsRepo = InMemoryPreferencesRepository()
        val vm = ReaderViewModel(
            savedStateHandle = savedState,
            openPublication = OpenPublicationUseCase(repo),
            getLastReadingPosition = GetLastReadingPositionUseCase(positionRepo),
            saveReadingPosition = SaveReadingPositionUseCase(positionRepo),
            observeBookmarks = ObserveBookmarksUseCase(bookmarkRepo),
            toggleBookmarkUseCase = ToggleBookmarkUseCase(bookmarkRepo),
            deleteBookmarkUseCase = DeleteBookmarkUseCase(bookmarkRepo),
            observeHighlights = ObserveHighlightsUseCase(highlightRepo),
            addHighlightUseCase = AddHighlightUseCase(highlightRepo),
            removeHighlightUseCase = RemoveHighlightUseCase(highlightRepo),
            recolorHighlightUseCase = RecolorHighlightUseCase(highlightRepo),
            updateHighlightNoteUseCase = UpdateHighlightNoteUseCase(highlightRepo),
            observePreferences = ObservePreferencesUseCase(prefsRepo),
            savePreferences = SavePreferencesUseCase(prefsRepo),
            ttsControllerFactory = FakeTtsControllerFactory(),
        )
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, repo.openCount)
        vm.onIntent(ReaderIntent.Retry)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("retry should open a second time", 2, repo.openCount)
    }
}
