package com.jskaleel.epub.feature.reader

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.designsystem.theme.Motion
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.engine.navigator.EpubNavigatorHost
import com.jskaleel.epub.engine.navigator.ReaderNavigator
import com.jskaleel.epub.feature.appearance.AppearanceSheet
import com.jskaleel.epub.model.ReadingTheme
import com.jskaleel.epub.session.OpenState
import kotlinx.coroutines.launch

/** Connects the Reader screen to its ViewModel and Readium's navigator. */
@Composable
internal fun ReaderRoute(
    onClose: () -> Unit,
    onOpenContents: () -> Unit,
    onOpenSearch: () -> Unit,
    onListen: () -> Unit,
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    var showAppearance by rememberSaveable { mutableStateOf(false) }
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
            barsVisible = barsVisible || showAppearance,
            keepScreenOnMinutes = settings?.keepScreenOnMinutes ?: 0,
            interactionKey = state.page to barsVisible,
        )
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
                val scope = rememberCoroutineScope()
                val context = LocalContext.current
                val animated = remember(context) { Motion.animationsEnabled(context) }
                val initialLocation = remember(ready.book) { viewModel.initialLocation(ready.book) }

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

                ReaderScreen(
                    state = state,
                    barsVisible = barsVisible,
                    actions = ReaderActions(
                        onBack = onClose,
                        onOpenContents = onOpenContents,
                        onOpenSearch = onOpenSearch,
                        onToggleBookmark = {
                            scope.launch { viewModel.toggleBookmark(navigator?.visibleText()) }
                        },
                        onOpenAppearance = { showAppearance = true },
                        onListen = onListen,
                        onScrub = viewModel::scrubTo,
                    ),
                ) { modifier ->
                    EpubNavigatorHost(
                        book = ready.book,
                        initialLocation = initialLocation,
                        settings = currentSettings,
                        onNavigatorReady = { navigator = it },
                        onLocationChanged = viewModel::onLocationChanged,
                        onPageChanged = viewModel::onPageChanged,
                        onTap = viewModel::onTap,
                        modifier = modifier,
                    )
                }
                if (showAppearance) {
                    AppearanceSheet(onDismiss = { showAppearance = false })
                }
            }
        }
    }
}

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
