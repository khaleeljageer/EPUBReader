/*
 * Every gesture and system event the reader screen can produce, funneled through one entry
 * point (ReaderViewModel.onIntent). Two of these — OnNavigatorReady and OnLocatorChanged — are
 * system events fired by NavigatorFragmentHost rather than direct user gestures; they're kept
 * in the same sealed type rather than a separate "ViewEvent" hierarchy because the reducer
 * treats them identically (a single, traceable "what happened" -> "how state changes" path).
 */
package com.jskaleel.reader.presentation

import com.jskaleel.reader.domain.model.ReaderPreferences
import com.jskaleel.reader.domain.navigator.NavigatorController
import org.readium.r2.shared.publication.Locator

sealed interface ReaderIntent {

    /** Re-attempts opening the publication after a failure. */
    data object Retry : ReaderIntent

    /** Fired once by NavigatorFragmentHost after it commits the navigator fragment. */
    data class OnNavigatorReady(val controller: NavigatorController) : ReaderIntent

    /** Fired on every navigator position change (page turn, TOC jump, resume, ...). */
    data class OnLocatorChanged(val locator: Locator) : ReaderIntent

    /** The top-bar bookmark icon. */
    data object ToggleBookmark : ReaderIntent

    /** A change committed from the காட்சி (Display) sheet. */
    data class OnDisplayPreferencesChanged(val preferences: ReaderPreferences) : ReaderIntent

    /** Center-tap immersive toggle. */
    data object ToggleChrome : ReaderIntent

    /** Left-edge tap zone or an explicit "previous page" control. */
    data object GoBackward : ReaderIntent

    /** Right-edge tap zone or an explicit "next page" control. */
    data object GoForward : ReaderIntent

    /** Opens a bottom sheet (bottom toolbar icons). */
    data class OpenSheet(val sheet: ReaderSheet) : ReaderIntent

    /** Dismisses whichever sheet is open. */
    data object CloseSheet : ReaderIntent

    /** A TOC sheet row tap — href from the flattened TocEntry. */
    data class OnTocEntrySelected(val href: String) : ReaderIntent

    /** Debounced as the user types in the Search sheet. */
    data class OnSearchQueryChanged(val query: String) : ReaderIntent

    /** A Search sheet result row tap. */
    data class OnSearchResultSelected(val locatorJson: String) : ReaderIntent

    /** The brightness slider on the Display sheet. */
    data class OnBrightnessChanged(val value: Float) : ReaderIntent

    /** Back press / explicit close action. */
    data object Close : ReaderIntent
}
