/*
 * The four highlight colors from the mockup. Stored as ARGB Longs (matching Highlight.tint's
 * type) so the exact same value a swatch shows is what's persisted and what
 * Decoration.Style.Highlight(tint) renders — no lossy Color<->Long round-tripping in between.
 */
package com.jskaleel.reader.presentation.ui

import androidx.compose.ui.graphics.Color

object HighlightSwatches {
    const val YELLOW: Long = 0xFFFFD54F
    const val GREEN: Long = 0xFF81C784
    const val BLUE: Long = 0xFF64B5F6
    const val PINK: Long = 0xFFF06292

    val all: List<Long> = listOf(YELLOW, GREEN, BLUE, PINK)

    fun color(tint: Long): Color = Color(tint)
}
