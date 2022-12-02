package com.jskaleel.reader.ui.navigation

import android.os.Bundle

/**
 * Created by Khaleel Jageer on 28/11/22.
 */
sealed class ReaderScreen(val route: String) {
    object Reader : ReaderScreen("reader") {
        object LinkOne {
            private const val KEY_BOOK_PATH = "book_path"
            val link = "$route/{$KEY_BOOK_PATH}"

            fun create(path: String): String {
                return "$route/$path"
            }

            fun get(bundle: Bundle?): String {
                return bundle?.getString(KEY_BOOK_PATH).orEmpty()
            }
        }
    }
}