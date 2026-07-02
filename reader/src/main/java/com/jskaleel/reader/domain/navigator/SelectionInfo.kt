/*
 * A text selection, reduced to just what the annotation flow needs: the serialized locator to
 * persist/highlight and the selected text (for the "Copy" action and as the highlight's quote).
 * The optional bounds are the selection's rectangle in the navigator view's pixel space, used
 * only to position the selection popover near the selection; null when unavailable, in which
 * case the popover falls back to a fixed position.
 *
 * Kept as a plain domain type (not Readium's Selection) so the ViewModel and popover never
 * import a navigator type — the mapping from Readium's Selection lives in the host/controller.
 */
package com.jskaleel.reader.domain.navigator

data class SelectionInfo(
    val locatorJson: String,
    val text: String,
    val boundsLeftPx: Int? = null,
    val boundsTopPx: Int? = null,
    val boundsRightPx: Int? = null,
    val boundsBottomPx: Int? = null,
)
