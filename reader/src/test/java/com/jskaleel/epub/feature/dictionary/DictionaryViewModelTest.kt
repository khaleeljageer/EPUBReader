package com.jskaleel.epub.feature.dictionary

import com.jskaleel.epub.data.dictionary.DictionaryRepository
import com.jskaleel.epub.feature.dictionary.DictionaryUiState.Lookup
import com.jskaleel.epub.model.DictionaryResult
import com.jskaleel.epub.model.MeaningGroup
import com.jskaleel.epub.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DictionaryViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val answers = mutableMapOf<String, CompletableDeferred<DictionaryResult>>()
    private val viewModel = DictionaryViewModel(
        object : DictionaryRepository {
            override suspend fun lookUp(term: String) = answers.getValue(term).await()
        },
    )

    private fun found(word: String) = DictionaryResult(word, listOf(MeaningGroup("general", listOf("x"))), emptyList())

    @Test
    fun `loads, then shows the meaning`() = runTest(main.dispatcher) {
        answers["a"] = CompletableDeferred()
        viewModel.lookUp("a")
        advanceUntilIdle()
        assertEquals(DictionaryUiState("a", Lookup.Loading), viewModel.uiState.value)

        answers.getValue("a").complete(found("a"))
        advanceUntilIdle()
        assertEquals(DictionaryUiState("a", Lookup.Found(found("a"))), viewModel.uiState.value)
    }

    @Test
    fun `an empty result is not found`() = runTest(main.dispatcher) {
        answers["a"] = CompletableDeferred(DictionaryResult("a", emptyList(), emptyList()))
        viewModel.lookUp("a")
        advanceUntilIdle()
        assertEquals(Lookup.NotFound, viewModel.uiState.value?.lookup)
    }

    @Test
    fun `a failure can be retried`() = runTest(main.dispatcher) {
        answers["a"] = CompletableDeferred<DictionaryResult>().apply { completeExceptionally(IOException("offline")) }
        viewModel.lookUp("a")
        advanceUntilIdle()
        assertEquals(Lookup.Failed, viewModel.uiState.value?.lookup)

        answers["a"] = CompletableDeferred(found("a"))
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(Lookup.Found(found("a")), viewModel.uiState.value?.lookup)
    }

    @Test
    fun `an answer after closing doesn't reopen the sheet`() = runTest(main.dispatcher) {
        answers["a"] = CompletableDeferred()
        viewModel.lookUp("a")
        advanceUntilIdle()
        viewModel.close()
        answers.getValue("a").complete(found("a"))
        advanceUntilIdle()
        assertNull(viewModel.uiState.value)
    }
}
