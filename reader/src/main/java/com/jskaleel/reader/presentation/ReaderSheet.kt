package com.jskaleel.reader.presentation

/**
 * Which bottom sheet the chrome currently has open. TOC and SEARCH are wired in Phase 5;
 * MARKS (highlights/notes/bookmarks list) is added in Phase 6 as another additive case.
 */
enum class ReaderSheet {
    DISPLAY,
    TOC,
    SEARCH,
}
