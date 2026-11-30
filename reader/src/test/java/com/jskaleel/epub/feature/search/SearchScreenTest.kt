package com.jskaleel.epub.feature.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.feature.reader.DESIGN_PHONE
import com.jskaleel.epub.model.BookLocation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = DESIGN_PHONE)
class SearchScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val location = BookLocation("{}")
    private val love = SearchResult(location, "2. Love", "when it calls ", "love", " follow it", 15)
    private val marriage = SearchResult(location, "3. Marriage", "you ", "love", " one another", 18)

    private var state by mutableStateOf(SearchUiState())
    private val events = mutableListOf<Any>()

    private fun setContent(start: SearchUiState) {
        state = start
        compose.setContent {
            EpubTheme {
                SearchScreen(
                    state = state,
                    actions = SearchActions(
                        onBack = { events += "back" },
                        onQuery = { state = state.copy(query = it) },
                        onScope = { state = state.copy(scope = it) },
                        onToggleWholeWord = { state = state.copy(wholeWord = !state.wholeWord) },
                        onOpen = { events += it },
                    ),
                )
            }
        }
    }

    @Test
    fun typingUpdatesTheQueryAndClearEmptiesIt() {
        setContent(SearchUiState())
        compose.onNodeWithContentDescription("Search in this book").performTextInput("love")
        compose.waitForIdle()
        assertEquals("love", state.query)
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.waitForIdle()
        assertEquals("", state.query)
    }

    @Test
    fun resultsAreSummarisedGroupedAndOpen() {
        setContent(SearchUiState(query = "love", results = SearchResults(listOf(love, marriage))))
        compose.onNodeWithText("2 results in 2 chapters").assertIsDisplayed()
        compose.onNodeWithText("2. LOVE", ignoreCase = true).assertIsDisplayed()
        compose.onNodeWithText("Page 18").assertIsDisplayed()
        compose.onNodeWithText("you love one another", substring = true).performClick()
        assertEquals(listOf<Any>(marriage), events)
    }

    @Test
    fun noResultsAndSearchingStates() {
        setContent(SearchUiState(query = "xyz", results = SearchResults(isSearching = true, isComplete = false)))
        compose.onNodeWithText("Searching…").assertIsDisplayed()
        state = state.copy(results = SearchResults())
        compose.onNodeWithText("No results").assertIsDisplayed()
    }

    @Test
    fun scopeChipsAreSingleChoiceAndWholeWordToggles() {
        setContent(SearchUiState())
        compose.onNodeWithText("Whole book").assertIsSelected()
        compose.onNodeWithText("This chapter").performClick()
        assertEquals(SearchScope.CHAPTER, state.scope)
        compose.onNodeWithText("This chapter").assertIsSelected()
        compose.onNodeWithText("Match whole word").assertIsOff().performClick()
        compose.onNodeWithText("Match whole word").assertIsOn()
    }

    @Test
    fun recentSearchesShowWhenTheQueryIsEmpty() {
        setContent(SearchUiState(recent = listOf("love", "marriage")))
        compose.onNodeWithText("RECENT SEARCHES", ignoreCase = true).assertIsDisplayed()
        compose.onNodeWithText("marriage").performClick()
        assertEquals("marriage", state.query)
    }

    @Test
    fun backReturnsToTheBook() {
        setContent(SearchUiState())
        compose.onNodeWithContentDescription("Back to book").performClick()
        assertEquals(listOf<Any>("back"), events)
    }
}
