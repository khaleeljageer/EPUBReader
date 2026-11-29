package com.jskaleel.epub.feature.reader

/** What a tap on the page does (CLAUDE.md §6.1). */
internal enum class TapZone { PREVIOUS, CENTER, NEXT }

internal object TapZones {
    /** Each edge zone covers 28 % of the page width. */
    const val EDGE_FRACTION = 0.28f

    /**
     * Maps a tap at [x] on a page [width] wide to a zone. Left = previous and right = next for left-to-right
     * books; mirrored for right-to-left books.
     */
    fun zoneAt(x: Float, width: Float, isRightToLeft: Boolean): TapZone {
        if (width <= 0f) return TapZone.CENTER
        val fraction = (x / width).coerceIn(0f, 1f)
        val zone = when {
            fraction < EDGE_FRACTION -> TapZone.PREVIOUS
            fraction > 1f - EDGE_FRACTION -> TapZone.NEXT
            else -> TapZone.CENTER
        }
        return if (isRightToLeft) zone.mirrored() else zone
    }

    private fun TapZone.mirrored(): TapZone = when (this) {
        TapZone.PREVIOUS -> TapZone.NEXT
        TapZone.NEXT -> TapZone.PREVIOUS
        TapZone.CENTER -> TapZone.CENTER
    }
}
