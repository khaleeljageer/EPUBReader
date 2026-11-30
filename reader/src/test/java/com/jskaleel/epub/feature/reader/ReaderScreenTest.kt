package com.jskaleel.epub.feature.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.model.ReadingTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The design's 390 × 844 dp phone frame (CLAUDE.md §2). */
internal const val DESIGN_PHONE = "w390dp-h844dp-xxhdpi"

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = DESIGN_PHONE)
class ReaderScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private val actions = ReaderActions(
        onBack = { calls += "back" },
        onOpenContents = { calls += "contents" },
        onOpenSearch = { calls += "search" },
        onToggleBookmark = { calls += "bookmark" },
        onOpenAppearance = { calls += "appearance" },
        onListen = { calls += "listen" },
    )

    private fun setContent(
        state: ReaderUiState,
        barsVisible: Boolean = true,
        theme: ReadingTheme = ReadingTheme.PAPER,
    ) {
        compose.setContent {
            EpubTheme(theme) {
                ReaderScreen(state = state, barsVisible = barsVisible, actions = actions) { modifier -> Box(modifier) }
            }
        }
    }

    private val state = ReaderUiState(
        title = "Book title",
        author = "Author",
        pageInChapter = 1,
        pagesInChapter = 3,
        page = 12,
        pageCount = 120,
        chapterNumber = 2,
        progression = 0.1,
    )

    @Test
    fun topBarButtonsHaveLabelsAndCallTheirActions() {
        setContent(state)
        compose.onNodeWithContentDescription("Back to library").performClick()
        compose.onNodeWithContentDescription("Table of contents").performClick()
        compose.onNodeWithContentDescription("Search in book").performClick()
        compose.onNodeWithContentDescription("Bookmark this page").performClick()
        compose.onNodeWithContentDescription("Appearance settings").performClick()
        compose.onNodeWithText("Listen").performClick()
        assertEquals(listOf("back", "contents", "search", "bookmark", "appearance", "listen"), calls)
    }

    @Test
    fun titleAuthorAndPositionAreShown() {
        setContent(state)
        compose.onNodeWithText("Book title").assertIsDisplayed()
        compose.onNodeWithText("Author").assertIsDisplayed()
        compose.onNodeWithText("Chapter 2 · Page 12 of 120").assertIsDisplayed()
        compose.onNodeWithText("1 of 3").assertIsDisplayed()
    }

    @Test
    fun chapterTitleReplacesTheChapterNumber() {
        setContent(state.copy(chapterTitle = "Love"))
        compose.onNodeWithText("Love · Page 12 of 120").assertIsDisplayed()
    }

    @Test
    fun bookmarkedPageShowsRemoveLabelAndRibbon() {
        setContent(state.copy(isBookmarked = true))
        compose.onNodeWithContentDescription("Remove bookmark").assertIsDisplayed()
        compose.onNodeWithContentDescription("Bookmarked page").assertExists()
    }

    @Test
    fun hiddenBarsRemoveTheControls() {
        setContent(state, barsVisible = false)
        compose.onNodeWithContentDescription("Table of contents").assertDoesNotExist()
        compose.onNodeWithText("Listen").assertDoesNotExist()
    }

    @Test
    fun rendersInEveryTheme() {
        var theme by mutableStateOf(ReadingTheme.PAPER)
        compose.setContent {
            EpubTheme(theme) {
                ReaderScreen(state = state, barsVisible = true, actions = actions) { modifier -> Box(modifier) }
            }
        }
        ReadingTheme.entries.forEach {
            theme = it
            compose.onNodeWithContentDescription("Table of contents").assertIsDisplayed()
        }
    }
}
