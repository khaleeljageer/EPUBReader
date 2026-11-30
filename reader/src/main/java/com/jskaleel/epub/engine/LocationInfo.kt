package com.jskaleel.epub.engine

import com.jskaleel.epub.model.BookLocation

/** The parts of a [BookLocation] the UI needs, read from the engine's locator. */
internal data class LocationInfo(
    /** Resource (chapter file) without fragment. */
    val href: String,
    val title: String?,
    /** 0–1 inside the resource. */
    val progression: Double?,
    /** 0–1 through the whole book. */
    val totalProgression: Double?,
    /** Readium position (1-based, about 1024 characters each). */
    val position: Int?,
)

internal fun BookLocation.info(): LocationInfo? {
    val locator = toLocator() ?: return null
    return LocationInfo(
        href = locator.href.removeFragment().toString(),
        title = locator.title,
        progression = locator.locations.progression,
        totalProgression = locator.locations.totalProgression,
        position = locator.locations.position,
    )
}

internal object PageMatcher {
    private const val EPSILON = 1e-6

    /**
     * Whether [saved] falls on the page that starts at [current]. With the number of pages in the current
     * resource known, the page covers `[progression, progression + 1 / pagesInResource)`, so a bookmark still
     * matches after the text reflows. Without it, the Readium position is compared.
     */
    fun isOnPage(saved: LocationInfo, current: LocationInfo, pagesInResource: Int?): Boolean {
        if (saved.href != current.href) return false
        val savedProgression = saved.progression
        val pageStart = current.progression
        if (pagesInResource != null && pagesInResource > 0 && savedProgression != null && pageStart != null) {
            val pageEnd = pageStart + 1.0 / pagesInResource
            return savedProgression >= pageStart - EPSILON && savedProgression < pageEnd - EPSILON
        }
        return saved.position != null && saved.position == current.position
    }
}
