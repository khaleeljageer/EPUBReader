package com.jskaleel.epubreader.ui.screens.bookself

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

/**
 * Created by Khaleel Jageer on 28/11/22.
 */
@Composable
fun BookSelfScreenRoute(
    openBook: (String) -> Unit,
    viewModel: BookSelfViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    BookSelfScreen(
        books = uiState.books,
        onItemClick = {
            openBook(it)
        }
    )
}