@file:OptIn(UnstableApi::class)

package com.jskaleel.epub.engine.tts

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.ConnectionResult
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.jskaleel.epub.EpubListeningCatalog
import com.jskaleel.epub.ListenItem
import com.jskaleel.epub.ListenProblem
import com.jskaleel.epub.R
import com.jskaleel.epub.data.repository.LibraryRepository
import com.jskaleel.epub.data.settings.ListeningHistory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Optional
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * The media session's answers to cars and other media browsers: the host's [EpubListeningCatalog] as a browse tree,
 * "play this book" (by id or voice search), resuming the last book, and the "back 30 s" and "next chapter" buttons.
 * Without a catalogue it only handles the buttons, as the notification needs.
 */
internal class ListeningSessionCallback @Inject constructor(
    @ApplicationContext private val context: Context,
    catalog: Optional<EpubListeningCatalog>,
    private val starter: ListenStarter,
    private val readAloud: ReadAloud,
    private val library: LibraryRepository,
    private val history: ListeningHistory,
) : MediaLibrarySession.Callback {
    private val catalog: EpubListeningCatalog? = catalog.orElse(null)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Set by the service: puts the player of the book that just started into the session, before Media3 uses it. */
    var attachPlayer: () -> Unit = {}

    fun release() = scope.cancel()

    /**
     * The catalogue's cover for [bookId], granted to every connected car, for the now-playing screen. Null without a
     * catalogue, or when the book has no cover.
     */
    suspend fun artworkFor(session: MediaSession, bookId: String): android.net.Uri? {
        val uri = try {
            catalog?.book(bookId)?.artworkUri
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "No cover for %s", bookId)
            null
        } ?: return null
        session.connectedControllers.forEach { grantArtwork(it, uri) }
        return uri
    }

    /** The notification's and car's extra buttons; play/pause and previous/next sentence come from the player. */
    fun mediaButtons(): List<CommandButton> = listOf(
        CommandButton.Builder(CommandButton.ICON_SKIP_BACK_30)
            .setSessionCommand(BACK)
            .setDisplayName(context.getString(R.string.epub_listen_back))
            .setSlots(CommandButton.SLOT_BACK_SECONDARY, CommandButton.SLOT_OVERFLOW)
            .build(),
        CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD)
            .setSessionCommand(NEXT_CHAPTER)
            .setDisplayName(context.getString(R.string.epub_listen_next_chapter))
            .setSlots(CommandButton.SLOT_FORWARD_SECONDARY, CommandButton.SLOT_OVERFLOW)
            .build(),
    )

    override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): ConnectionResult =
        ConnectionResult.AcceptedResultBuilder(session, controller)
            .setAvailableSessionCommands(
                ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon().add(BACK).add(NEXT_CHAPTER).build(),
            )
            .build()

    override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        customCommand: SessionCommand,
        args: Bundle,
    ): ListenableFuture<SessionResult> {
        when (customCommand.customAction) {
            BACK.customAction -> readAloud.back(BACK_SENTENCES)
            NEXT_CHAPTER.customAction -> readAloud.nextChapter()
            else -> return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
        }
        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
    }

    // ---- Browsing ----

    override fun onGetLibraryRoot(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<MediaItem>> {
        if (catalog == null || !canBrowse(browser)) {
            return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_NOT_SUPPORTED))
        }
        val root = MediaItem.Builder()
            .setMediaId(EpubListeningCatalog.ROOT_ID)
            .setMediaMetadata(
                MediaMetadata.Builder().setIsBrowsable(true).setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED).build(),
            )
            .build()
        val extras = Bundle().apply {
            putBoolean(SEARCH_SUPPORTED, true)
            putInt(
                MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            )
            putInt(
                MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            )
        }
        return Futures.immediateFuture(LibraryResult.ofItem(root, LibraryParams.Builder().setExtras(extras).build()))
    }

    override fun onGetChildren(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = browse(browser) { catalog ->
        val items = catalog.children(parentId).page(page, pageSize).map { it.toMediaItem(browser) }
        LibraryResult.ofItemList(items, params)
    }

    override fun onGetItem(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        mediaId: String,
    ): ListenableFuture<LibraryResult<MediaItem>> = browse(browser) { catalog ->
        catalog.book(mediaId)?.let { LibraryResult.ofItem(it.toMediaItem(browser), null) }
            ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
    }

    override fun onSearch(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<Void>> = browse(browser) { catalog ->
        session.notifySearchResultChanged(browser, query, catalog.search(query).size, params)
        LibraryResult.ofVoid()
    }

    override fun onGetSearchResult(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = browse(browser) { catalog ->
        LibraryResult.ofItemList(catalog.search(query).page(page, pageSize).map { it.toMediaItem(browser) }, params)
    }

    // ---- Playing ----

    override fun onAddMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: MutableList<MediaItem>,
    ): ListenableFuture<MutableList<MediaItem>> = // One book at a time: there is no queue to add to.
        Futures.immediateFailedFuture(UnsupportedOperationException())

    override fun onSetMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: MutableList<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<MediaItemsWithStartPosition> = future {
        val catalog = catalog ?: throw UnsupportedOperationException("No EpubListeningCatalog")
        val requested = mediaItems.getOrNull(startIndex.coerceAtLeast(0)) ?: mediaItems.firstOrNull()
        val query = requested?.requestMetadata?.searchQuery?.takeIf { it.isNotBlank() }
        val book = when {
            !requested?.mediaId.isNullOrEmpty() -> catalog.book(requested.mediaId)
            query != null -> catalog.search(query).firstOrNull()
            else -> history.lastBookId()?.let { catalog.book(it) }
        }
        play(mediaSession, controller, catalog, book)
    }

    override fun onPlaybackResumption(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        isForPlayback: Boolean,
    ): ListenableFuture<MediaItemsWithStartPosition> = future {
        val catalog = catalog ?: throw UnsupportedOperationException("No EpubListeningCatalog")
        val book = history.lastBookId()?.let { catalog.book(it) }
            ?: throw UnsupportedOperationException("Nothing to resume")
        if (isForPlayback) {
            play(mediaSession, controller, catalog, book)
        } else {
            // Only describing the last book (e.g. for the system's resumption card): don't start the voice.
            MediaItemsWithStartPosition(listOf(book.toMediaItem(controller)), 0, C.TIME_UNSET)
        }
    }

    private suspend fun play(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        catalog: EpubListeningCatalog,
        book: ListenItem.Book?,
    ): MediaItemsWithStartPosition {
        val problem = if (book == null) ListenProblem.BOOK_NOT_FOUND else starter.start(book.config)
        if (problem != null) {
            session.sendError(SessionError(problem.errorCode(), catalog.describe(problem)))
            throw IllegalStateException("Couldn't start listening: $problem")
        }
        checkNotNull(book)
        attachPlayer()
        catalog.onListeningStarted(book.bookId)
        return MediaItemsWithStartPosition(listOf(book.toMediaItem(controller)), 0, C.TIME_UNSET)
    }

    private fun ListenProblem.errorCode(): Int = when (this) {
        ListenProblem.BOOK_NOT_FOUND -> SessionError.ERROR_BAD_VALUE
        ListenProblem.BOOK_NOT_OPENED -> SessionError.ERROR_IO
        ListenProblem.NO_VOICE -> SessionError.ERROR_NOT_SUPPORTED
        ListenProblem.FAILED -> SessionError.ERROR_UNKNOWN
    }

    // ---- Media items ----

    private suspend fun ListenItem.toMediaItem(controller: MediaSession.ControllerInfo): MediaItem = when (this) {
        is ListenItem.Folder -> folderItem(this)

        is ListenItem.Message -> messageItem(this)

        is ListenItem.Book -> {
            artworkUri?.let { grantArtwork(controller, it) }
            bookItem(this, library.getBook(bookId)?.progression)
        }
    }

    /** Cars read the cover in their own process; a `content://` URI needs a read grant for them. */
    private fun grantArtwork(controller: MediaSession.ControllerInfo, uri: android.net.Uri) {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT || controller.packageName == context.packageName) return
        try {
            context.grantUriPermission(controller.packageName, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: SecurityException) {
            Timber.w(e, "Couldn't grant the cover to %s", controller.packageName)
        }
    }

    private fun canBrowse(browser: MediaSession.ControllerInfo): Boolean =
        browser.packageName == context.packageName || browser.isTrusted || browser.packageName in CAR_PACKAGES

    private fun <T : Any> browse(
        browser: MediaSession.ControllerInfo,
        block: suspend (EpubListeningCatalog) -> LibraryResult<T>,
    ): ListenableFuture<LibraryResult<T>> {
        val catalog = catalog
        if (catalog == null || !canBrowse(browser)) {
            return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_NOT_SUPPORTED))
        }
        return future {
            try {
                block(catalog)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Browsing failed")
                LibraryResult.ofError(SessionError.ERROR_UNKNOWN)
            }
        }
    }

    private fun <T> future(block: suspend () -> T): ListenableFuture<T> {
        val result = SettableFuture.create<T>()
        scope.launch {
            try {
                result.set(block())
            } catch (e: CancellationException) {
                result.cancel(false)
                throw e
            } catch (e: Exception) {
                result.setException(e)
            }
        }
        return result
    }

    companion object {
        val BACK = SessionCommand("com.jskaleel.epub.BACK", Bundle.EMPTY)
        val NEXT_CHAPTER = SessionCommand("com.jskaleel.epub.NEXT_CHAPTER", Bundle.EMPTY)

        /** "Back 30 s": about five sentences at normal speed. */
        const val BACK_SENTENCES = 5

        /** The legacy browser-root hint that the car may show a search button. */
        private const val SEARCH_SUPPORTED = "android.media.browse.SEARCH_SUPPORTED"

        /** Android Auto and the Assistant (voice search), which aren't system apps on most phones. */
        private val CAR_PACKAGES = setOf(
            "com.google.android.projection.gearhead",
            "com.google.android.carassistant",
            "com.google.android.googlequicksearchbox",
        )
    }
}

