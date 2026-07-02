/*
 * The domain's view of "opening a book". Publication (org.readium.r2.shared.publication) is a
 * Readium *shared* model type — the actual domain vocabulary for a book's content and
 * structure — so it's allowed here per the architecture's layering rule. What must never leak
 * into domain is a *navigator* type (EpubNavigatorFragment, EpubNavigatorFactory,
 * EpubPreferences); those stay behind data/navigator and data/engine.
 */
package com.jskaleel.reader.domain.model

import org.readium.r2.shared.publication.Publication

sealed interface OpenPublicationResult {
    data class Success(val publication: Publication) : OpenPublicationResult

    data class Failure(
        val reason: OpenFailureReason,
        val message: String,
    ) : OpenPublicationResult
}

enum class OpenFailureReason {
    /** The source could not be read at all (missing file, unreadable content Uri, ...). */
    SOURCE_UNREADABLE,

    /** The asset was read but isn't a publication Readium recognizes. */
    UNSUPPORTED_FORMAT,

    /** The publication is protected (DRM/LCP) — this minimal reader has no contentProtections. */
    PROTECTED_PUBLICATION,

    /** Parsing failed for a reason not covered above. */
    OPEN_FAILED,
}
