package com.jskaleel.reader.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

/**
 * Created by Khaleel Jageer on 28/11/22.
 */
@Composable
fun ReaderScreenRoute(viewModel: ReaderViewModel) {
    val uiState by viewModel.uiState.collectAsState()

    FullScreenReader(
        loading = uiState.loading
    )
}