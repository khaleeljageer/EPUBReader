package com.jskaleel.epub.feature.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.designsystem.theme.Motion
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Sizes
import com.jskaleel.epub.engine.navigator.EpubNavigatorHost
import com.jskaleel.epub.engine.navigator.ReaderNavigator
import com.jskaleel.epub.feature.appearance.AppearanceSheet
import com.jskaleel.epub.feature.contents.ContentsRoute
import com.jskaleel.epub.feature.dictionary.DictionarySheet
import com.jskaleel.epub.feature.dictionary.DictionaryViewModel
import com.jskaleel.epub.feature.listen.ListenRoute
import com.jskaleel.epub.feature.notes.ActiveSelection
import com.jskaleel.epub.feature.notes.AnnotationEffect
import com.jskaleel.epub.feature.notes.AnnotationViewModel
import com.jskaleel.epub.feature.notes.NoteEditorSheet
import com.jskaleel.epub.feature.notes.SelectionBarOverlay
import com.jskaleel.epub.feature.search.SearchRoute
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.PageRect
import com.jskaleel.epub.model.ReadingTheme
import com.jskaleel.epub.model.dictionaryTerm
import com.jskaleel.epub.session.OpenState
import kotlinx.coroutines.launch

/** Connects the Reader screen to its ViewModel and Readium's navigator. */
@Composable
internal fun ReaderRoute(
    onClose: () -> Unit,
    viewModel: ReaderViewModel = hiltViewModel(),
    annotations: AnnotationViewModel = hiltViewModel(),
    dictionary: DictionaryViewModel = hiltViewModel(),
) {
    var showAppearance by rememberSaveable { mutableStateOf(false) }
    // Contents (and later Search and Listen) are layers over the Reader, so the book stays loaded behind them.
    var layer by rememberSaveable { mutableStateOf(ReaderLayer.NONE) }
    var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }
    var listenFrom by remember { mutableStateOf<BookLocation?>(null) }
    BackHandler(enabled = layer != ReaderLayer.NONE) { layer = ReaderLayer.NONE }
    val openState by viewModel.openState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val touchExploration = rememberTouchExplorationEnabled()
    // The reader bars step aside while the Appearance sheet is open (as in the design).
    val barsVisible = (state.barsVisible || touchExploration) && !showAppearance
    val readingTheme = settings?.theme ?: ReadingTheme.PAPER

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onStop() }

    EpubTheme(readingTheme) {
        ReaderSystemEffects(
            isDarkTheme = readingTheme.isDark,
            barsVisible = barsVisible || showAppearance || layer != ReaderLayer.NONE,
            keepScreenOnMinutes = settings?.keepScreenOnMinutes ?: 0,
            interactionKey = state.page to barsVisible,
        )
        DistractionFreeEffect(enabled = settings?.distractionFree == true)
        val ready = openState as? OpenState.Ready
        val currentSettings = settings
        when {
            openState is OpenState.Failed -> Box(Modifier.fillMaxSize().background(ReaderTheme.colors.page)) {
                OpenErrorContent((openState as OpenState.Failed).error, onClose)
            }

            ready == null || currentSettings == null -> Box(
                Modifier.fillMaxSize().background(ReaderTheme.colors.page),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            else -> {
                var navigator by remember { mutableStateOf<ReaderNavigator?>(null) }
                // Tells the system the reader is fully drawn once the first page is laid out, so the cold-open
                // time shows up as "Fully drawn" in logcat and in Macrobenchmark, release builds included.
                var firstPageShown by remember { mutableStateOf(false) }
                ReportDrawnWhen { firstPageShown }
                val scope = rememberCoroutineScope()
                val context = LocalContext.current
                val animated = remember(context) { Motion.animationsEnabled(context) }
                val initialLocation = remember(ready.book) { viewModel.initialLocation(ready.book) }

                val highlights by annotations.highlights.collectAsStateWithLifecycle()
                val activeSelection by annotations.active.collectAsStateWithLifecycle()
                val noteEditor by annotations.noteEditor.collectAsStateWithLifecycle()
                val dictionaryState by dictionary.uiState.collectAsStateWithLifecycle()
                val accent = ReaderTheme.colors.accent

                val searchHit by viewModel.searchHit.collectAsStateWithLifecycle()
                LaunchedEffect(navigator, highlights, readingTheme) {
                    navigator?.showHighlights(highlights, readingTheme.isDark, accent)
                }
                LaunchedEffect(navigator, searchHit) {
                    navigator?.showSearchHit(searchHit)
                }
                val ttsUtterance by viewModel.ttsUtterance.collectAsStateWithLifecycle()
                val ttsTint = ReaderTheme.colors.accentTint
                LaunchedEffect(navigator, ttsUtterance, ttsTint) {
                    navigator?.showTtsUtterance(ttsUtterance, ttsTint)
                }
                LaunchedEffect(navigator) {
                    val nav = navigator ?: return@LaunchedEffect
                    annotations.effects.collect { effect ->
                        when (effect) {
                            AnnotationEffect.ClearSelection -> nav.clearSelection()
                        }
                    }
                }
                LaunchedEffect(navigator) {
                    val nav = navigator ?: return@LaunchedEffect
                    viewModel.commands.collect { command ->
                        when (command) {
                            ReaderCommand.Next -> nav.goForward(animated)
                            ReaderCommand.Previous -> nav.goBackward(animated)
                            is ReaderCommand.GoTo -> nav.go(command.location, animated = false)
                        }
                    }
                }
                PageKeys(enabled = currentSettings.volumeKeysTurnPages, onPageKey = viewModel::onPageKey)

                val isWide = LocalConfiguration.current.screenWidthDp >= TWO_PANE_MIN_WIDTH_DP
                // On tablets Contents sits beside the page; elsewhere layers cover the Reader completely.
                val contentsBeside = isWide && layer == ReaderLayer.CONTENTS
                ReaderScreen(
                    startInset = if (contentsBeside) Sizes.contentsPanelWidth else 0.dp,
                    coveredByLayer = layer != ReaderLayer.NONE && !contentsBeside,
                    state = state,
                    barsVisible = barsVisible,
                    actions = ReaderActions(
                        onBack = onClose,
                        onOpenContents = { layer = ReaderLayer.CONTENTS },
                        onOpenSearch = {
                            searchQuery = null
                            layer = ReaderLayer.SEARCH
                        },
                        onToggleBookmark = {
                            scope.launch { viewModel.toggleBookmark(navigator?.visibleText()) }
                        },
                        onOpenAppearance = { showAppearance = true },
                        onListen = {
                            // Start reading at the top of the page on screen, not the start of the chapter file.
                            scope.launch {
                                listenFrom = navigator?.firstVisibleLocation()
                                layer = ReaderLayer.LISTEN
                            }
                        },
                        onScrub = viewModel::scrubTo,
                    ),
                    overlay = { pageOffset, minTop ->
                        activeSelection?.let { active ->
                            val rect = active.rect ?: return@let
                            // Only a word or a short phrase can be looked up, not a passage.
                            val term = remember(active.text) { dictionaryTerm(active.text) }
                            SelectionBarOverlay(
                                anchor = rect.offsetBy(pageOffset.x.toFloat(), pageOffset.y.toFloat()),
                                minTop = minTop,
                                selectedColor = (active as? ActiveSelection.ExistingHighlight)?.highlight?.color,
                                isExistingHighlight = active is ActiveSelection.ExistingHighlight,
                                onColor = annotations::applyColor,
                                onNote = annotations::openNoteEditor,
                                onCopy = {
                                    copyToClipboard(context, active.text)
                                    annotations.dismiss()
                                },
                                onSearch = {
                                    searchQuery = active.text.trim()
                                    layer = ReaderLayer.SEARCH
                                    annotations.dismiss()
                                },
                                onDictionary = term?.let {
                                    {
                                        dictionary.lookUp(it)
                                        annotations.dismiss()
                                    }
                                },
                                onDelete = annotations::deleteHighlight,
                            )
                        }
                    },
                ) { modifier ->
                    EpubNavigatorHost(
                        book = ready.book,
                        initialLocation = initialLocation,
                        settings = currentSettings,
                        onNavigatorReady = { navigator = it },
                        onLocationChanged = viewModel::onLocationChanged,
                        onPageChanged = { page, count ->
                            firstPageShown = true
                            viewModel.onPageChanged(page, count)
                        },
                        onTap = { x, width ->
                            // With the selection bar open, a tap on the page only closes it.
                            if (annotations.active.value != null) annotations.dismiss() else viewModel.onTap(x, width)
                        },
                        onSwipe = viewModel::onPageSwipe,
                        onSelectionChanged = annotations::onSelectionChanged,
                        onHighlightTapped = annotations::onHighlightTapped,
                        hiddenFromAccessibility = layer != ReaderLayer.NONE && !contentsBeside,
                        modifier = modifier,
                    )
                }
                if (showAppearance) {
                    AppearanceSheet(onDismiss = { showAppearance = false })
                }
                AnimatedVisibility(
                    visible = layer == ReaderLayer.CONTENTS,
                    enter = slideInHorizontally { -it } + fadeIn(),
                    exit = slideOutHorizontally { -it } + fadeOut(),
                ) {
                    ContentsRoute(
                        onClose = { layer = ReaderLayer.NONE },
                        isSidePanel = isWide,
                        modifier = if (isWide) Modifier.width(Sizes.contentsPanelWidth) else Modifier,
                    )
                }
                AnimatedVisibility(
                    visible = layer == ReaderLayer.SEARCH,
                    enter = slideInHorizontally { it } + fadeIn(),
                    exit = slideOutHorizontally { it } + fadeOut(),
                ) {
                    SearchRoute(initialQuery = searchQuery, onClose = { layer = ReaderLayer.NONE })
                }
                AnimatedVisibility(
                    visible = layer == ReaderLayer.LISTEN,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    ListenRoute(startFrom = listenFrom, onClose = { layer = ReaderLayer.NONE })
                }
                dictionaryState?.let { lookup ->
                    DictionarySheet(state = lookup, onRetry = dictionary::retry, onDismiss = dictionary::close)
                }
                noteEditor?.let { editor ->
                    NoteEditorSheet(
                        state = editor,
                        onChange = annotations::updateNote,
                        onCancel = annotations::cancelNote,
                        onSave = annotations::saveNote,
                    )
                }
            }
        }
    }
}

/** Contents becomes a side panel next to the page from this width (CLAUDE.md §9 list-detail). */
private const val TWO_PANE_MIN_WIDTH_DP = 840

/** Full-screen layers drawn over the Reader. */
internal enum class ReaderLayer { NONE, CONTENTS, SEARCH, LISTEN }

private val ActiveSelection.text: String
    get() = when (this) {
        is ActiveSelection.NewText -> selection.text
        is ActiveSelection.ExistingHighlight -> highlight.text
    }

private fun PageRect.offsetBy(dx: Float, dy: Float) = PageRect(left + dx, top + dy, right + dx, bottom + dy)

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(text.take(CLIP_LABEL_LENGTH), text))
}

private const val CLIP_LABEL_LENGTH = 40

/** Routes the volume keys to page turns while the setting is on. */
@Composable
private fun PageKeys(enabled: Boolean, onPageKey: (Boolean) -> Unit) {
    val host = LocalActivity.current as? PageKeyHost ?: return
    DisposableEffect(host, enabled) {
        host.pageKeyHandler = if (enabled) {
            { forward ->
                onPageKey(forward)
                true
            }
        } else {
            null
        }
        onDispose { host.pageKeyHandler = null }
    }
}
