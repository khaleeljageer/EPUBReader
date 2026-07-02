/*
 * A live text selection, reduced to just what the domain/persistence layers need: where it is
 * (locatorJson) and what it says (quote). The on-screen bounding rectangle a popover would
 * anchor to is deliberately NOT here — that's a presentation concern, and keeping it out means
 * AddHighlightUseCase and the repositories never see an android.graphics type.
 */
package com.jskaleel.reader.domain.model

data class ReaderSelection(
    val locatorJson: String,
    val quote: String,
)
