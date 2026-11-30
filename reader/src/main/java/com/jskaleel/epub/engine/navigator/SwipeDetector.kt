package com.jskaleel.epub.engine.navigator

import kotlin.math.abs

/**
 * Recognises the start of a horizontal page swipe from raw touch events, without consuming them (Readium still
 * turns the page). A drag that starts after a long press is a text selection, not a swipe.
 *
 * @param touchSlop distance in px a finger must move before it counts as a drag.
 * @param longPressMillis time after which a held finger selects text instead of swiping.
 */
internal class SwipeDetector(private val touchSlop: Float, private val longPressMillis: Long) {
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var decided = true

    fun onDown(x: Float, y: Float, time: Long) {
        downX = x
        downY = y
        downTime = time
        decided = false
    }

    /** True once per gesture, on the move that makes it a horizontal swipe. */
    fun onMove(x: Float, y: Float, time: Long): Boolean {
        if (decided) return false
        val dx = abs(x - downX)
        val dy = abs(y - downY)
        if (dx < touchSlop && dy < touchSlop) {
            // Still holding in place: once the long-press time passes, this gesture selects text.
            if (time - downTime >= longPressMillis) decided = true
            return false
        }
        decided = true
        return dx > dy && time - downTime < longPressMillis
    }

    fun onUp() {
        decided = true
    }
}
