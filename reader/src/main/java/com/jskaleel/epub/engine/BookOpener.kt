package com.jskaleel.epub.engine

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.data.repository.LibraryRepository
import com.jskaleel.epub.model.BookMetadata
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.cover
import org.readium.r2.shared.util.Try
import org.readium.r2.shared.util.asset.Asset
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.data.ReadError
import org.readium.r2.streamer.PublicationOpener
import timber.log.Timber

internal sealed interface OpenBookResult {
    data class Success(val book: OpenedBook) : OpenBookResult

    data class Failure(val error: OpenBookError) : OpenBookResult
}

/** Opens an EPUB with Readium, records it in the library and saves its cover. */
@Singleton
internal class BookOpener @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sourceResolver: BookSourceResolver,
    private val assetRetriever: AssetRetriever,
    private val publicationOpener: PublicationOpener,
    private val library: LibraryRepository,
) {
    suspend fun open(config: EpubReaderConfig): OpenBookResult = withContext(Dispatchers.IO) {
        val started = SystemClock.elapsedRealtime()
        val source = sourceResolver.resolve(config.source).getOrElse { error ->
            Timber.w(error, "Couldn't resolve %s", config.source)
            return@withContext OpenBookResult.Failure(error.toOpenBookError())
        }
        val asset = when (val retrieved = retrieve(source)) {
            is Try.Success -> retrieved.value
            is Try.Failure -> return@withContext OpenBookResult.Failure(retrieved.value)
        }
        val publication = when (val opened = publicationOpener.open(asset, allowUserInteraction = false)) {
            is Try.Success -> opened.value

            is Try.Failure -> {
                asset.close()
                Timber.w("Couldn't open publication: %s", opened.value.message)
                return@withContext OpenBookResult.Failure(opened.value.toOpenBookError())
            }
        }
        if (!publication.conformsTo(Publication.Profile.EPUB)) {
            publication.close()
            return@withContext OpenBookResult.Failure(OpenBookError.UnsupportedFormat)
        }

        val sourceText = sourceResolver.describe(config.source)
        val bookId = config.bookId ?: stableId(publication.metadata.identifier ?: sourceText)
        val metadata = BookMetadata(
            id = bookId,
            title = publication.metadata.title?.takeIf { it.isNotBlank() }
                ?: config.title?.takeIf { it.isNotBlank() }
                ?: library.getBook(bookId)?.title
                ?: fileTitle(sourceText),
            author = publication.metadata.authors.joinToString { it.name }.takeIf { it.isNotBlank() },
            source = sourceText,
            coverPath = saveCover(bookId, publication),
            language = LanguageDetector.detect(
                declared = publication.metadata.languages.firstOrNull(),
                samples = listOfNotNull(publication.metadata.title) +
                    publication.metadata.authors.map { it.name } +
                    publication.tableOfContents.flattenTitles(),
            ),
        )
        val book = library.onBookOpened(metadata)
        Timber.i("Opened \"%s\" in %d ms", book.title, SystemClock.elapsedRealtime() - started)
        OpenBookResult.Success(OpenedBook(book, publication))
    }

    private suspend fun retrieve(source: ResolvedSource): Try<Asset, OpenBookError> = when (source) {
        is ResolvedSource.LocalFile -> assetRetriever.retrieve(source.file)
            .mapFailure { it.toOpenBookError() }

        is ResolvedSource.Url -> assetRetriever.retrieve(source.url)
            .mapFailure { it.toOpenBookError() }
    }

    private suspend fun saveCover(bookId: String, publication: Publication): String? {
        val file = File(context.filesDir, "epub_reader/covers/$bookId.png")
        if (file.isFile) return file.path
        val bitmap = publication.cover() ?: return null
        return try {
            file.parentFile?.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, COVER_QUALITY, it) }
            file.path
        } catch (e: IOException) {
            Timber.w(e, "Couldn't save cover")
            null
        }
    }

    companion object {
        private const val COVER_QUALITY = 100
        private const val ID_LENGTH = 24

        /**
         * The last resort for a book with no title: its file name without the `.epub` extension. Host apps that
         * store books under generated names should pass [EpubReaderConfig.title] instead.
         */
        fun fileTitle(source: String): String {
            val name = source.substringAfterLast('/')
            return if (name.endsWith(EPUB_EXTENSION, ignoreCase = true) && name.length > EPUB_EXTENSION.length) {
                name.dropLast(EPUB_EXTENSION.length)
            } else {
                name
            }
        }

        private const val EPUB_EXTENSION = ".epub"

        /** A short stable id from the book identifier (or its source when the EPUB has none). */
        fun stableId(seed: String): String = MessageDigest.getInstance("SHA-256")
            .digest(seed.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(ID_LENGTH)
    }
}

private fun List<org.readium.r2.shared.publication.Link>.flattenTitles(): List<String> =
    flatMap { listOfNotNull(it.title) + it.children.flattenTitles() }

private fun Throwable.toOpenBookError(): OpenBookError = when (this) {
    is FileNotFoundException -> OpenBookError.NotFound
    is SecurityException -> OpenBookError.AccessDenied
    is IllegalArgumentException -> OpenBookError.UnsupportedFormat
    else -> OpenBookError.Corrupted(message)
}

private fun AssetRetriever.RetrieveError.toOpenBookError(): OpenBookError = when (this) {
    is AssetRetriever.RetrieveError.FormatNotSupported -> OpenBookError.UnsupportedFormat
    is AssetRetriever.RetrieveError.Reading -> cause.toOpenBookError()
}

private fun AssetRetriever.RetrieveUrlError.toOpenBookError(): OpenBookError = when (this) {
    is AssetRetriever.RetrieveUrlError.FormatNotSupported -> OpenBookError.UnsupportedFormat
    is AssetRetriever.RetrieveUrlError.Reading -> cause.toOpenBookError()
    is AssetRetriever.RetrieveUrlError.SchemeNotSupported -> OpenBookError.UnsupportedFormat
}

private fun PublicationOpener.OpenError.toOpenBookError(): OpenBookError = when (this) {
    is PublicationOpener.OpenError.FormatNotSupported -> OpenBookError.UnsupportedFormat
    is PublicationOpener.OpenError.Reading -> cause.toOpenBookError()
}

private fun ReadError.toOpenBookError(): OpenBookError = when (this) {
    is ReadError.Access -> OpenBookError.AccessDenied
    is ReadError.Decoding -> OpenBookError.Corrupted(message)
    else -> OpenBookError.Corrupted(message)
}
