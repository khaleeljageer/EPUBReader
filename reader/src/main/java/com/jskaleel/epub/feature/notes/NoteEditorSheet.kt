package com.jskaleel.epub.feature.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.component.HighlightColorDot
import com.jskaleel.epub.designsystem.component.SheetHandle
import com.jskaleel.epub.designsystem.preview.ReadingThemePreviewProvider
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.designsystem.theme.Radius
import com.jskaleel.epub.designsystem.theme.ReaderColors
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Sizes
import com.jskaleel.epub.designsystem.theme.Spacing
import com.jskaleel.epub.designsystem.theme.fill
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.model.ReadingTheme

private const val NOTE_LINES = 5

/** Add or edit a note (CLAUDE.md §6.6). A modal sheet with a 38 % scrim. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NoteEditorSheet(
    state: NoteEditorState,
    onChange: ((NoteEditorState) -> NoteEditorState) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(
        onDismissRequest = onCancel,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = Radius.sheetTop, topEnd = Radius.sheetTop),
        containerColor = ReaderTheme.colors.sheet,
        contentColor = ReaderTheme.colors.text,
        tonalElevation = 0.dp,
        scrimColor = ReaderColors.NoteScrim,
        dragHandle = { SheetHandle(Modifier.padding(top = Spacing.s8)) },
    ) {
        NoteEditorContent(state, onChange, onCancel, onSave)
    }
}

@Composable
internal fun NoteEditorContent(
    state: NoteEditorState,
    onChange: ((NoteEditorState) -> NoteEditorState) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val typography = ReaderTheme.typography
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, bottom = Spacing.s28),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.epub_cancel), style = typography.body, color = colors.muted)
            }
            Text(
                text = stringResource(
                    if (state.isEditing) R.string.epub_note_edit_title else R.string.epub_note_add_title,
                ),
                style = typography.titleMedium,
                color = colors.text,
                modifier = Modifier.weight(1f).semantics { heading() },
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = onSave) {
                Text(
                    stringResource(R.string.epub_save),
                    style = typography.body.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accent,
                )
            }
        }

        QuoteBox(state)

        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            Text(stringResource(R.string.epub_your_note), style = typography.label, color = colors.muted)
            OutlinedTextField(
                value = state.note,
                onValueChange = { text -> onChange { it.copy(note = text) } },
                modifier = Modifier.fillMaxWidth(),
                textStyle = typography.bookExcerpt.copy(color = colors.text),
                placeholder = {
                    Text(
                        stringResource(R.string.epub_note_placeholder),
                        style = typography.bookExcerpt,
                        color = colors.muted,
                    )
                },
                minLines = NOTE_LINES,
                maxLines = NOTE_LINES * 2,
                shape = RoundedCornerShape(Radius.quoteBox),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.divider,
                    cursorColor = colors.accent,
                ),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.epub_highlight_colour), style = typography.label, color = colors.muted)
            Row(Modifier.selectableGroup()) {
                HighlightColor.entries.forEach { color ->
                    HighlightColorDot(
                        color = color,
                        selected = color == state.color,
                        onClick = { onChange { it.copy(color = color) } },
                        targetSize = Sizes.selectionDotTarget,
                        dotSize = Sizes.noteDot,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.touchTarget)
                .toggleable(
                    value = state.alsoBookmark,
                    role = Role.Checkbox,
                    onValueChange = { checked -> onChange { it.copy(alsoBookmark = checked) } },
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s12),
        ) {
            Checkbox(
                checked = state.alsoBookmark,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(checkedColor = colors.accent, uncheckedColor = colors.muted),
            )
            Text(stringResource(R.string.epub_also_bookmark), style = typography.bodySmall, color = colors.text)
        }
    }
}

@Composable
private fun QuoteBox(state: NoteEditorState) {
    val colors = ReaderTheme.colors
    val typography = ReaderTheme.typography
    val label = when {
        state.chapterTitle != null && state.page != null ->
            stringResource(R.string.epub_quote_chapter_page, state.chapterTitle, state.page)

        state.page != null -> stringResource(R.string.epub_page_label, state.page)

        else -> state.chapterTitle
    }
    val fill = state.color.fill(colors.isDark)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.quoteBox))
            .background(colors.chip)
            .padding(horizontal = Spacing.s16, vertical = Spacing.s14),
        verticalArrangement = Arrangement.spacedBy(Spacing.s6),
    ) {
        if (label != null) Text(label, style = typography.caption, color = colors.muted)
        Text(
            text = buildAnnotatedString { withStyle(SpanStyle(background = fill)) { append(state.quote) } },
            style = typography.bookExcerpt,
            color = colors.text,
            maxLines = 6,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun NoteEditorPreview(@PreviewParameter(ReadingThemePreviewProvider::class) theme: ReadingTheme) {
    EpubTheme(theme) {
        Column(Modifier.background(ReaderTheme.colors.sheet).padding(top = Spacing.s16)) {
            NoteEditorContent(
                state = NoteEditorState(
                    quote = "சமீபத்தில் இயல்பாக வரக்கூடிய செய்திகளில் ஒன்று பாலியல் வன்முறை.",
                    chapterTitle = "அன்பு",
                    page = 12,
                    color = HighlightColor.YELLOW,
                    note = "",
                    alsoBookmark = true,
                    highlightId = null,
                    location = BookLocation("{}"),
                ),
                onChange = {},
                onCancel = {},
                onSave = {},
            )
        }
    }
}
