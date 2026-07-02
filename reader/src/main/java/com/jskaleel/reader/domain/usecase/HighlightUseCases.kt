package com.jskaleel.reader.domain.usecase

import com.jskaleel.reader.domain.model.Highlight
import com.jskaleel.reader.domain.model.HighlightStyle
import com.jskaleel.reader.domain.repository.HighlightRepository
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject

class ObserveHighlightsUseCase @Inject constructor(
    private val repository: HighlightRepository,
) {
    operator fun invoke(bookId: String): Flow<List<Highlight>> = repository.observeHighlights(bookId)
}

/** Creates a highlight from a text selection (the selection popover's 4 color swatches). */
class AddHighlightUseCase @Inject constructor(
    private val repository: HighlightRepository,
) {
    suspend operator fun invoke(
        bookId: String,
        locatorJson: String,
        quote: String,
        tint: Long,
        style: HighlightStyle = HighlightStyle.HIGHLIGHT,
        note: String? = null,
    ): Highlight {
        val highlight = Highlight(
            id = UUID.randomUUID().toString(),
            bookId = bookId,
            locatorJson = locatorJson,
            tint = tint,
            style = style,
            quote = quote,
            note = note,
        )
        repository.upsertHighlight(highlight)
        return highlight
    }
}

/** Attaches or updates a note on an existing highlight (the "Note" action in Marks). */
class UpdateHighlightNoteUseCase @Inject constructor(
    private val repository: HighlightRepository,
) {
    suspend operator fun invoke(highlightId: String, note: String?) {
        val existing = repository.highlight(highlightId) ?: return
        repository.upsertHighlight(existing.copy(note = note))
    }
}

/** Changes an existing highlight's color in place (same id), used by the popover's recolor swatches. */
class RecolorHighlightUseCase @Inject constructor(
    private val repository: HighlightRepository,
) {
    suspend operator fun invoke(highlightId: String, tint: Long) {
        val existing = repository.highlight(highlightId) ?: return
        repository.upsertHighlight(existing.copy(tint = tint))
    }
}

class RemoveHighlightUseCase @Inject constructor(
    private val repository: HighlightRepository,
) {
    suspend operator fun invoke(id: String) = repository.deleteHighlight(id)
}
