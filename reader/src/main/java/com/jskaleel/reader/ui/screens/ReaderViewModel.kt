package com.jskaleel.reader.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jskaleel.reader.data.model.Arguments
import com.jskaleel.reader.data.model.Source
import com.jskaleel.reader.data.repository.BookRepository
import com.jskaleel.reader.data.repository.ReaderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Created by Khaleel Jageer on 28/11/22.
 */
@HiltViewModel
class ReaderViewModel @Inject constructor(
    private val bookRepository: BookRepository,
    private val readerRepository: ReaderRepository
) : ViewModel() {

    fun setUp(arguments: Arguments) {
        viewModelState.update { it.copy(loading = true) }
        when (arguments.path?.isNotBlank()) {
            true -> {
                importBook(arguments.path, arguments.source)
            }
            else -> {}
        }
    }

    private fun importBook(path: String, source: Source) {
        viewModelScope.launch {
            when (source) {
                Source.ASSET -> readerRepository.copyFromAsset(path)
                Source.STORAGE -> readerRepository.copyFromStorage(path)
            }
        }
    }

    private val viewModelState = MutableStateFlow(ReaderViewModelViewModelState())
    val uiState = viewModelState.map {
        it.toUiState()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = viewModelState.value.toUiState()
    )
}

data class ReaderViewModelViewModelState(
    val loading: Boolean = false,
) {
    fun toUiState() = ReaderViewModelUiState(
        loading = loading,
    )
}

data class ReaderViewModelUiState(
    val loading: Boolean,
)