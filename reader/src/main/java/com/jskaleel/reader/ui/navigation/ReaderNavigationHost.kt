package com.jskaleel.reader.ui.navigation

import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.jskaleel.reader.data.model.Arguments
import com.jskaleel.reader.data.model.Source
import com.jskaleel.reader.ui.screens.ReaderScreenRoute
import com.jskaleel.reader.ui.screens.ReaderViewModel
import com.jskaleel.reader.utils.TriggerOnce

/**
 * Created by Khaleel Jageer on 28/11/22.
 */

fun NavGraphBuilder.readerNavGraph(navHostController: NavHostController) {
    composable(route = ReaderScreen.Reader.route) {
        val viewModel: ReaderViewModel = hiltViewModel()
        TriggerOnce {
            viewModel.setUp(
                Arguments(
                    path = "cpim_party_program.epub",
                    source = Source.ASSET
                )
            )
        }
        ReaderScreenRoute(viewModel = viewModel)
    }
}