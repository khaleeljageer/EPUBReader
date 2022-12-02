package com.jskaleel.epubreader.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import com.jskaleel.epubreader.ui.screens.bookself.BookSelfScreenRoute
import com.jskaleel.epubreader.ui.screens.bookself.BookSelfViewModel
import com.jskaleel.reader.ui.navigation.ReaderScreen
import com.jskaleel.reader.ui.navigation.readerNavGraph

/**
 * Created by Khaleel Jageer on 28/11/22.
 */
@Composable
fun NavigationHost(navHostController: NavHostController) {
    NavHost(navController = navHostController, startDestination = Route.BOOK_SELF.name) {
        navigation(startDestination = Screen.BookSelf.route, route = Route.BOOK_SELF.name) {
            composable(route = Screen.BookSelf.route) {
                val viewModel: BookSelfViewModel = hiltViewModel()
                BookSelfScreenRoute(
                    openBook = { path ->
//                        val bookUri = URLEncoder.encode(path, StandardCharsets.UTF_8.toString())
                        navHostController.navigate(
                            route = ReaderScreen.Reader.LinkOne.create(
                                path
                            )
                        )
                    },
                    viewModel = viewModel
                )
            }

            readerNavGraph(navHostController = navHostController)
        }
    }
}
