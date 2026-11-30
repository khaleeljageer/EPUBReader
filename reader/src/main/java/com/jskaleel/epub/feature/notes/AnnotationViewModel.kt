package com.jskaleel.epub.feature.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jskaleel.epub.data.repository.BookmarkRepository
import com.jskaleel.epub.data.repository.HighlightRepository
import com.jskaleel.epub.engine.ReadableBook
import com.jskaleel.epub.engine.info
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.Bookmark
import com.jskaleel.epub.model.Highlight
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.model.PageRect
import com.jskaleel.epub.model.TextSelection
import com.jskaleel.epub.session.OpenState
import com.jskaleel.epub.session.ReaderSession
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the selection bar is acting on. */
internal sealed interface ActiveSelection {
    val rect: PageRect?

    /** Freshly selected text: the bar can create a highlight or a note. */
    data class NewText(val selection: TextSelection) : ActiveSelection {
        override val rect: PageRect? get() = selection.rect
    }

    /** A tapped highlight: the bar can recolour it, edit its note or delete it. */
    data class ExistingHighlight(val highlight: Highlight, override val rect: PageRect?) : ActiveSelection
}

/** The note editor sheet (CLAUDE.md §6.6). */
internal data class NoteEditorState(
    val quote: String,
    val chapterTitle: String?,
    val page: Int?,
    val color: HighlightColor,
    val note: String,
    val alsoBookmark: Boolean,
    /** Null while adding a note to new text. */
    val highlightId: Long?,
    val location: BookLocation,
) {
    val isEditing: Boolean get() = highlightId != null
}

internal sealed interface AnnotationEffect {
    /** The page selection should be cleared (the action is done). */
    data object ClearSelection : AnnotationEffect
}

/** Highlights and notes: the selection bar, the note editor and the decorations on the page (features 3 and 5). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
internal class AnnotationViewModel @Inject constructor(
    private val session: ReaderSession,
    private val highlightRepository: HighlightRepository,
    private val bookmarkRepository: BookmarkRepository,
) : ViewModel() {
    private val book: StateFlow<ReadableBook?> = session.openState
        .mapNotNull { (it as? OpenState.Ready)?.book }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Every highlight of the book, drawn on the pages. */
    val highlights: StateFlow<List<Highlight>> = book
        .mapNotNull { it }
        .flatMapLatest { highlightRepository.observe(it.book.id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _active = MutableStateFlow<ActiveSelection?>(null)
    val active: StateFlow<ActiveSelection?> = _active.asStateFlow()

    private val _noteEditor = MutableStateFlow<NoteEditorState?>(null)
    val noteEditor: StateFlow<NoteEditorState?> = _noteEditor.asStateFlow()

    private val effectChannel = Channel<AnnotationEffect>(Channel.BUFFERED)
    val effects: Flow<AnnotationEffect> = effectChannel.receiveAsFlow()

    /** Colour used for the last highlight, preselected for the next note. */
    private var lastColor = HighlightColor.YELLOW

    fun onSelectionChanged(selection: TextSelection?) {
        if (selection == null) {
            _active.update { if (it is ActiveSelection.NewText) null else it }
        } else if (selection.text.isNotBlank()) {
            _active.value = ActiveSelection.NewText(selection)
        }
    }

    fun onHighlightTapped(highlightId: Long, rect: PageRect?) {
        val highlight = highlights.value.firstOrNull { it.id == highlightId } ?: return
        _active.value = ActiveSelection.ExistingHighlight(highlight, rect)
    }

    /** Hides the bar (e.g. the user tapped elsewhere on the page). */
    fun dismiss() {
        if (_active.value != null) {
            _active.value = null
            effectChannel.trySend(AnnotationEffect.ClearSelection)
        }
    }

    /** A colour dot was tapped: highlight the selection, or recolour the tapped highlight. */
    fun applyColor(color: HighlightColor) {
        val active = _active.value ?: return
        lastColor = color
        viewModelScope.launch {
            when (active) {
                is ActiveSelection.NewText -> addHighlight(
                    active.selection.location,
                    active.selection.text,
                    color,
                    null,
                )

                is ActiveSelection.ExistingHighlight -> highlightRepository.setColor(active.highlight.id, color)
            }
        }
        dismiss()
    }

    fun deleteHighlight() {
        val active = _active.value as? ActiveSelection.ExistingHighlight ?: return
        viewModelScope.launch { highlightRepository.delete(active.highlight.id) }
        dismiss()
    }

    /** Opens the note editor for the selection or the tapped highlight. */
    fun openNoteEditor() {
        val active = _active.value ?: return
        val book = book.value ?: return
        _noteEditor.value = when (active) {
            is ActiveSelection.NewText -> NoteEditorState(
                quote = active.selection.text.trim(),
                chapterTitle = chapterTitle(book, active.selection.location),
                page = active.selection.location.info()?.position,
                color = lastColor,
                note = "",
                alsoBookmark = false,
                highlightId = null,
                location = active.selection.location,
            )

            is ActiveSelection.ExistingHighlight -> NoteEditorState(
                quote = active.highlight.text,
                chapterTitle = active.highlight.chapterTitle,
                page = active.highlight.location.info()?.position,
                color = active.highlight.color,
                note = active.highlight.note.orEmpty(),
                alsoBookmark = false,
                highlightId = active.highlight.id,
                location = active.highlight.location,
            )
        }
        _active.value = null
    }

    fun updateNote(transform: (NoteEditorState) -> NoteEditorState) {
        _noteEditor.update { it?.let(transform) }
    }

    fun cancelNote() {
        _noteEditor.value = null
        effectChannel.trySend(AnnotationEffect.ClearSelection)
    }

    /** Creates or updates the highlight behind the note (a note always has a highlight). */
    fun saveNote() {
        val editor = _noteEditor.value ?: return
        _noteEditor.value = null
        lastColor = editor.color
        viewModelScope.launch {
            val id = editor.highlightId
            if (id == null) {
                addHighlight(editor.location, editor.quote, editor.color, editor.note)
            } else {
                highlightRepository.setColor(id, editor.color)
                highlightRepository.setNote(id, editor.note)
            }
            if (editor.alsoBookmark) addBookmark(editor)
        }
        effectChannel.trySend(AnnotationEffect.ClearSelection)
    }

    private suspend fun addHighlight(location: BookLocation, text: String, color: HighlightColor, note: String?) {
        val book = book.value ?: return
        highlightRepository.add(
            Highlight(
                bookId = book.book.id,
                location = location,
                color = color,
                text = text.trim(),
                note = note,
                chapterTitle = chapterTitle(book, location),
                progression = progressionOf(location),
                createdAt = 0,
                updatedAt = 0,
            ),
        )
    }

    private suspend fun addBookmark(editor: NoteEditorState) {
        val book = book.value ?: return
        bookmarkRepository.add(
            Bookmark(
                bookId = book.book.id,
                location = editor.location,
                chapterTitle = editor.chapterTitle,
                excerpt = editor.quote,
                progression = progressionOf(editor.location),
                createdAt = 0,
            ),
        )
    }

    private fun chapterTitle(book: ReadableBook, location: BookLocation): String? =
        book.chapterIndexAt(location)?.let { book.tableOfContents[it].title }?.takeIf { it.isNotBlank() }

    /** Selection locators may lack the book-wide progression; fall back to the reader's current one. */
    private fun progressionOf(location: BookLocation): Double = location.info()?.totalProgression
        ?: session.currentLocation.value?.info()?.totalProgression
        ?: 0.0
}
