package com.jskaleel.epub.feature.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.feature.reader.DESIGN_PHONE
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.model.PageRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The note editor (CLAUDE.md §6.6) and the text-selection bar (§6.5). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = DESIGN_PHONE)
class NotesUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private var editor by mutableStateOf(
        NoteEditorState(
            quote = "A highlighted passage.",
            chapterTitle = "Love",
            page = 12,
            color = HighlightColor.YELLOW,
            note = "",
            alsoBookmark = false,
            highlightId = null,
            location = BookLocation("{}"),
        ),
    )

    private fun setEditor() {
        compose.setContent {
            EpubTheme {
                NoteEditorContent(
                    state = editor,
                    onChange = { editor = it(editor) },
                    onCancel = { events += "cancel" },
                    onSave = { events += "save" },
                )
            }
        }
    }

    @Test
    fun editorShowsQuoteAndLocation() {
        setEditor()
        compose.onNodeWithText("Add note").assertIsDisplayed()
        compose.onNodeWithText("Love · Page 12").assertIsDisplayed()
        compose.onNodeWithText("A highlighted passage.").assertIsDisplayed()
    }

    @Test
    fun editorEditsNoteColourAndBookmark() {
        setEditor()
        compose.onNode(hasSetTextAction()).performTextInput("My note")
        compose.onNodeWithContentDescription("Pink highlight").performClick()
        compose.onNode(hasText("Also bookmark this page")).assertIsOff().performClick()
        compose.onNode(hasText("Also bookmark this page")).assertIsOn()
        compose.onNodeWithContentDescription("Pink highlight").assertIsSelected()
        assertEquals("My note", editor.note)
        assertEquals(HighlightColor.PINK, editor.color)
        assertTrue(editor.alsoBookmark)
    }

    @Test
    fun editorSaveAndCancel() {
        setEditor()
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("save", "cancel"), events)
    }

    @Test
    fun editingAnExistingNoteSaysSo() {
        editor = editor.copy(highlightId = 7, note = "Old note")
        setEditor()
        compose.onNodeWithText("Edit note").assertIsDisplayed()
        compose.onNodeWithText("Old note").assertIsDisplayed()
    }

    private fun setSelectionBar(existing: Boolean, selected: HighlightColor? = null, dictionary: Boolean = true) {
        compose.setContent {
            EpubTheme {
                SelectionBarOverlay(
                    anchor = PageRect(100f, 400f, 300f, 440f),
                    minTop = 0.dp,
                    selectedColor = selected,
                    isExistingHighlight = existing,
                    onColor = { events += it.name },
                    onNote = { events += "note" },
                    onCopy = { events += "copy" },
                    onSearch = { events += "search" },
                    onDictionary = { events += "dictionary" }.takeIf { dictionary },
                    onDelete = { events += "delete" },
                )
            }
        }
    }

    @Test
    fun selectionBarOffersColoursAndActions() {
        setSelectionBar(existing = false)
        compose.onNodeWithContentDescription("Selected text actions").assertExists()
        compose.onNodeWithContentDescription("Green highlight").performClick()
        compose.onNodeWithText("Note").performClick()
        compose.onNodeWithText("Copy").performClick()
        compose.onNodeWithText("Speak").assertDoesNotExist()
        compose.onNodeWithText("Search").performClick()
        compose.onNodeWithText("Dictionary").assertIsDisplayed().performClick()
        compose.onNodeWithText("Delete").assertDoesNotExist()
        assertEquals(listOf("GREEN", "note", "copy", "search", "dictionary"), events)
    }

    @Test
    fun selectionBarLeavesOutDictionaryForAPassage() {
        setSelectionBar(existing = false, dictionary = false)
        compose.onNodeWithText("Search").assertIsDisplayed()
        compose.onNodeWithText("Dictionary").assertDoesNotExist()
    }

    @Test
    fun selectionBarOnAnExistingHighlightRingsItsColourAndOffersDelete() {
        setSelectionBar(existing = true, selected = HighlightColor.BLUE)
        compose.onNodeWithContentDescription("Blue highlight").assertIsSelected()
        compose.onNodeWithText("Edit note").assertExists()
        compose.onNodeWithText("Delete").performClick()
        assertEquals(listOf("delete"), events)
    }
}
