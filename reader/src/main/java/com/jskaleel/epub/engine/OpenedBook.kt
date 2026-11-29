package com.jskaleel.epub.engine

import com.jskaleel.epub.model.Book
import com.jskaleel.epub.model.TocEntry
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Publication

/**
 * A book that is open in the engine. Owns the Readium [publication]; call [close] when the reader goes away.
 * Feature code uses [book] and [tableOfContents]; the Readium objects are for the `engine` package only.
 */
internal class OpenedBook(val book: Book, val publication: Publication) : AutoCloseable {
    val navigatorFactory: EpubNavigatorFactory by lazy { EpubNavigatorFactory(publication) }

    val tableOfContents: List<TocEntry> by lazy { flatten(publication.tableOfContents, level = 0) }

    private fun flatten(links: List<Link>, level: Int): List<TocEntry> = links.flatMap { link ->
        val entry = TocEntry(
            title = link.title?.trim().orEmpty(),
            level = level,
            location = publication.locatorFromLink(link)?.toBookLocation(),
            href = link.url().removeFragment().toString(),
        )
        listOf(entry) + flatten(link.children, level + 1)
    }

    override fun close() = publication.close()
}
