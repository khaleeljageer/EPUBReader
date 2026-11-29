package com.jskaleel.epub.engine

import com.jskaleel.epub.model.BookLocation
import org.readium.r2.shared.publication.services.search.SearchIterator
import org.readium.r2.shared.util.Try

/** One match in the book: where it is and the text around it. */
internal data class SearchHit(
    val location: BookLocation,
    /** Resource the hit is in, for "This chapter" scoping. */
    val href: String,
    val before: String,
    val match: String,
    val after: String,
)

/** A running search. Each [next] returns the hits of the next part of the book, or null when it's done. */
internal interface BookSearch : AutoCloseable {
    suspend fun next(): List<SearchHit>?
}

internal class ReadiumBookSearch(private val iterator: SearchIterator) : BookSearch {
    override suspend fun next(): List<SearchHit>? = when (val page = iterator.next()) {
        is Try.Success -> page.value?.locators?.map { locator ->
            SearchHit(
                location = locator.toBookLocation(),
                href = locator.href.removeFragment().toString(),
                before = locator.text.before.orEmpty(),
                match = locator.text.highlight.orEmpty(),
                after = locator.text.after.orEmpty(),
            )
        }

        // A failing resource ends the search instead of crashing it.
        is Try.Failure -> null
    }

    override fun close() = iterator.close()
}
