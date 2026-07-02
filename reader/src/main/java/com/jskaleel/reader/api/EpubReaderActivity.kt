/*
 * The library's entry-point Activity. Composes everything built so far: the bare reading
 * surface from Phase 3, Phase 4's chrome (animated top bar / bottom toolbar, immersive tap
 * zones, Display sheet), and Phase 5's navigation (TOC and Search sheets).
 *
 * Must be launched via EpubReaderContract (see that file) — ReaderViewModel's SavedStateHandle
 * reads its bookId/uri/config directly out of the launching Intent's extras.
 */
package com.jskaleel.reader.api

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jskaleel.reader.presentation.ReaderEffect
import com.jskaleel.reader.presentation.ReaderIntent
import com.jskaleel.reader.presentation.ReaderSheet
import com.jskaleel.reader.presentation.ReaderState
import com.jskaleel.reader.presentation.ReaderViewModel
import com.jskaleel.reader.presentation.ui.BrightnessOverrideEffect
import com.jskaleel.reader.presentation.ui.ChromeColors
import com.jskaleel.reader.presentation.ui.DisplaySheet
import com.jskaleel.reader.presentation.ui.HighlightPopover
import com.jskaleel.reader.presentation.ui.ImmersiveSystemBarsEffect
import com.jskaleel.reader.presentation.ui.MarksSheet
import com.jskaleel.reader.presentation.ui.NavigatorFragmentHost
import com.jskaleel.reader.presentation.ui.NoteEditorSheet
import com.jskaleel.reader.presentation.ui.ReaderBottomToolbar
import com.jskaleel.reader.presentation.ui.ReaderTopBar
import com.jskaleel.reader.presentation.ui.SearchSheet
import com.jskaleel.reader.presentation.ui.TocSheet
import com.jskaleel.reader.presentation.ui.TtsBar
import com.jskaleel.reader.presentation.ui.rememberChromeColors
import com.jskaleel.reader.presentation.ui.tapZones
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest

@AndroidEntryPoint
class EpubReaderActivity : FragmentActivity() {

    private val viewModel: ReaderViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        onBackPressedDispatcher.addCallback(this) {
            viewModel.onIntent(ReaderIntent.Close)
        }

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ReaderRoute(viewModel = viewModel, onFinish = ::finishWithResult)
                }
            }
        }
    }

    private fun finishWithResult(lastLocatorJson: String?) {
        setResult(
            RESULT_OK,
            Intent().apply {
                putExtra(
                    EpubReaderContract.EXTRA_BOOK_ID,
                    intent.getStringExtra(EpubReaderContract.EXTRA_BOOK_ID)
                )
                putExtra(EpubReaderContract.EXTRA_RESULT_LOCATOR_JSON, lastLocatorJson)
            },
        )
        finish()
    }
}

@Composable
private fun ReaderRoute(
    viewModel: ReaderViewModel,
    onFinish: (String?) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is ReaderEffect.Finish -> onFinish(effect.lastLocatorJson)
                is ReaderEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
                is ReaderEffect.CopyToClipboard -> {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("quote", effect.text))
                    snackbarHostState.showSnackbar("நகலெடுக்கப்பட்டது")
                }
            }
        }
    }

    ReaderScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState
    )
}

