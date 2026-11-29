package com.jskaleel.epub.feature.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.data.settings.ReaderSettingsRepository
import com.jskaleel.epub.engine.BookOpener
import com.jskaleel.epub.engine.OpenBookError
import com.jskaleel.epub.engine.OpenBookResult
import com.jskaleel.epub.engine.OpenedBook
import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.ui.EpubReaderActivity
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal sealed interface OpenState {
    data object Loading : OpenState

    data class Failed(val error: OpenBookError) : OpenState

    data class Ready(val book: OpenedBook) : OpenState
}

@HiltViewModel
internal class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val bookOpener: BookOpener,
    settingsRepository: ReaderSettingsRepository,
) : ViewModel() {
    private val config: EpubReaderConfig? = savedStateHandle[EpubReaderActivity.EXTRA_CONFIG]

    private val _openState = MutableStateFlow<OpenState>(OpenState.Loading)
    val openState: StateFlow<OpenState> = _openState.asStateFlow()

    val settings: StateFlow<ReaderSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, ReaderSettings.DEFAULT)

    init {
        viewModelScope.launch {
            val config = config ?: run {
                _openState.value = OpenState.Failed(OpenBookError.NotFound)
                return@launch
            }
            // Wait for the stored settings so the first page is laid out once, with the right font and size.
            settingsRepository.settings.first()
            _openState.value = when (val result = bookOpener.open(config)) {
                is OpenBookResult.Success -> OpenState.Ready(result.book)
                is OpenBookResult.Failure -> OpenState.Failed(result.error)
            }
        }
    }

    override fun onCleared() {
        (openState.value as? OpenState.Ready)?.book?.close()
    }
}
