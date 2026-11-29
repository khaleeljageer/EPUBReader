package com.example.sampleepub.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jskaleel.epub.EpubBook
import com.jskaleel.epub.EpubImportError
import com.jskaleel.epub.EpubImportResult
import com.jskaleel.epub.EpubLibrary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LibraryEvent {
    data class Open(val book: EpubBook) : LibraryEvent

    data class ImportFailed(val error: EpubImportError) : LibraryEvent
}

/** The sample host app's library: everything comes from the reader library's public [EpubLibrary]. */
@HiltViewModel
class LibraryViewModel @Inject constructor(private val library: EpubLibrary) : ViewModel() {
    val books: StateFlow<List<EpubBook>?> = library.books.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    private val eventChannel = Channel<LibraryEvent>(Channel.BUFFERED)
    val events: Flow<LibraryEvent> = eventChannel.receiveAsFlow()

    /** Imports [uri] and opens it (from the picker, a file manager or a share). */
    fun importAndOpen(uri: Uri) {
        viewModelScope.launch {
            _importing.value = true
            val event = when (val result = library.import(uri)) {
                is EpubImportResult.Success -> LibraryEvent.Open(result.book)
                is EpubImportResult.Failure -> LibraryEvent.ImportFailed(result.error)
            }
            _importing.value = false
            eventChannel.send(event)
        }
    }

    fun delete(book: EpubBook) {
        viewModelScope.launch { library.delete(book.id) }
    }
}
