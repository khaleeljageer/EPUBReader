package com.jskaleel.epub.model

/** A rectangle in pixels, relative to the book view. */
internal data class PageRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val centerX: Float get() = (left + right) / 2f
}

/** Text the user selected on the page. [location] carries the text before, the selection and the text after. */
internal data class TextSelection(val location: BookLocation, val text: String, val rect: PageRect?)
