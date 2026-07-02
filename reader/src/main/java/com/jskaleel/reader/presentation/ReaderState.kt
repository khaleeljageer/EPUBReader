/*
 * The single source of truth the Compose UI renders. Deliberately holds the Readium *shared*
 * types Publication and Locator directly (both are read-only domain vocabulary from the
 * reader's point of view) but nothing from the navigator package — Phase 4's chrome renders
 * off this state and off the NavigatorController handed to it via onNavigatorReady, never off
 * a Fragment reference.
 */
package com.jskaleel.reader.presentation

import androidx.compose.runtime.Immutable
import com.jskaleel.reader.api.EpubReaderConfig
import com.jskaleel.reader.domain.model.Bookmark
import com.jskaleel.reader.domain.model.Highlight
import com.jskaleel.reader.domain.model.ReaderPreferences
import com.jskaleel.reader.domain.model.ReaderSelection
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

@Immutable
data class ReaderState(
    val bookId: String = "",
    val bookTitle: String = "",
    val loading: Boolean = true,
    val error: String? = null,
    val config: EpubReaderConfig = EpubReaderConfig(),
    val publication: Publication? = null,
    /** Where the navigator should open to; null means "start of book" (no saved position). */
    val initialLocator: Locator? = null,
    val currentLocator: Locator? = null,
    val display: ReaderPreferences = ReaderPreferences.default(),
    val bookmarks: List<Bookmark> = emptyList(),
    val highlights: List<Highlight> = emptyList(),
    /** Flattened, depth-indented table of contents — built once when the publication opens. */
    val toc: List<TocEntry> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<SearchResult> = emptyList(),
    val isSearching: Boolean = false,
    /**
     * A just-made text selection awaiting a highlight action, or null. Drives the selection
     * popover (4 colors / note / copy). Distinct from [activeHighlightId], which is an
     * already-saved highlight the reader tapped to edit.
     */
    val pendingSelection: ReaderSelection? = null,
    /** An existing highlight the reader tapped, opened for recolor/note/remove. */
    val activeHighlightId: String? = null,
    /** Non-null while the note editor is open, holding the highlight id being annotated. */
    val noteEditorHighlightId: String? = null,
    val marksTab: MarksTab = MarksTab.HIGHLIGHTS,
    /** வாசி (read-aloud) bar visibility. */
    val ttsActive: Boolean = false,
    val ttsPlaying: Boolean = false,
    /** Speech rate multiplier; 1.0 is normal. */
    val ttsRate: Float = 1.0f,
    /**
     * Drives the immersive reading mode (top bar / bottom toolbar / system bars) Phase 4
     * renders. Center-tap toggles it; edge taps for page-turns never touch this flag.
     */
    val chromeVisible: Boolean = true,
    /** Which bottom sheet (Display, later TOC/Search/Marks) is currently open, if any. */
    val activeSheet: ReaderSheet? = null,
    /**
     * 0f..1f screen brightness override, or -1f for "use the system brightness" (the
     * pre-touch default). Deliberately session-only, not persisted — see ReaderViewModel's
     * onBrightnessChanged for why, and how to add persistence later if a host wants it.
     */
    val brightness: Float = BRIGHTNESS_FOLLOW_SYSTEM,
) {
    val chapterTitle: String
        get() = currentLocator?.title.orEmpty()

    val isCurrentLocatorBookmarked: Boolean
        get() {
            val locator = currentLocator ?: return false
            val locatorJson = locator.toJSON().toString()
            return bookmarks.any { it.locatorJson == locatorJson }
        }

    val isReady: Boolean
        get() = !loading && error == null && publication != null

    companion object {
        const val BRIGHTNESS_FOLLOW_SYSTEM = -1f
        const val BRIGHTNESS_MIN = 0.35f
        const val BRIGHTNESS_MAX = 1.0f
    }
}
