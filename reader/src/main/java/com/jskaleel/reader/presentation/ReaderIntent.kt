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

    // --- Annotation (Phase 6) ---

    /** Fired from the navigator's selection action menu ("Highlight"). Reads currentSelection(). */
    data object OnSelectionActionInvoked : ReaderIntent

    /** An existing highlight decoration was tapped in the text. */
    data class OnHighlightActivated(val highlightId: String) : ReaderIntent

    /**
     * A color swatch tapped in the selection popover. Applies to the pending selection (create
     * a new highlight) or to the active highlight (recolor), whichever is set.
     */
    data class OnHighlightColorPicked(val tint: Long) : ReaderIntent

    /** "Copy" in the selection popover. */
    data object OnCopySelection : ReaderIntent

    /** "Note" in the selection/highlight popover — opens the note editor. */
    data object OnAddNoteRequested : ReaderIntent

    /** Save the note editor's text onto the highlight it was opened for. */
    data class OnNoteSaved(val note: String) : ReaderIntent

    /** Close the note editor without saving. */
    data object OnNoteEditorDismissed : ReaderIntent

    /** "Remove highlight" — from the popover (active highlight) or a Marks list row. */
    data class OnRemoveHighlight(val highlightId: String) : ReaderIntent

    /** Dismiss the selection/highlight popover without acting. */
    data object OnSelectionDismissed : ReaderIntent

    /** Switch tabs in the Marks sheet. */
    data class OnMarksTabChanged(val tab: MarksTab) : ReaderIntent

    /** A bookmark row tapped in the Marks sheet — jump to it. */
    data class OnBookmarkSelected(val locatorJson: String) : ReaderIntent

    /** Delete a bookmark from the Marks sheet. */
    data class OnDeleteBookmark(val bookmarkId: String) : ReaderIntent

    // --- TTS / வாசி (Phase 7) ---

    /** வாசி toolbar icon — begin (or reveal) read-aloud. */
    data object StartTts : ReaderIntent

    /** Play/pause toggle on the TTS bar. */
    data object ToggleTtsPlayback : ReaderIntent

    /** Speed control on the TTS bar. */
    data class SetTtsRate(val rate: Float) : ReaderIntent

    /** Close the TTS bar and stop reading. */
    data object StopTts : ReaderIntent

    /** The brightness slider on the Display sheet. */
    data class OnBrightnessChanged(val value: Float) : ReaderIntent

    /** Back press / explicit close action. */
    data object Close : ReaderIntent
}
