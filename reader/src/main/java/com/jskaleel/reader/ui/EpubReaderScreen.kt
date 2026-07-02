/*
 * The minimal reader UI. A box with the Readium navigator at the back and a tap-to-toggle chrome
 * on top: a slim top bar (back · title/chapter · search · bookmark) and a bottom toolbar
 * (உள்ளடக்கம் · காட்சி · வாசி · குறிப்புகள்), plus modal sheets. Mirrors the FTE mockup.
 *
 * This file deliberately keeps the sheets compact; split them into separate files if they grow.
 */
package com.jskaleel.reader.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jskaleel.reader.api.EpubReaderConfig
import com.jskaleel.reader.api.ReaderTheme
import com.jskaleel.reader.engine.DisplaySettings
import com.jskaleel.reader.engine.EpubReaderViewModel
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator

private enum class Sheet { NONE, DISPLAY, TOC, SEARCH, MARKS }

@OptIn(ExperimentalReadiumApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EpubReaderScreen(
    vm: EpubReaderViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val colors = readerColors(state.config.accent, state.display.theme)
    var chromeVisible by remember { mutableStateOf(true) }
    var sheet by remember { mutableStateOf(Sheet.NONE) }
    var navigator by remember { mutableStateOf<EpubNavigatorFragment?>(null) }

    LaunchedEffect(Unit) { vm.load() }

    Box(modifier.fillMaxSize().background(colors.surface)) {

        when {
            state.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
            state.error != null -> ErrorState(state.error!!, colors, onBack)
            else -> {
                NavigatorFragmentHost(
                    vm = vm,
                    config = state.config,
                    onLocator = vm::onLocatorChanged,
                    onNavigatorReady = { navigator = it; vm.bindNavigator(it) },
                    modifier = Modifier.fillMaxSize().clickable { chromeVisible = !chromeVisible },
                )

                // Top bar
                AnimatedVisibility(
                    visible = chromeVisible,
                    enter = slideInVertically { -it } + fadeIn(),
                    exit = slideOutVertically { -it } + fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    TopBar(
                        title = state.bookTitle,
                        chapter = state.chapterTitle,
                        bookmarked = state.isCurrentBookmarked,
                        colors = colors,
                        features = state.config.features,
                        onBack = onBack,
                        onSearch = { sheet = Sheet.SEARCH },
                        onBookmark = vm::toggleBookmark,
                    )
                }

                // Bottom toolbar
                AnimatedVisibility(
                    visible = chromeVisible,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    BottomToolbar(
                        colors = colors,
                        features = state.config.features,
                        onToc = { sheet = Sheet.TOC },
                        onDisplay = { sheet = Sheet.DISPLAY },
                        onTts = { /* wire to TtsNavigator – see README */ },
                        onMarks = { sheet = Sheet.MARKS },
                    )
                }
            }
        }
    }

    // --- Sheets ---
    if (sheet != Sheet.NONE) {
        ModalBottomSheet(
            onDismissRequest = { sheet = Sheet.NONE },
            containerColor = colors.chrome,
        ) {
            when (sheet) {
                Sheet.DISPLAY -> DisplaySheet(state.display, colors) { vm.updateDisplay(it) }
                Sheet.TOC -> TocSheet(state.toc, colors) { entry ->
                    vm.goToToc(entry.locatorHref)
                    sheet = Sheet.NONE
                }
                Sheet.SEARCH -> SearchSheet(
                    query = state.searchQuery,
                    results = state.searchResults,
                    colors = colors,
                    onQuery = vm::search,
                    onPick = { json -> vm.goToLocatorJson(json); sheet = Sheet.NONE },
                )
                Sheet.MARKS -> MarksSheet(state, colors,
                    onGo = { json -> vm.goToLocatorJson(json); sheet = Sheet.NONE },
                    onDeleteHighlight = vm::removeHighlight,
                )
                Sheet.NONE -> Unit
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ErrorState(message: String, colors: ReaderColors, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message, color = colors.onSurface, fontSize = 16.sp)
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onBack) { Text("திரும்பு", color = colors.accent) }
    }
}
