package com.jskaleel.epub

import android.net.Uri
import kotlinx.coroutines.flow.Flow

/**
 * The books the reader knows about, for a host app's library screen.
 *
 * Inject it with Hilt (`@Inject lateinit var library: EpubLibrary`), or get it with [EpubReader.library].
 */
public interface EpubLibrary {
    /** Every opened or imported book, most recently opened first. */
    public val books: Flow<List<EpubBook>>

    /**
     * Imports an EPUB picked with the system document picker (`ACTION_OPEN_DOCUMENT`) or received from another app.
     * Keeps read access to the file across restarts when the system allows it, reads the title, author, language
     * and cover, and returns the book. Importing the same book twice returns the existing one.
     *
     * @param title the title to use when the EPUB has none, such as the name of the picked file. See
     *   [EpubReaderConfig.title].
     */
    public suspend fun import(uri: Uri, title: String? = null): EpubImportResult

    /** Removes a book and all its bookmarks, highlights and notes. The file itself is left alone. */
    public suspend fun delete(bookId: String)
}

/** A book in the [EpubLibrary]. Open it with [EpubReader.open] and [toConfig]. */
public data class EpubBook(
    val id: String,
    val title: String,
    val author: String?,
    /** Path of the cover image saved by the reader, or null when the book has none. */
    val coverPath: String?,
    /** BCP-47 language tag, e.g. "ta". */
    val language: String?,
    /** 0.0–1.0 through the book. */
    val progression: Double,
    /** When the book was last opened (epoch millis), or null if it never was. */
    val lastOpenedAt: Long?,
    val source: EpubSource,
) {
    /** The configuration that reopens this book where the reader left it. */
    public fun toConfig(): EpubReaderConfig = EpubReaderConfig(source = source, bookId = id)
}

/** Why an import failed. */
public enum class EpubImportError {
    /** The file couldn't be found or read. */
    NOT_FOUND,

    /** The app may no longer read the file. */
    ACCESS_DENIED,

    /** The file isn't an EPUB. */
    UNSUPPORTED_FORMAT,

    /** The EPUB is damaged. */
    CORRUPTED,
}

public sealed interface EpubImportResult {
    public data class Success(val book: EpubBook) : EpubImportResult

    public data class Failure(val error: EpubImportError) : EpubImportResult
}
