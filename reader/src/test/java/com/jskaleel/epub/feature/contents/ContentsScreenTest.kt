package com.jskaleel.epub.feature.contents

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.feature.reader.DESIGN_PHONE
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.Bookmark
import com.jskaleel.epub.model.Highlight
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.model.TocEntry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = DESIGN_PHONE)
class ContentsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val first = BookLocation("""{"href":"a"}""")
    private val second = BookLocation("""{"href":"b"}""")

    private fun highlight(id: Long, color: HighlightColor, text: String, note: String? = null) = HighlightItem(
        Highlight(
            id = id,
            bookId = "book",
            location = first,
            color = color,
            text = text,
            note = note,
            chapterTitle = "Love",
            progression = 0.1,
            createdAt = 0,
            updatedAt = 0,
        ),
        page = 12,
    )

    private val yellow = highlight(1, HighlightColor.YELLOW, "Yellow passage", note = "My note")
    private val green = highlight(2, HighlightColor.GREEN, "Green passage")

    private val baseState = ContentsUiState(
        title = "Book title",
        author = "Author",
        chapterCount = 3,
        currentChapter = 2,
        toc = listOf(
            TocRow(TocEntry("Foreword", 0, first, "a"), 4, false),
            TocRow(TocEntry("Love", 0, second, "b"), 7, true),
        ),
        bookmarks = listOf(
            BookmarkItem(Bookmark(1, "book", second, "Love", "Bookmarked excerpt", 0.2, 0), 7),
        ),
        notes = listOf(yellow),
        highlights = listOf(yellow, green),
        pageCount = 86,
    )

    private var state by mutableStateOf(baseState)
    private var tab by mutableStateOf(ContentsTab.CONTENTS)
    private val events = mutableListOf<Any>()

    private fun setContent() {
        compose.setContent {
            EpubTheme {
                ContentsScreen(
                    state = state,
                    tab = tab,
                    actions = ContentsActions(
                        onClose = { events += "close" },
                        onTab = { tab = it },
                        onGoTo = { events += it },
                        onDeleteBookmark = { events += "delete ${it.excerpt}" },
                        onDeleteHighlight = { events += "delete ${it.text}" },
                        onFilter = { state = state.copy(filter = it) },
                        onGoToPage = { events += "goToPage" },
                        onExport = { events += "export" },
                    ),
                )
            }
        }
    }

    @Test
    fun tabsShowTheirCounts() {
        setContent()
        compose.onNodeWithText("Contents").assertIsSelected()
        compose.onNodeWithText("Bookmarks 1").assertIsDisplayed()
        compose.onNodeWithText("Notes 1").assertIsDisplayed()
        compose.onNodeWithText("Highlights 2").assertIsDisplayed()
    }

    @Test
    fun tappingAChapterGoesThere() {
        setContent()
        compose.onNodeWithText("Foreword").performClick()
        assertEquals(listOf<Any>(first), events)
    }

    @Test
    fun bookmarksTabListsBookmarksAndLongPressDeletes() {
        setContent()
        compose.onNodeWithText("Bookmarks 1").performClick()
        compose.onNodeWithText("Bookmarks 1").assertIsSelected()
        compose.onNodeWithText("Bookmarked excerpt").performClick()
        compose.onNodeWithText("Bookmarked excerpt").performTouchInput { longClick() }
        assertEquals(listOf<Any>(second, "delete Bookmarked excerpt"), events)
    }

    @Test
    fun notesTabShowsQuoteAndNote() {
        setContent()
        compose.onNodeWithText("Notes 1").performClick()
        compose.onNodeWithText("Yellow passage").assertIsDisplayed()
        compose.onNodeWithText("My note").assertIsDisplayed()
    }

    @Test
    fun highlightFilterShowsOnlyThatColourAndAnEmptyMessage() {
        setContent()
        compose.onNodeWithText("Highlights 2").performClick()
        compose.onNodeWithText("Green passage").assertIsDisplayed()
        compose.onNodeWithText("Yellow").performClick()
        compose.onNodeWithText("Green passage").assertDoesNotExist()
        compose.onNodeWithText("Yellow passage").assertIsDisplayed()
        compose.onNodeWithText("Pink").performClick()
        compose.onNodeWithText("No highlights in this colour yet.").assertIsDisplayed()
    }

    @Test
    fun emptyTabsExplainHowToAdd() {
        state = baseState.copy(bookmarks = emptyList())
        setContent()
        compose.onNodeWithText("Bookmarks 0").performClick()
        compose.onNodeWithText("No bookmarks yet. Tap the bookmark icon while reading to add one.").assertIsDisplayed()
    }

    @Test
    fun headerAndFooterActions() {
        setContent()
        compose.onNodeWithContentDescription("Close and return to book").performClick()
        compose.onNodeWithText("Go to page…").performClick()
        compose.onNodeWithText("Export notes").performClick()
        assertEquals(listOf<Any>("close", "goToPage", "export"), events)
    }
}
