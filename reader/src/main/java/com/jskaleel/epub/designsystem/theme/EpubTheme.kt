package com.jskaleel.epub.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * Reader theme. Phase 0 placeholder: Phase 1 derives the colour scheme from the active
 * reading theme (CLAUDE.md §5.1). Dynamic colour stays off.
 */
@Composable
internal fun EpubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(),
        content = content,
    )
}
