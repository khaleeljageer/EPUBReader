package com.jskaleel.reader.presentation

/**
 * Which bottom sheet the chrome currently has open. Only DISPLAY exists in Phase 4; TOC,
 * SEARCH, and MARKS are added in Phase 5/6 as new cases — existing call sites (the `when` in
 * ReaderScreen) will force-fail to compile until handled, which is the point (OCP: adding a
 * sheet is additive everywhere except the one exhaustive `when`).
 */
enum class ReaderSheet {
    DISPLAY,
}
