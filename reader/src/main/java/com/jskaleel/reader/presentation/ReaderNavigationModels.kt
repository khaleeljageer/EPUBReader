/*
 * Pure presentation-layer projections of publication structure — neither is persisted or
 * routed through a repository/use case, so they don't belong in domain/model the way
 * Bookmark/Highlight do. Both are built directly from the already-open Publication held in
 * ReaderState.
 */
package com.jskaleel.reader.presentation

import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator

data class TocEntry(
    val title: String,
    val href: String,
    val depth: Int,
)

data class SearchResult(
    val chapterTitle: String,
    val snippet: String,
    val locatorJson: String,
)

/** Flattens a publication's (possibly nested) table of contents into a single indented list. */
fun List<Link>.toTocEntries(depth: Int = 0): List<TocEntry> = flatMap { link ->
    val entry = TocEntry(
        title = link.title?.takeIf { it.isNotBlank() } ?: link.href.toString(),
        href = link.href.toString(),
        depth = depth,
    )
    listOf(entry) + link.children.toTocEntries(depth + 1)
}

/** Builds a readable snippet from a search Locator's before/highlight/after text fragments. */
fun Locator.toSearchResult(): SearchResult {
    val before = text.before.orEmpty()
    val match = text.highlight.orEmpty()
    val after = text.after.orEmpty()
    return SearchResult(
        chapterTitle = title.orEmpty(),
        snippet = (before + "⟦$match⟧" + after).trim(),
        locatorJson = toJSON().toString(),
    )
}
