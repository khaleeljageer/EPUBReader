package com.jskaleel.epub.feature.contents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jskaleel.epub.data.repository.BookmarkRepository
import com.jskaleel.epub.data.repository.HighlightRepository
import com.jskaleel.epub.engine.ReadableBook
import com.jskaleel.epub.engine.info
import com.jskaleel.epub.feature.notes.NoteEditorState
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.Bookmark
import com.jskaleel.epub.model.Highlight
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.model.TocEntry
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal enum class ContentsTab { CONTENTS, BOOKMARKS, NOTES, HIGHLIGHTS }

internal data class TocRow(val entry: TocEntry, val page: Int?, val isCurrent: Boolean)

internal data class BookmarkItem(val bookmark: Bookmark, val page: Int?)

internal data class HighlightItem(val highlight: Highlight, val page: Int?)

internal data class ContentsUiState(
    val title: String = "",
    val author: String? = null,
    val coverPath: String? = null,
    val chapterCount: Int = 0,
    val currentChapter: Int? = null,
    val currentChapterTitle: String? = null,
    val toc: List<TocRow> = emptyList(),
    val bookmarks: List<BookmarkItem> = emptyList(),
    val notes: List<HighlightItem> = emptyList(),
    /** All highlights, for the tab count and export. */
    val highlights: List<HighlightItem> = emptyList(),
    val filter: HighlightColor? = null,
    val pageCount: Int? = null,
) {
    val filteredHighlights: List<HighlightItem>
        get() = if (filter == null) highlights else highlights.filter { it.highlight.color == filter }
}

internal sealed interface ContentsEffect {
    /** Something was deleted; offer Undo. */
    data object Deleted : ContentsEffect

    /** The reader is going to a location; close Contents. */
    data object Navigated : ContentsEffect
}

/** Contents · Bookmarks · Notes · Highlights (CLAUDE.md §6.3). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
internal class ContentsViewModel @Inject constructor(
    private val session: ReaderSession,
    private val bookmarkRepository: BookmarkRepository,
    private val highlightRepository: HighlightRepository,
) : ViewModel() {
    private val book: Flow<ReadableBook> =
        session.openState.mapNotNull { (it as? OpenState.Ready)?.book }.distinctUntilChanged()

    private val filter = MutableStateFlow<HighlightColor?>(null)

    private val tocPages: Flow<List<Int?>> = book.map { book ->
        book.tableOfContents.map { entry -> entry.location?.let { book.pageOf(it) } }
    }

    private data class Annotations(val bookmarks: List<BookmarkItem>, val highlights: List<HighlightItem>)

    private val annotations: Flow<Annotations> = book.flatMapLatest { book ->
        combine(bookmarkRepository.observe(book.book.id), highlightRepository.observe(book.book.id)) { marks, lights ->
            Annotations(
                bookmarks = marks.map { BookmarkItem(it, it.location.info()?.position) },
                highlights = lights.map { HighlightItem(it, it.location.info()?.position) },
            )
        }
    }

    private val pageCount: Flow<Int?> = book.map<ReadableBook, Int?> { it.positionCount() }

    val uiState: StateFlow<ContentsUiState> = combine(
        combine(book, tocPages, pageCount) { b, pages, count -> Triple(b, pages, count) },
        session.currentLocation,
        annotations,
        filter,
    ) { (book, pages, count), current, notes, selectedFilter ->
        val currentIndex = current?.let(book::chapterIndexAt)
        ContentsUiState(
            title = book.book.title,
            author = book.book.author,
            coverPath = book.book.coverPath,
            chapterCount = book.tableOfContents.count { it.level == 0 && it.location != null },
            currentChapter = currentIndex?.plus(1),
            currentChapterTitle = currentIndex?.let { book.tableOfContents[it].title }?.takeIf { it.isNotBlank() },
            toc = book.tableOfContents.mapIndexed { i, entry -> TocRow(entry, pages.getOrNull(i), i == currentIndex) },
            bookmarks = notes.bookmarks,
            notes = notes.highlights.filter { it.highlight.hasNote },
            highlights = notes.highlights,
            filter = selectedFilter,
            pageCount = count,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ContentsUiState())

    private val _noteEditor = MutableStateFlow<NoteEditorState?>(null)
    val noteEditor: StateFlow<NoteEditorState?> = _noteEditor.asStateFlow()

    private val effectChannel = Channel<ContentsEffect>(Channel.BUFFERED)
    val effects: Flow<ContentsEffect> = effectChannel.receiveAsFlow()

    private var undo: (suspend () -> Unit)? = null

    fun selectFilter(color: HighlightColor?) {
        filter.value = color
    }

    fun goTo(location: BookLocation) {
        session.requestLocation(location)
        effectChannel.trySend(ContentsEffect.Navigated)
    }

    /** Returns false when [page] is outside the book. */
    fun goToPage(page: Int): Boolean {
        val count = uiState.value.pageCount ?: return false
        if (page !in 1..count) return false
        val book = (session.openState.value as? OpenState.Ready)?.book ?: return false
        viewModelScope.launch { book.locationOfPage(page)?.let(::goTo) }
        return true
    }

    fun deleteBookmark(bookmark: Bookmark) {
        viewModelScope.launch {
            val deleted = bookmarkRepository.delete(bookmark.id) ?: return@launch
            undo = { bookmarkRepository.restore(deleted) }
            effectChannel.send(ContentsEffect.Deleted)
        }
    }

    fun deleteHighlight(highlight: Highlight) {
        viewModelScope.launch {
            val deleted = highlightRepository.delete(highlight.id) ?: return@launch
            undo = { highlightRepository.restore(deleted) }
            effectChannel.send(ContentsEffect.Deleted)
        }
    }

    fun undoDelete() {
        val action = undo ?: return
        undo = null
        viewModelScope.launch { action() }
    }

    fun editNote(item: HighlightItem) {
        val highlight = item.highlight
        _noteEditor.value = NoteEditorState(
            quote = highlight.text,
            chapterTitle = highlight.chapterTitle,
            page = item.page,
            color = highlight.color,
            note = highlight.note.orEmpty(),
            alsoBookmark = false,
            highlightId = highlight.id,
            location = highlight.location,
        )
    }

    fun updateNote(transform: (NoteEditorState) -> NoteEditorState) {
        _noteEditor.update { it?.let(transform) }
    }

    fun cancelNote() {
        _noteEditor.value = null
    }

    fun saveNote() {
        val editor = _noteEditor.value ?: return
        _noteEditor.value = null
        val id = editor.highlightId ?: return
        viewModelScope.launch {
            highlightRepository.setColor(id, editor.color)
            highlightRepository.setNote(id, editor.note)
            if (editor.alsoBookmark) {
                val bookId = (session.openState.value as? OpenState.Ready)?.book?.book?.id ?: return@launch
                bookmarkRepository.add(
                    Bookmark(
                        bookId = bookId,
                        location = editor.location,
                        chapterTitle = editor.chapterTitle,
                        excerpt = editor.quote,
                        progression = editor.location.info()?.totalProgression ?: 0.0,
                        createdAt = 0,
                    ),
                )
            }
        }
    }
}
