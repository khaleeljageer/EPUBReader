package com.jskaleel.epub.engine

/** Why a book couldn't be opened. The reader shows an error screen; it never crashes on a bad file. */
internal sealed interface OpenBookError {
    /** The file or URI doesn't exist (or is no longer accessible). */
    data object NotFound : OpenBookError

    /** The app lost permission to read the file. */
    data object AccessDenied : OpenBookError

    /** Not an EPUB (PDF support is phase 2). */
    data object UnsupportedFormat : OpenBookError

    /** The EPUB is malformed or unreadable. */
    data class Corrupted(val cause: String?) : OpenBookError
}
