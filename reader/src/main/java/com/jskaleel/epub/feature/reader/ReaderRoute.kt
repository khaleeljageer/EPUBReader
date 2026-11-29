package com.jskaleel.epub.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Spacing
import com.jskaleel.epub.engine.OpenBookError
import com.jskaleel.epub.engine.navigator.EpubNavigatorHost

/** Phase 3: opens the book and shows the paginated navigator. Phase 4 adds the bars, gestures and bookmarks. */
@Composable
internal fun ReaderRoute(onClose: () -> Unit, viewModel: ReaderViewModel = hiltViewModel()) {
    val openState by viewModel.openState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    EpubTheme(settings.theme) {
        Box(Modifier.fillMaxSize().background(ReaderTheme.colors.page)) {
            when (val state = openState) {
                OpenState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                is OpenState.Failed -> OpenErrorContent(state.error, onClose)

                is OpenState.Ready -> EpubNavigatorHost(
                    book = state.book,
                    initialLocation = state.book.book.lastLocation,
                    settings = settings,
                    onNavigatorReady = {},
                    onLocationChanged = { _, _ -> },
                    modifier = Modifier.fillMaxSize().safeDrawingPadding(),
                )
            }
        }
    }
}

@Composable
private fun OpenErrorContent(error: OpenBookError, onClose: () -> Unit) {
    val message = when (error) {
        OpenBookError.NotFound -> R.string.epub_error_not_found
        OpenBookError.AccessDenied -> R.string.epub_error_access_denied
        OpenBookError.UnsupportedFormat -> R.string.epub_error_unsupported
        is OpenBookError.Corrupted -> R.string.epub_error_corrupted
    }
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(Spacing.screenHorizontal),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.epub_error_title),
            style = ReaderTheme.typography.titleMedium,
            color = ReaderTheme.colors.text,
        )
        Text(
            text = stringResource(message),
            style = ReaderTheme.typography.body,
            color = ReaderTheme.colors.muted,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onClose) { Text(stringResource(R.string.epub_close)) }
    }
}
