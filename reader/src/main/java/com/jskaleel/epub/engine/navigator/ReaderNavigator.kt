package com.jskaleel.epub.engine.navigator

import com.jskaleel.epub.engine.toLocator
import com.jskaleel.epub.model.BookLocation
import org.readium.r2.navigator.epub.EpubNavigatorFragment

/** What feature code may do with the visible book, without touching Readium types. */
internal interface ReaderNavigator {
    fun goForward(animated: Boolean): Boolean

    fun goBackward(animated: Boolean): Boolean

    fun go(location: BookLocation, animated: Boolean): Boolean
}

internal class EpubReaderNavigator(private val fragment: EpubNavigatorFragment) : ReaderNavigator {
    override fun goForward(animated: Boolean): Boolean = fragment.goForward(animated)

    override fun goBackward(animated: Boolean): Boolean = fragment.goBackward(animated)

    override fun go(location: BookLocation, animated: Boolean): Boolean {
        val locator = location.toLocator() ?: return false
        return fragment.go(locator, animated)
    }
}
