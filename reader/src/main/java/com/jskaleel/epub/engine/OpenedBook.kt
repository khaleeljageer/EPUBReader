package com.jskaleel.epub.engine

import com.jskaleel.epub.model.Book
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.TocEntry
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.ReadingProgression
import org.readium.r2.shared.publication.services.locateProgression
import org.readium.r2.shared.publication.services.positions

/**
 * A book that is open in the engine. Owns the Readium [publication]; call [close] when the reader goes away.
 * Screens use it through [ReadableBook]; the Readium objects are for the `engine` package only.
 */
internal class OpenedBook(override val book: Book, val publication: Publication) :
    ReadableBook,
    AutoCloseable {
    val navigatorFactory: EpubNavigatorFactory by lazy { EpubNavigatorFactory(publication) }

    override val tableOfContents: List<TocEntry> by lazy { flatten(publication.tableOfContents, level = 0) }

    override val isRightToLeft: Boolean
        get() = publication.metadata.readingProgression == ReadingProgression.RTL

    private val readingOrderHrefs: List<String> by lazy {
        publication.readingOrder.map { it.url().removeFragment().toString() }
    }

    private val tocReadingOrderIndex: List<Int?> by lazy {
        tableOfContents.map { entry -> entry.href?.let { readingOrderHrefs.indexOf(it).takeIf { i -> i >= 0 } } }
    }

    private val positionsLock = Mutex()
    private var cachedPositionCount: Int? = null

    override fun chapterIndexAt(location: BookLocation): Int? {
        val info = location.info() ?: return null
        val current = readingOrderHrefs.indexOf(info.href).takeIf { it >= 0 } ?: return null
        // The last TOC entry that starts in this or an earlier resource.
        return tocReadingOrderIndex.indices.lastOrNull { i ->
            val index = tocReadingOrderIndex[i]
            index != null && index <= current
        }
    }

    override suspend fun positionCount(): Int = positionsLock.withLock {
        cachedPositionCount ?: publication.positions().size.also { cachedPositionCount = it }
    }

    override suspend fun locationAt(progression: Double): BookLocation? =
        publication.locateProgression(progression.coerceIn(0.0, 1.0))?.toBookLocation()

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
