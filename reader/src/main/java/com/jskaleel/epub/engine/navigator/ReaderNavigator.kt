package com.jskaleel.epub.engine.navigator

import androidx.compose.ui.graphics.Color
import com.jskaleel.epub.engine.decoration.ReaderDecorations
import com.jskaleel.epub.engine.toBookLocation
import com.jskaleel.epub.engine.toLocator
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.Highlight
import org.readium.r2.navigator.epub.EpubNavigatorFragment

/** What screens may do with the visible book, without touching Readium types. */
internal interface ReaderNavigator {
    fun goForward(animated: Boolean): Boolean

    fun goBackward(animated: Boolean): Boolean

    fun go(location: BookLocation, animated: Boolean): Boolean

    /** Start of the text visible on the current page, for bookmark excerpts. */
    suspend fun visibleText(): String?

    /**
     * The first element visible on the page, precise enough for read-aloud to start there. The reader's position
     * only has the progression through the chapter file, which Readium's TTS ignores (it would start at the top of
     * the file).
     */
    suspend fun firstVisibleLocation(): BookLocation?

    /** Draws [highlights] (and note markers) on the pages. */
    suspend fun showHighlights(highlights: List<Highlight>, isDarkTheme: Boolean, accent: Color)

    fun clearSelection()

    /** Marks a search hit on the page; null clears it. */
    suspend fun showSearchHit(location: BookLocation?)

    /** Marks the sentence being read aloud; null clears it. */
    suspend fun showTtsUtterance(location: BookLocation?, tint: Color)
}

internal class EpubReaderNavigator(private val fragment: EpubNavigatorFragment) : ReaderNavigator {
    override fun goForward(animated: Boolean): Boolean = fragment.goForward(animated)

    override fun goBackward(animated: Boolean): Boolean = fragment.goBackward(animated)

    override fun go(location: BookLocation, animated: Boolean): Boolean {
        val locator = location.toLocator() ?: return false
        return fragment.go(locator, animated)
    }

    override suspend fun firstVisibleLocation(): BookLocation? = fragment.firstVisibleElementLocator()?.toBookLocation()

    override suspend fun visibleText(): String? {
        val text = fragment.firstVisibleElementLocator()?.text ?: return null
        return listOfNotNull(text.highlight, text.after)
            .joinToString(" ")
            .replace(WHITESPACE, " ")
            .trim()
            .take(EXCERPT_LENGTH)
            .takeIf { it.isNotEmpty() }
    }

    override suspend fun showHighlights(highlights: List<Highlight>, isDarkTheme: Boolean, accent: Color) {
        fragment.applyDecorations(
            ReaderDecorations.decorationsFor(highlights, isDarkTheme, accent),
            ReaderDecorations.HIGHLIGHTS_GROUP,
        )
    }

    override fun clearSelection() = fragment.clearSelection()

    override suspend fun showTtsUtterance(location: BookLocation?, tint: Color) {
        fragment.applyDecorations(ReaderDecorations.ttsDecoration(location, tint), ReaderDecorations.TTS_GROUP)
    }

    override suspend fun showSearchHit(location: BookLocation?) {
        fragment.applyDecorations(ReaderDecorations.searchHitDecoration(location), ReaderDecorations.SEARCH_GROUP)
    }

    private companion object {
        const val EXCERPT_LENGTH = 220
        val WHITESPACE = Regex("\\s+")
    }
}
