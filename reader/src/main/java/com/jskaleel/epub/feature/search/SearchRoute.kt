package com.jskaleel.epub.feature.search

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Search as a full-screen layer over the Reader. Opens with the keyboard up, or with [initialQuery] filled in. */
@Composable
internal fun SearchRoute(initialQuery: String?, onClose: () -> Unit, viewModel: SearchViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(initialQuery) {
        if (!initialQuery.isNullOrBlank()) viewModel.setQuery(initialQuery) else focusRequester.requestFocus()
    }
    SearchScreen(
        state = state,
        actions = SearchActions(
            onBack = onClose,
            onQuery = viewModel::setQuery,
            onSubmit = viewModel::submit,
            onScope = viewModel::setScope,
            onToggleWholeWord = viewModel::toggleWholeWord,
            onOpen = { result ->
                viewModel.open(result)
                onClose()
            },
            onLoadMore = viewModel::loadMore,
        ),
        focusRequester = focusRequester,
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
    )
}
