package com.jskaleel.epub

import android.net.Uri

/**
 * What a host app offers for listening without the reader screen: in Android Auto, and on other media browsers such
 * as a car's or a watch's. Optional. When the host binds an implementation with Hilt, the reader's media service
 * becomes browsable:
 *
 * ```
 * @Module @InstallIn(SingletonComponent::class)
 * abstract class AutoModule {
 *     @Binds abstract fun bindCatalog(impl: MyCatalog): EpubListeningCatalog
 * }
 * ```
 *
 * Without a binding, the reader behaves as it did before (a media notification only, and nothing to browse).
 *
 * The host also declares itself as a car media app in its own manifest
 * (`com.google.android.gms.car.application` → `<automotiveApp><uses name="media"/></automotiveApp>`).
 *
 * Every method runs on a background thread and must not open UI.
 */
public interface EpubListeningCatalog {
    /**
     * The children of [parentId]. Use [ROOT_ID] for the top level, which cars show as tabs (at most 4). Return only
     * books whose file is on the device right now.
     */
    public suspend fun children(parentId: String): List<ListenItem>

    /** Books that match [query], typed or spoken in the car. Empty when nothing matches. */
    public suspend fun search(query: String): List<ListenItem.Book>

    /**
     * The book with this [ListenItem.Book.bookId], or null when it is gone (removed, or its file was deleted). Used
     * to start a book chosen in the car and to resume the last one.
     */
    public suspend fun book(bookId: String): ListenItem.Book?

    /** Called when listening to [bookId] starts without the reader screen, for example to update "last opened". */
    public suspend fun onListeningStarted(bookId: String) {}

    /**
     * The short message a car shows for [problem], in the host app's language. The default is English. Keep it
     * short: drivers see it at a glance.
     */
    public fun describe(problem: ListenProblem): String = problem.englishText

    public companion object {
        /** The [children] parent id of the top level. */
        public const val ROOT_ID: String = "epub_root"
    }
}

/** An entry of the [EpubListeningCatalog]. */
public sealed interface ListenItem {
    public val id: String

    /** A list of books or of more folders, such as "Library" or one collection. */
    public data class Folder(
        override val id: String,
        val title: String,
        /** How a car lays out this folder's books. */
        val style: Style = Style.LIST,
    ) : ListenItem

    /**
     * A book that can be played. [config] says which file to open and under which id; its `bookId` must not be null
     * because it identifies the book in the car.
     */
    public data class Book(
        val config: EpubReaderConfig,
        val title: String,
        val author: String?,
        /**
         * The cover for car screens. A car can only read `content://` (or `android.resource://`) URIs. The reader
         * grants the car read access to it, so the provider needs `android:grantUriPermissions="true"`; it doesn't
         * need to be exported.
         */
        val artworkUri: Uri? = null,
    ) : ListenItem {
        init {
            requireNotNull(config.bookId) { "A ListenItem.Book needs EpubReaderConfig.bookId" }
        }

        val bookId: String get() = config.bookId!!
        override val id: String get() = bookId
    }

    /** A line of text that can't be played or opened, for an empty state ("Download books on your phone"). */
    public data class Message(override val id: String, val title: String, val subtitle: String? = null) : ListenItem

    public enum class Style { LIST, GRID }
}

/** Why listening without the reader screen couldn't start or stopped. */
public enum class ListenProblem(internal val englishText: String) {
    /** [EpubListeningCatalog.book] returned null: the book or its file is gone. */
    BOOK_NOT_FOUND("This book is no longer on your phone"),

    /** The file is there but couldn't be opened. */
    BOOK_NOT_OPENED("Couldn't open this book"),

    /** No text-to-speech voice is installed for the book's language. */
    NO_VOICE("No voice for this book's language. Set one up on your phone."),

    /** Anything else that stopped the voice. */
    FAILED("Couldn't read this book aloud"),
}
