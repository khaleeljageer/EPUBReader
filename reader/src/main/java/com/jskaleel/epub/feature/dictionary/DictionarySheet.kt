package com.jskaleel.epub.feature.dictionary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.component.SheetHandle
import com.jskaleel.epub.designsystem.preview.ReadingThemePreviewProvider
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.designsystem.theme.Radius
import com.jskaleel.epub.designsystem.theme.ReaderColors
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Sizes
import com.jskaleel.epub.designsystem.theme.Spacing
import com.jskaleel.epub.model.DictionaryResult
import com.jskaleel.epub.model.MeaningGroup
import com.jskaleel.epub.model.ReadingTheme

/** The meaning of the selected word, with a loader until the dictionary answers (CLAUDE.md §6.8). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DictionarySheet(state: DictionaryUiState, onRetry: () -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = Radius.sheetTop, topEnd = Radius.sheetTop),
        containerColor = ReaderTheme.colors.sheet,
        contentColor = ReaderTheme.colors.text,
        tonalElevation = 0.dp,
        scrimColor = ReaderColors.NoteScrim,
        dragHandle = { SheetHandle(Modifier.padding(top = Spacing.s8)) },
    ) {
        DictionaryContent(state, onRetry)
    }
}

@Composable
internal fun DictionaryContent(state: DictionaryUiState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ReaderTheme.colors
    val typography = ReaderTheme.typography
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = Sizes.sheetMaxHeight)
            .padding(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, top = Spacing.s16),
        verticalArrangement = Arrangement.spacedBy(Spacing.s12),
    ) {
        Text(
            state.term,
            style = typography.bookTitleLarge,
            color = colors.text,
            modifier = Modifier.semantics { heading() },
        )
        when (val lookup = state.lookup) {
            DictionaryUiState.Lookup.Loading -> {
                val description = stringResource(R.string.epub_dictionary_loading)
                Message {
                    CircularProgressIndicator(
                        color = colors.accent,
                        modifier = Modifier.semantics { contentDescription = description },
                    )
                }
            }

            is DictionaryUiState.Lookup.Found -> Meanings(lookup.result)

            DictionaryUiState.Lookup.NotFound -> Message {
                MessageText(stringResource(R.string.epub_dictionary_not_found))
            }

            DictionaryUiState.Lookup.Failed -> Message {
                MessageText(stringResource(R.string.epub_dictionary_failed))
                TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.epub_retry), style = typography.settingLabel, color = colors.accent)
                }
            }
        }
    }
}

@Composable
private fun Meanings(result: DictionaryResult) {
    val colors = ReaderTheme.colors
    val typography = ReaderTheme.typography
    SelectionContainer {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = Spacing.s28),
            verticalArrangement = Arrangement.spacedBy(Spacing.s16),
        ) {
            result.groups.forEach { group ->
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                    Text(group.subject, style = typography.label, color = colors.muted)
                    Text(group.meanings.joinToString(", "), style = typography.bookExcerpt, color = colors.text)
                }
            }
            result.articles.forEach { article ->
                Text(
                    article,
                    style = typography.bookExcerpt,
                    color = colors.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.quoteBox))
                        .background(colors.chip)
                        .padding(horizontal = Spacing.s16, vertical = Spacing.s14),
                )
            }
            Text(stringResource(R.string.epub_dictionary_source), style = typography.caption, color = colors.muted)
        }
    }
}

/** The loader or a message, in an area tall enough that the sheet doesn't open as a sliver. */
@Composable
private fun Message(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.dictionaryMessageMinHeight)
            .padding(bottom = Spacing.s28)
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.s8),
        ) { content() }
    }
}

@Composable
private fun MessageText(text: String) {
    Text(
        text,
        style = ReaderTheme.typography.bodySmall,
        color = ReaderTheme.colors.muted,
        textAlign = TextAlign.Center,
    )
}

@Preview(widthDp = 390)
@Composable
private fun DictionaryPreview(@PreviewParameter(ReadingThemePreviewProvider::class) theme: ReadingTheme) {
    EpubTheme(theme) {
        Box(Modifier.background(ReaderTheme.colors.sheet)) {
            DictionaryContent(
                state = DictionaryUiState(
                    "அன்பு",
                    DictionaryUiState.Lookup.Found(
                        DictionaryResult(
                            word = "அன்பு",
                            groups = listOf(
                                MeaningGroup("பொது · general", listOf("love", "kindness", "affection")),
                                MeaningGroup("தத்துவவியல் · philosophy", listOf("eros")),
                            ),
                            articles = listOf("அன்பு\naṉpu,\nபெ. (n.)\n\n1. நேசம்;\naffection."),
                        ),
                    ),
                ),
                onRetry = {},
            )
        }
    }
}
