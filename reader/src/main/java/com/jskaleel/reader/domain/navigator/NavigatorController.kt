/*
 * The Bridge: this is the ONLY navigation surface the ViewModel (Phase 3) is allowed to see.
 * It depends on Locator (a Readium *shared* type — legitimate domain vocabulary for "a
 * position in a book") and on the module's own [ReaderPreferences], never on
 * EpubNavigatorFragment, EpubNavigatorFactory, or EpubPreferences.
 *
 * The concrete implementation ([com.jskaleel.reader.data.navigator.EpubNavigatorControllerImpl])
 * wraps a live EpubNavigatorFragment and is owned by the Compose host that actually commits
 * that fragment to a FragmentManager — so the ViewModel never holds a Fragment reference,
 * can't leak one across a configuration change, and can be unit-tested against a fake
 * NavigatorController with no Android runtime at all.
 */
package com.jskaleel.reader.domain.navigator

import com.jskaleel.reader.domain.model.Highlight
import com.jskaleel.reader.domain.model.ReaderPreferences
import com.jskaleel.reader.domain.model.ReaderSelection
import kotlinx.coroutines.flow.StateFlow
import org.readium.r2.shared.publication.Locator

interface NavigatorController {

    /** The navigator's live position. Null until the underlying fragment has attached. */
    val currentLocator: StateFlow<Locator?>

    /** Jumps to an exact locator (used for resume, TOC entries, search results, bookmarks). */
    suspend fun go(locator: Locator, animated: Boolean = true): Boolean

    /** Turns to the next page. Returns false if already at the end of the publication. */
    suspend fun goForward(animated: Boolean = true): Boolean

    /** Turns to the previous page. Returns false if already at the start of the publication. */
    suspend fun goBackward(animated: Boolean = true): Boolean

    /** Applies a காட்சி (Display sheet) change to the live navigator immediately. */
    fun applyPreferences(preferences: ReaderPreferences)

    /**
     * Renders [highlights] as decorations over the text. Called with the full current set each
     * time it changes (Readium's applyDecorations replaces a whole decoration group), so adds,
     * removes, and recolors all flow through this one call.
     */
    suspend fun applyHighlightDecorations(highlights: List<Highlight>)

    /** The current text selection, or null if nothing is selected. Read before clearing. */
    suspend fun currentSelection(): ReaderSelection?

    /** Dismisses the active text selection in the navigator. */
    fun clearSelection()
}