/** One page of a list, as media browsers ask for it. */
internal fun <T> List<T>.page(page: Int, pageSize: Int): List<T> {
    if (page < 0 || pageSize <= 0) return emptyList()
    val from = page.toLong() * pageSize
    if (from >= size) return emptyList()
    return subList(from.toInt(), minOf(size.toLong(), from + pageSize).toInt())
}

/** Book progress as a car shows it: not started, partly played with a percentage, or finished. */
internal fun completionExtras(progression: Double?): Bundle = Bundle().apply {
    val p = progression ?: 0.0
    when {
        p >= FINISHED -> putInt(
            MediaConstants.EXTRAS_KEY_COMPLETION_STATUS,
            MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_FULLY_PLAYED,
        )

        p > 0.0 -> {
            putInt(
                MediaConstants.EXTRAS_KEY_COMPLETION_STATUS,
                MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_PARTIALLY_PLAYED,
            )
            putDouble(MediaConstants.EXTRAS_KEY_COMPLETION_PERCENTAGE, p.coerceIn(0.0, 1.0))
        }

        else -> putInt(
            MediaConstants.EXTRAS_KEY_COMPLETION_STATUS,
            MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_NOT_PLAYED,
        )
    }
}

/** Past this, a book counts as finished (the last sentence rarely reports exactly 1.0). */
private const val FINISHED = 0.99

internal fun folderItem(folder: ListenItem.Folder): MediaItem {
    val style = when (folder.style) {
        ListenItem.Style.LIST -> MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
        ListenItem.Style.GRID -> MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
    }
    val extras = Bundle().apply {
        putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, style)
        putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, style)
    }
    return MediaItem.Builder()
        .setMediaId(folder.id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(folder.title)
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_AUDIO_BOOKS)
                .setExtras(extras)
                .build(),
        )
        .build()
}

internal fun messageItem(message: ListenItem.Message): MediaItem = MediaItem.Builder()
    .setMediaId(message.id)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(message.title)
            .setSubtitle(message.subtitle)
            .setIsBrowsable(false)
            .setIsPlayable(false)
            .build(),
    )
    .build()

internal fun bookItem(book: ListenItem.Book, progression: Double?): MediaItem = MediaItem.Builder()
    .setMediaId(book.bookId)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(book.title)
            .setArtist(book.author)
            .setSubtitle(book.author)
            .setArtworkUri(book.artworkUri)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_AUDIO_BOOK)
            .setExtras(completionExtras(progression))
            .build(),
    )
    .build()
