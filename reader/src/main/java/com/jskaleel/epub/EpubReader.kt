package com.jskaleel.epub

import android.content.Context
import android.content.Intent
import com.jskaleel.epub.engine.LibraryEntryPoint
import com.jskaleel.epub.engine.navigator.WebViewWarmUp
import com.jskaleel.epub.ui.EpubReaderActivity
import dagger.hilt.android.EntryPointAccessors

/**
 * Entry point of the ebook reader library.
 *
 * ```
 * EpubReader.open(context, EpubReaderConfig(EpubSource.FromUri(uri)))
 * // or, for a library screen:
 * library.books.collect { books -> … }                 // EpubLibrary, injected with Hilt
 * EpubReader.open(context, book.toConfig())            // reopens where the reader left off
 * ```
 *
 * Requirements for the host app: it must use Hilt (`@HiltAndroidApp` on its `Application`). The library
 * brings its own Hilt modules, database and settings; nothing else needs to be set up.
 */
public object EpubReader {
    /** Builds the intent that opens the reader, for use with `startActivity` or an activity result launcher. */
    public fun createIntent(context: Context, config: EpubReaderConfig): Intent =
        EpubReaderActivity.createIntent(context, config)

    /** The book list and import, for host apps that don't inject [EpubLibrary] with Hilt. */
    public fun library(context: Context): EpubLibrary =
        EntryPointAccessors.fromApplication(context.applicationContext, LibraryEntryPoint::class.java).epubLibrary()

    /**
     * Optional: prepares the reader so the first book opens faster (about 350 ms on a low-end phone). Call it from
     * the screen that opens books, for example in `onCreate`; it waits until the main thread is idle and runs once
     * per process. Must be called on the main thread.
     */
    public fun prewarm(context: Context) {
        WebViewWarmUp.request(context)
    }

    /** Opens the reader on top of the current screen. */
    public fun open(context: Context, config: EpubReaderConfig) {
        val intent = createIntent(context, config)
        if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
