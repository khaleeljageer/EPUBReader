package com.jskaleel.epub.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.jskaleel.epub.feature.reader.ReaderRoute
import kotlinx.serialization.Serializable

@Serializable
internal data object ReaderDestination

/**
 * Screens inside the reader activity. Contents and Search are layers inside the Reader; Listen is added in its
 * phases; until then their buttons do nothing.
 */
@Composable
internal fun ReaderNavHost(onClose: () -> Unit) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = ReaderDestination) {
        composable<ReaderDestination> {
            ReaderRoute(
                onClose = onClose,
                onListen = {},
                onSpeakFrom = {},
            )
        }
    }
}
