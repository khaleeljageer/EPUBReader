package com.jskaleel.epub.feature.dictionary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jskaleel.epub.data.dictionary.DictionaryRepository
import com.jskaleel.epub.model.DictionaryResult
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

/** The dictionary sheet for one [term]. */
internal data class DictionaryUiState(val term: String, val lookup: Lookup) {
    sealed interface Lookup {
        data object Loading : Lookup
        data class Found(val result: DictionaryResult) : Lookup
        data object NotFound : Lookup
        data object Failed : Lookup
    }
}

/** Looks up the selected word. The state is null while the sheet is closed. */
@HiltViewModel
internal class DictionaryViewModel @Inject constructor(private val dictionary: DictionaryRepository) : ViewModel() {
    private val _uiState = MutableStateFlow<DictionaryUiState?>(null)
    val uiState: StateFlow<DictionaryUiState?> = _uiState.asStateFlow()

    private var job: Job? = null

    fun lookUp(term: String) {
        job?.cancel()
        _uiState.value = DictionaryUiState(term, DictionaryUiState.Lookup.Loading)
        job = viewModelScope.launch {
            val lookup = try {
                val result = dictionary.lookUp(term)
                if (result.isEmpty) DictionaryUiState.Lookup.NotFound else DictionaryUiState.Lookup.Found(result)
            } catch (e: IOException) {
                Timber.w(e, "Dictionary lookup failed")
                DictionaryUiState.Lookup.Failed
            }
            _uiState.value = DictionaryUiState(term, lookup)
        }
    }

    fun retry() {
        _uiState.value?.let { lookUp(it.term) }
    }

    fun close() {
        job?.cancel()
        _uiState.value = null
    }
}
