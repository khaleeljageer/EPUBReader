package com.jskaleel.epub.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.jskaleel.epub.EpubBook
import com.jskaleel.epub.EpubImportError
import com.jskaleel.epub.EpubImportResult
import com.jskaleel.epub.EpubLibrary
import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.EpubSource
import com.jskaleel.epub.data.repository.LibraryRepository
import com.jskaleel.epub.model.Book
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import timber.log.Timber

@Singleton
internal class DefaultEpubLibrary @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: LibraryRepository,
    private val bookOpener: BookOpener,
    private val sourceResolver: BookSourceResolver,
) : EpubLibrary {
    override val books: Flow<List<EpubBook>> = repository.observeBooks().map { books -> books.map { it.toPublic() } }

    override suspend fun import(uri: Uri, title: String?): EpubImportResult {
        keepReadAccess(uri)
        return when (val result = bookOpener.open(EpubReaderConfig(EpubSource.FromUri(uri), title = title))) {
            is OpenBookResult.Success -> {
                val book = result.book.book
                result.book.close()
                EpubImportResult.Success(book.toPublic())
            }

            is OpenBookResult.Failure -> EpubImportResult.Failure(result.error.toPublic())
        }
    }

    override suspend fun delete(bookId: String) = repository.deleteBook(bookId)

    /** Persistable permission is only offered for document-picker URIs; other URIs are read while granted. */
    private fun keepReadAccess(uri: Uri) {
        if (uri.scheme != "content") return
        try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: SecurityException) {
            Timber.d(e, "No persistable permission for %s", uri)
        }
    }

    private fun Book.toPublic() = EpubBook(
        id = id,
        title = title,
        author = author,
        coverPath = coverPath,
        language = language,
        progression = progression,
        lastOpenedAt = openedAt,
        source = sourceResolver.parse(source),
    )

    private fun OpenBookError.toPublic(): EpubImportError = when (this) {
        OpenBookError.NotFound -> EpubImportError.NOT_FOUND
        OpenBookError.AccessDenied -> EpubImportError.ACCESS_DENIED
        OpenBookError.UnsupportedFormat -> EpubImportError.UNSUPPORTED_FORMAT
        is OpenBookError.Corrupted -> EpubImportError.CORRUPTED
    }
}
