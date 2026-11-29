package com.jskaleel.epub.engine

import com.jskaleel.epub.model.Book
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.model.TocEntry
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.ReadingProgression
import org.readium.r2.shared.publication.services.locateProgression
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.publication.services.search.SearchService
import org.readium.r2.shared.publication.services.search.search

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
    private var cachedPositions: List<Locator>? = null

    private suspend fun allPositions(): List<Locator> = positionsLock.withLock {
        cachedPositions ?: publication.positions().also { cachedPositions = it }
    }

    override fun chapterIndexAt(location: BookLocation): Int? {
        val info = location.info() ?: return null
        val current = readingOrderHrefs.indexOf(info.href).takeIf { it >= 0 } ?: return null
        // The last TOC entry that starts in this or an earlier resource.
        return tocReadingOrderIndex.indices.lastOrNull { i ->
            val index = tocReadingOrderIndex[i]
            index != null && index <= current
        }
    }

    override suspend fun positionCount(): Int = allPositions().size

    override suspend fun pageOf(location: BookLocation): Int? {
        val info = location.info() ?: return null
        info.position?.let { return it }
        val progression = info.progression ?: 0.0
        val positions = allPositions()
        val inResource = positions.withIndex().filter { it.value.href.removeFragment().toString() == info.href }
        val match =
            inResource.lastOrNull { (it.value.locations.progression ?: 0.0) <= progression + PROGRESSION_EPSILON }
                ?: inResource.firstOrNull()
        return match?.index?.plus(1)
    }

    override suspend fun locationOfPage(page: Int): BookLocation? = allPositions().getOrNull(page - 1)?.toBookLocation()

    override suspend fun search(query: String, wholeWord: Boolean): BookSearch? {
        val options = SearchService.Options(
            caseSensitive = false,
            diacriticSensitive = ReaderSettings.isTamil(book.language),
            wholeWord = wholeWord,
            language = book.language,
        )
        return publication.search(query, options)?.let(::ReadiumBookSearch)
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

    private companion object {
        const val PROGRESSION_EPSILON = 1e-6
    }
}
