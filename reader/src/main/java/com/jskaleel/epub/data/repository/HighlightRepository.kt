package com.jskaleel.epub.data.repository

import com.jskaleel.epub.data.Clock
import com.jskaleel.epub.data.db.HighlightDao
import com.jskaleel.epub.data.db.toEntity
import com.jskaleel.epub.data.db.toModel
import com.jskaleel.epub.model.Highlight
import com.jskaleel.epub.model.HighlightColor
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Highlights and notes. A note is a highlight with non-blank note text. */
internal interface HighlightRepository {
    /** All highlights of a book in reading order (the Highlights tab and the page decorations). */
    fun observe(bookId: String): Flow<List<Highlight>>

    /** Highlights that carry a note (the Notes tab). */
    fun observeNotes(bookId: String): Flow<List<Highlight>>

    suspend fun get(id: Long): Highlight?

    /** Saves a new highlight (timestamps are set here) and returns its id. */
    suspend fun add(highlight: Highlight): Long

    suspend fun setColor(id: Long, color: HighlightColor)

    /** Sets or clears the note; blank text clears it. */
    suspend fun setNote(id: Long, note: String?)

    /** Deletes a highlight (and its note) and returns it for Undo. */
    suspend fun delete(id: Long): Highlight?

    suspend fun restore(highlight: Highlight)
}

internal class DefaultHighlightRepository @Inject constructor(
    private val dao: HighlightDao,
    private val clock: Clock,
) : HighlightRepository {
    override fun observe(bookId: String): Flow<List<Highlight>> = dao.observe(bookId).map { list ->
        list.map { it.toModel() }
    }

    override fun observeNotes(bookId: String): Flow<List<Highlight>> = dao.observeWithNotes(bookId).map { list ->
        list.map { it.toModel() }
    }

    override suspend fun get(id: Long): Highlight? = dao.get(id)?.toModel()

    override suspend fun add(highlight: Highlight): Long {
        val now = clock.now()
        return dao.insert(
            highlight.copy(id = 0, note = highlight.note.normalizedNote(), createdAt = now, updatedAt = now)
                .toEntity(),
        )
    }

    override suspend fun setColor(id: Long, color: HighlightColor) {
        val existing = dao.get(id) ?: return
        dao.update(existing.copy(color = color, updatedAt = clock.now()))
    }

    override suspend fun setNote(id: Long, note: String?) {
        val existing = dao.get(id) ?: return
        dao.update(existing.copy(note = note.normalizedNote(), updatedAt = clock.now()))
    }

    override suspend fun delete(id: Long): Highlight? {
        val existing = dao.get(id) ?: return null
        dao.delete(id)
        return existing.toModel()
    }

    override suspend fun restore(highlight: Highlight) {
        dao.insert(highlight.toEntity())
    }

    private fun String?.normalizedNote(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
}
