package com.jskaleel.reader.ui.navigation

/**
 * Created by Khaleel Jageer on 28/11/22.
 */
sealed class ReaderScreen(val route: String) {
    object Reader : ReaderScreen("reader")
}