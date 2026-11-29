package com.jskaleel.epub

import android.content.Context
import android.content.Intent
import com.jskaleel.epub.ui.EpubReaderActivity

/**
 * Entry point of the ebook reader library.
 *
 * ```
 * EpubReader.open(context, EpubReaderConfig(EpubSource.FromUri(uri)))
 * ```
 *
 * Requirements for the host app: it must use Hilt (`@HiltAndroidApp` on its `Application`). The library
 * brings its own Hilt modules, database and settings; nothing else needs to be set up.
 */
public object EpubReader {
    /** Builds the intent that opens the reader, for use with `startActivity` or an activity result launcher. */
    public fun createIntent(context: Context, config: EpubReaderConfig): Intent =
        EpubReaderActivity.createIntent(context, config)

    /** Opens the reader on top of the current screen. */
    public fun open(context: Context, config: EpubReaderConfig) {
        val intent = createIntent(context, config)
        if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
