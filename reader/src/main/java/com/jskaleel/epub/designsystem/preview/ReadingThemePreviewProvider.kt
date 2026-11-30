package com.jskaleel.epub.designsystem.preview

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.jskaleel.epub.model.ReadingTheme

/** Feeds every reading theme to a preview: `@PreviewParameter(ReadingThemePreviewProvider::class)`. */
internal class ReadingThemePreviewProvider : PreviewParameterProvider<ReadingTheme> {
    override val values: Sequence<ReadingTheme> = ReadingTheme.entries.asSequence()

    override fun getDisplayName(index: Int): String = ReadingTheme.entries[index].name
}
