package com.jskaleel.epub.feature.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.round
import com.jskaleel.epub.designsystem.preview.ReadingThemePreviewProvider
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Sizes
import com.jskaleel.epub.designsystem.theme.Spacing
import com.jskaleel.epub.model.ReadingTheme

/** Callbacks of the Reader screen. */
internal class ReaderActions(
    val onBack: () -> Unit = {},
    val onOpenContents: () -> Unit = {},
    val onOpenSearch: () -> Unit = {},
    val onToggleBookmark: () -> Unit = {},
    val onOpenAppearance: () -> Unit = {},
    val onListen: () -> Unit = {},
    val onScrub: (Float) -> Unit = {},
)

/**
 * The Reader (CLAUDE.md §6.1): a full-bleed page with the top bar, bottom bar, page counter and bookmark ribbon
 * drawn over it. [page] hosts the book; it is padded so text never sits under the bars or system bars, and those
 * paddings don't change when the bars hide, so the book isn't re-paginated.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReaderScreen(
    state: ReaderUiState,
    barsVisible: Boolean,
    actions: ReaderActions,
    modifier: Modifier = Modifier,
    /** Room kept free at the start for a side panel (tablet Contents); the page re-lays out next to it. */
    startInset: Dp = 0.dp,
    /** True while a full-screen layer covers the Reader: its controls are hidden from TalkBack. */
    coveredByLayer: Boolean = false,
    overlay: @Composable (pageOffset: IntOffset, minTop: Dp) -> Unit = { _, _ -> },
    page: @Composable (Modifier) -> Unit,
) {
    var pageOffset by remember { mutableStateOf(IntOffset.Zero) }
    val density = LocalDensity.current
    val statusTop = with(density) { WindowInsets.statusBarsIgnoringVisibility.getTop(this).toDp() }
    val navBottom = with(density) { WindowInsets.navigationBarsIgnoringVisibility.getBottom(this).toDp() }
    val pageTop: Dp = max(Sizes.pageInsetTop, statusTop + Sizes.topBarHeight + Spacing.s4)
    val pageBottom: Dp = navBottom + Sizes.pageInsetBottom

    val hiddenFromTalkBack = if (coveredByLayer) Modifier.clearAndSetSemantics {} else Modifier
    Box(modifier.fillMaxSize().background(ReaderTheme.colors.page).then(hiddenFromTalkBack)) {
        page(
            Modifier
                .padding(start = startInset)
                .align(Alignment.TopCenter)
                .widthIn(max = Sizes.readingColumnMaxWidth)
                .fillMaxSize()
                .padding(top = pageTop, bottom = pageBottom)
                .onGloballyPositioned { pageOffset = it.positionInParent().round() },
        )
        if (state.pageInChapter != null && state.pagesInChapter != null) {
            PageCounter(
                page = state.pageInChapter,
                pageCount = state.pagesInChapter,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = navBottom + Sizes.pageCounterBottom),
            )
        }
        if (state.isBookmarked) {
            BookmarkRibbon(Modifier.align(Alignment.TopEnd).padding(top = statusTop, end = Sizes.ribbonEndOffset))
        }
        AnimatedVisibility(
            visible = barsVisible,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
        ) {
            ReaderTopBar(
                title = state.title,
                author = state.author,
                isBookmarked = state.isBookmarked,
                onBack = actions.onBack,
                onOpenContents = actions.onOpenContents,
                onOpenSearch = actions.onOpenSearch,
                onToggleBookmark = actions.onToggleBookmark,
                onOpenAppearance = actions.onOpenAppearance,
            )
        }
        AnimatedVisibility(
            visible = barsVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
        ) {
            ReaderBottomBar(state = state, onScrub = actions.onScrub, onListen = actions.onListen)
        }
        // Drawn last so the selection bar sits above the page and the reader bars.
        overlay(pageOffset, statusTop + Spacing.s8)
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun ReaderScreenPreview(@PreviewParameter(ReadingThemePreviewProvider::class) theme: ReadingTheme) {
    EpubTheme(theme) {
        ReaderScreen(
            state = ReaderUiState(
                title = "தீர்க்கதரிசி",
                author = "கலீல் ஜிப்ரான்",
                pageInChapter = 1,
                pagesInChapter = 3,
                page = 12,
                pageCount = 120,
                chapterNumber = 2,
                progression = 0.1,
                isBookmarked = true,
            ),
            barsVisible = true,
            actions = ReaderActions(),
        ) { modifier ->
            Text(
                text = "யாம் அறிந்தவரையிலே, வேறு எந்த அரசும் மேற்கொள்ளாத ஓர் அரிய திட்டத்தைத் தமிழ்நாடு அரசு " +
                    "தானே முன்னின்று நிறைவேற்ற முடிவு செய்திருக்கிறது.",
                style = ReaderTheme.typography.bookExcerpt,
                color = ReaderTheme.colors.text,
                modifier = modifier.padding(horizontal = 24.dp).fillMaxWidth(),
            )
        }
    }
}
