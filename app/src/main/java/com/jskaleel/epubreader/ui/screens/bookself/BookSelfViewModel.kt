package com.jskaleel.epubreader.ui.screens.bookself

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import javax.inject.Inject

/**
 * Created by Khaleel Jageer on 27/11/22.
 */
@HiltViewModel
class BookSelfViewModel @Inject constructor(
    @ApplicationContext context: Context
) : ViewModel() {
    private val viewModelState = MutableStateFlow(BookSelfViewModelState())

    val uiState = viewModelState.map {
        it.toUiState()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = viewModelState.value.toUiState()
    )

    init {
        viewModelState.update { it.copy(books = getBooks()) }
    }

    private fun getBooks(): List<Book> {
        return listOf(
            Book(
                name = "Communist Manifesto",
                path = "file:///android_asset/communist_manifesto.epub",
                bookId = "58575080-6ed1-11ed-a1eb-0242ac120002"
            ),
            Book(
                name = "CPM Party Program",
                path = "file:///android_asset/cpim_party_program.epub",
                bookId = "585756b6-6ed1-11ed-a1eb-0242ac120002"
            ),
            Book(
                name = "CPM Party Constitution",
                path = "file:///android_asset/cpim_constitution_tamil.epub",
                bookId = "58575814-6ed1-11ed-a1eb-0242ac120002"
            ),
        )
    }
}

data class Book(
    val name: String,
    val path: String,
    val bookId: String,
)

data class BookSelfViewModelState(
    val books: List<Book> = emptyList(),
) {
    fun toUiState() = BookSelfUiState(
        books = books
    )
}

data class BookSelfUiState(
    val books: List<Book>
)