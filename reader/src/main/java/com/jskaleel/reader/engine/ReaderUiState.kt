/*
 * The immutable snapshot the Compose UI renders. Only the navigator-bound types (Locator,
 * Decoration) leak through, because the chrome needs them to drive the navigator. Everything
 * the sheets render (TOC, search rows, marks) is plain data.
 */
package com.jskaleel.reader.engine

import androidx.compose.runtime.Immutable
import com.jskaleel.reader.api.EpubReaderConfig
import com.jskaleel.reader.store.StoredBookmark
import com.jskaleel.reader.store.StoredHighlight
import org.readium.r2.navigator.Decoration
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator

data class TocEntry(val title: String, val locatorHref: String, val depth: Int)
data class SearchResult(val chapter: String, val snippet: String, val locatorJson: String)

@Immutable
data class ReaderUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val config: EpubReaderConfig,
    val display: DisplaySettings = DisplaySettings.from(config),
    val bookTitle: String = "",
    val currentLocator: Locator? = null,
    val toc: List<TocEntry> = emptyList(),
    val highlights: List<StoredHighlight> = emptyList(),
    val highlightDecorations: List<Decoration> = emptyList(),
    val bookmarks: List<StoredBookmark> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<SearchResult> = emptyList(),
) {
    val chapterTitle: String
        get() = currentLocator?.title.orEmpty()

    val isCurrentBookmarked: Boolean
        get() = currentLocator?.let { loc ->
            bookmarks.any { it.locatorJson == loc.toJSON().toString() }
        } ?: false
}

internal fun Link.toTocEntry(depth: Int = 0): TocEntry =
    TocEntry(title = title ?: href.toString(), locatorHref = href.toString(), depth = depth)

internal fun Locator.toSearchResult(): SearchResult {
    val before = text.before.orEmpty()
    val match = text.highlight.orEmpty()
    val after = text.after.orEmpty()
    return SearchResult(
        chapter = title.orEmpty(),
        snippet = (before + "⟦$match⟧" + after).trim(),
        locatorJson = toJSON().toString(),
    )
}
