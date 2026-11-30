package com.jskaleel.epub.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageMatcherTest {
    private fun at(href: String = "ch1.xhtml", progression: Double? = 0.0, position: Int? = null) =
        LocationInfo(href, title = null, progression = progression, totalProgression = null, position = position)

    @Test
    fun `a bookmark anywhere on the visible page matches`() {
        // Page 3 of 5 covers progression [0.4, 0.6).
        val page = at(progression = 0.4)
        assertTrue(PageMatcher.isOnPage(at(progression = 0.4), page, pagesInResource = 5))
        assertTrue(PageMatcher.isOnPage(at(progression = 0.55), page, pagesInResource = 5))
        assertFalse(PageMatcher.isOnPage(at(progression = 0.6), page, pagesInResource = 5))
        assertFalse(PageMatcher.isOnPage(at(progression = 0.39), page, pagesInResource = 5))
    }

    @Test
    fun `other chapters never match`() {
        assertFalse(PageMatcher.isOnPage(at(href = "ch2.xhtml", progression = 0.4), at(progression = 0.4), 5))
    }

    @Test
    fun `without a page count the readium position is compared`() {
        assertTrue(PageMatcher.isOnPage(at(position = 12), at(position = 12), pagesInResource = null))
        assertFalse(PageMatcher.isOnPage(at(position = 12), at(position = 13), pagesInResource = null))
        assertFalse(PageMatcher.isOnPage(at(position = null), at(position = null), pagesInResource = null))
    }
}
