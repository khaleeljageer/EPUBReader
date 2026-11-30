package com.jskaleel.epub.feature.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Spacing
import com.jskaleel.epub.engine.OpenBookError

/** Shown instead of the book when it can't be opened (CLAUDE.md §12: never crash on a bad EPUB). */
@Composable
internal fun OpenErrorContent(error: OpenBookError, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val message = when (error) {
        OpenBookError.NotFound -> R.string.epub_error_not_found
        OpenBookError.AccessDenied -> R.string.epub_error_access_denied
        OpenBookError.UnsupportedFormat -> R.string.epub_error_unsupported
        is OpenBookError.Corrupted -> R.string.epub_error_corrupted
    }
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(Spacing.screenHorizontal),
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
