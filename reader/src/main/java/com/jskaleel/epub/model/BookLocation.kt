package com.jskaleel.epub.model

/**
 * A position in a book. Wraps the engine's serialised locator (Readium `Locator` JSON) so the rest of the
 * library never sees engine types. Only the `engine` package creates or reads [json].
 */
@JvmInline
internal value class BookLocation(val json: String)