@Composable
private fun ReaderScreen(
    state: ReaderState,
    onIntent: (ReaderIntent) -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    val colors = rememberChromeColors(config = state.config, theme = state.display.theme)

    ImmersiveSystemBarsEffect(chromeVisible = state.chromeVisible)
    if (state.config.features.brightness) {
        BrightnessOverrideEffect(brightness = state.brightness)
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        // Content is deliberately edge-to-edge; the chrome bars apply their own
        // statusBarsPadding()/navigationBarsPadding() instead of using Scaffold's inset.
        Box(modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)) {
            val publication = state.publication
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accent)
                }

                state.error != null -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ReaderErrorContent(
                        message = state.error,
                        colors = colors,
                        onRetry = { onIntent(ReaderIntent.Retry) },
                    )
                }

                publication != null -> {
                    NavigatorFragmentHost(
                        publication = publication,
                        config = state.config,
                        initialLocator = state.initialLocator,
                        initialPreferences = state.display,
                        onNavigatorReady = { controller ->
                            onIntent(
                                ReaderIntent.OnNavigatorReady(
                                    controller
                                )
                            )
                        },
                        onLocatorChanged = { locator ->
                            onIntent(
                                ReaderIntent.OnLocatorChanged(
                                    locator
                                )
                            )
                        },
                        onSelectionActionInvoked = { onIntent(ReaderIntent.OnSelectionActionInvoked) },
                        onHighlightActivated = { id -> onIntent(ReaderIntent.OnHighlightActivated(id)) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (state.config.features.immersive) {
                        Box(
                            modifier = Modifier.tapZones(
                                onLeftTap = { onIntent(ReaderIntent.GoBackward) },
                                onCenterTap = { onIntent(ReaderIntent.ToggleChrome) },
                                onRightTap = { onIntent(ReaderIntent.GoForward) },
                            ),
                        )
                    }

                    AnimatedVisibility(
                        visible = state.chromeVisible,
                        enter = slideInVertically(initialOffsetY = { -it }),
                        exit = slideOutVertically(targetOffsetY = { -it }),
                        modifier = Modifier.align(Alignment.TopCenter),
                    ) {
                        ReaderTopBar(
                            title = state.bookTitle,
                            chapterTitle = state.chapterTitle,
                            isBookmarked = state.isCurrentLocatorBookmarked,
                            colors = colors,
                            onBack = { onIntent(ReaderIntent.Close) },
                            onOpenSearch = { onIntent(ReaderIntent.OpenSheet(ReaderSheet.SEARCH)) },
                            onToggleBookmark = { onIntent(ReaderIntent.ToggleBookmark) },
                            modifier = Modifier.background(colors.background),
                        )
                    }

                    AnimatedVisibility(
                        visible = state.chromeVisible || state.ttsActive,
                        enter = slideInVertically(initialOffsetY = { it }),
                        exit = slideOutVertically(targetOffsetY = { it }),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        if (state.ttsActive) {
                            TtsBar(
                                isPlaying = state.ttsPlaying,
                                rate = state.ttsRate,
                                colors = colors,
                                onTogglePlayback = { onIntent(ReaderIntent.ToggleTtsPlayback) },
                                onRateChanged = { rate -> onIntent(ReaderIntent.SetTtsRate(rate)) },
                                onStop = { onIntent(ReaderIntent.StopTts) },
                                modifier = Modifier.background(colors.background),
                            )
                        } else {
                            ReaderBottomToolbar(
                                colors = colors,
                                onOpenToc = { onIntent(ReaderIntent.OpenSheet(ReaderSheet.TOC)) },
                                onOpenDisplay = { onIntent(ReaderIntent.OpenSheet(ReaderSheet.DISPLAY)) },
                                onOpenTts = { onIntent(ReaderIntent.StartTts) },
                                onOpenMarks = { onIntent(ReaderIntent.OpenSheet(ReaderSheet.MARKS)) },
                                modifier = Modifier.background(colors.background),
                            )
                        }
                    }
                }
            }
        }
    }

    when (state.activeSheet) {
        ReaderSheet.DISPLAY -> DisplaySheet(
            preferences = state.display,
            brightness = state.brightness,
            colors = colors,
            onPreferencesChanged = { onIntent(ReaderIntent.OnDisplayPreferencesChanged(it)) },
            onBrightnessChanged = { onIntent(ReaderIntent.OnBrightnessChanged(it)) },
            onDismiss = { onIntent(ReaderIntent.CloseSheet) },
        )

        ReaderSheet.TOC -> TocSheet(
            entries = state.toc,
            colors = colors,
            onSelect = { href -> onIntent(ReaderIntent.OnTocEntrySelected(href)) },
            onDismiss = { onIntent(ReaderIntent.CloseSheet) },
        )

        ReaderSheet.SEARCH -> SearchSheet(
            query = state.searchQuery,
            results = state.searchResults,
            isSearching = state.isSearching,
            colors = colors,
            onQueryChanged = { query -> onIntent(ReaderIntent.OnSearchQueryChanged(query)) },
            onSelect = { locatorJson -> onIntent(ReaderIntent.OnSearchResultSelected(locatorJson)) },
            onDismiss = { onIntent(ReaderIntent.CloseSheet) },
        )

        ReaderSheet.MARKS -> MarksSheet(
            tab = state.marksTab,
            highlights = state.highlights,
            bookmarks = state.bookmarks,
            colors = colors,
            onTabChange = { tab -> onIntent(ReaderIntent.OnMarksTabChanged(tab)) },
            onHighlightSelected = { locatorJson ->
                onIntent(
                    ReaderIntent.OnSearchResultSelected(
                        locatorJson
                    )
                )
            },
            onRemoveHighlight = { id -> onIntent(ReaderIntent.OnRemoveHighlight(id)) },
            onBookmarkSelected = { locatorJson ->
                onIntent(
                    ReaderIntent.OnBookmarkSelected(
                        locatorJson
                    )
                )
            },
            onDeleteBookmark = { id -> onIntent(ReaderIntent.OnDeleteBookmark(id)) },
            onDismiss = { onIntent(ReaderIntent.CloseSheet) },
        )

        null -> Unit
    }

    // Selection / highlight-edit popover: shown when a fresh selection is pending OR an existing
    // highlight was tapped. Suppressed while the note editor is open (that's a fuller surface).
    val showPopover = (state.pendingSelection != null || state.activeHighlightId != null) &&
            state.noteEditorHighlightId == null
    if (showPopover) {
        HighlightPopover(
            colors = colors,
            isEditingExisting = state.activeHighlightId != null,
            onColorPicked = { tint -> onIntent(ReaderIntent.OnHighlightColorPicked(tint)) },
            onNote = { onIntent(ReaderIntent.OnAddNoteRequested) },
            onCopy = { onIntent(ReaderIntent.OnCopySelection) },
            onRemove = { state.activeHighlightId?.let { onIntent(ReaderIntent.OnRemoveHighlight(it)) } },
            onDismiss = { onIntent(ReaderIntent.OnSelectionDismissed) },
        )
    }

    state.noteEditorHighlightId?.let { highlightId ->
        val target = state.highlights.firstOrNull { it.id == highlightId }
        NoteEditorSheet(
            initialNote = target?.note.orEmpty(),
            quote = target?.quote.orEmpty(),
            colors = colors,
            onSave = { note -> onIntent(ReaderIntent.OnNoteSaved(note)) },
            onDismiss = { onIntent(ReaderIntent.OnNoteEditorDismissed) },
        )
    }
}

@Composable
private fun ReaderErrorContent(message: String, colors: ChromeColors, onRetry: () -> Unit) {
    Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onBackground
            )
            Spacer(modifier = Modifier.padding(8.dp))
            TextButton(onClick = onRetry) {
                Text("Retry", color = colors.accent)
            }
        }
    }
}
