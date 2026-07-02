/*
 * Standard ActivityResultContract front door:
 *
 *   val launcher = registerForActivityResult(EpubReaderContract()) { result -> ... }
 *   launcher.launch(EpubReaderInput(bookId, uri, config))
 *
 * The three extras this writes (EXTRA_BOOK_ID, EXTRA_URI, EXTRA_CONFIG) are also the keys
 * ReaderViewModel reads out of its injected SavedStateHandle — see that file's header comment
 * for why that's safe to rely on without any extra plumbing.
 */
package com.jskaleel.reader.api

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract

class EpubReaderContract : ActivityResultContract<EpubReaderInput, EpubReaderResult>() {

    override fun createIntent(context: Context, input: EpubReaderInput): Intent =
        Intent(context, EpubReaderActivity::class.java).apply {
            putExtra(EXTRA_BOOK_ID, input.bookId)
            putExtra(EXTRA_URI, input.uri)
            putExtra(EXTRA_CONFIG, input.config)
        }

    override fun parseResult(resultCode: Int, intent: Intent?): EpubReaderResult {
        val bookId = intent?.getStringExtra(EXTRA_BOOK_ID)
        if (resultCode != Activity.RESULT_OK || intent == null || bookId == null) {
            return EpubReaderResult.Cancelled
        }
        return EpubReaderResult.Closed(
            bookId = bookId,
            lastLocatorJson = intent.getStringExtra(EXTRA_RESULT_LOCATOR_JSON),
        )
    }

    companion object {
        const val EXTRA_BOOK_ID = "com.jskaleel.reader.EXTRA_BOOK_ID"
        const val EXTRA_URI = "com.jskaleel.reader.EXTRA_URI"
        const val EXTRA_CONFIG = "com.jskaleel.reader.EXTRA_CONFIG"
        const val EXTRA_RESULT_LOCATOR_JSON = "com.jskaleel.reader.EXTRA_RESULT_LOCATOR_JSON"
    }
}
