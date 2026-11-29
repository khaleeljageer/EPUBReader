package com.jskaleel.epub.feature.contents

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.feature.notes.NoteEditorSheet
import kotlinx.coroutines.launch

/** The Contents screen as a full-screen layer over the Reader (the book stays loaded underneath). */
@Composable
internal fun ContentsRoute(
    onClose: () -> Unit,
    /** Tablet side panel: stays open after a jump, so the page next to it changes (list-detail). */
    isSidePanel: Boolean = false,
    modifier: Modifier = Modifier,
    viewModel: ContentsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val noteEditor by viewModel.noteEditor.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(ContentsTab.CONTENTS) }
    var showGoToPage by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    val deletedText = stringResource(R.string.epub_deleted)
    val undoText = stringResource(R.string.epub_undo)
    val exportLabels = NotesExporter.Labels(
        note = stringResource(R.string.epub_action_note),
        page = { resources.getString(R.string.epub_page_label, it) },
        untitledChapter = stringResource(R.string.epub_export_untitled),
    )

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ContentsEffect.Navigated -> if (!isSidePanel) onClose()

                ContentsEffect.Deleted -> scope.launch {
                    val result = snackbar.showSnackbar(deletedText, actionLabel = undoText, withDismissAction = true)
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete()
                }
            }
        }
    }

    Box(modifier.fillMaxHeight().fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing)) {
        ContentsScreen(
            state = state,
            tab = tab,
            actions = ContentsActions(
                onClose = onClose,
                onTab = { tab = it },
                onGoTo = viewModel::goTo,
                onDeleteBookmark = viewModel::deleteBookmark,
                onEditNote = viewModel::editNote,
                onDeleteHighlight = viewModel::deleteHighlight,
                onFilter = viewModel::selectFilter,
                onGoToPage = { showGoToPage = true },
                onExport = {
                    val markdown = NotesExporter.toMarkdown(
                        title = state.title,
                        author = state.author,
                        highlights = state.highlights.map { it.highlight to it.page },
                        labels = exportLabels,
                    )
                    shareText(context, state.title, markdown)
                },
            ),
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    if (showGoToPage) {
        GoToPageDialog(
            pageCount = state.pageCount ?: 0,
            onGo = { page -> viewModel.goToPage(page).also { ok -> if (ok) showGoToPage = false } },
            onDismiss = { showGoToPage = false },
        )
    }
    noteEditor?.let { editor ->
        NoteEditorSheet(
            state = editor,
            onChange = viewModel::updateNote,
            onCancel = viewModel::cancelNote,
            onSave = viewModel::saveNote,
        )
    }
}

@Composable
private fun GoToPageDialog(pageCount: Int, onGo: (Int) -> Boolean, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    val submit = { invalid = !(text.toIntOrNull()?.let(onGo) ?: false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ReaderTheme.colors.sheet,
        title = { Text(stringResource(R.string.epub_go_to_page), style = ReaderTheme.typography.titleMedium) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { value ->
                    text = value.filter(Char::isDigit).take(MAX_PAGE_DIGITS)
                    invalid = false
                },
                singleLine = true,
                label = { Text(stringResource(R.string.epub_go_to_page_hint, pageCount)) },
                isError = invalid,
                supportingText = if (invalid) {
                    { Text(stringResource(R.string.epub_go_to_page_invalid, pageCount)) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            TextButton(onClick = submit) { Text(stringResource(R.string.epub_go), color = ReaderTheme.colors.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.epub_cancel), color = ReaderTheme.colors.muted)
            }
        },
    )
}

private const val MAX_PAGE_DIGITS = 6

private fun shareText(context: Context, title: String, text: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, title)
        .putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}
