package com.jskaleel.reader.ui.navigation

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.jskaleel.reader.data.model.Arguments
import com.jskaleel.reader.data.model.Source
import com.jskaleel.reader.ui.screens.ReaderScreenRoute
import com.jskaleel.reader.ui.screens.ReaderViewModel

/**
 * Created by Khaleel Jageer on 28/11/22.
 */

fun NavGraphBuilder.readerNavGraph(navHostController: NavHostController) {
    composable(route = ReaderScreen.Reader.LinkOne.link) { entry ->
        val viewModel: ReaderViewModel = hiltViewModel()
        rememberSaveable {
            val path = ReaderScreen.Reader.LinkOne.get(entry.arguments)
            viewModel.setUp(
                Arguments(
                    path = path,
                    source = Source.ASSET
                )
            )
            true
        }
        ReaderScreenRoute(viewModel = viewModel)
    }
}