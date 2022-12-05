package com.jskaleel.reader.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.view.WindowInsetsControllerCompat
import com.google.accompanist.systemuicontroller.SystemUiController
import com.google.accompanist.systemuicontroller.rememberSystemUiController

/**
 * Created by Khaleel Jageer on 28/11/22.
 */
@Composable
fun FullScreenReader(loading: Boolean) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        when (loading) {
            true -> {
                CircularProgressIndicator()
            }
            false -> {
                ReaderPage()
            }
        }
    }
}

@Composable
fun ReaderPage() {
    val uiController: SystemUiController = rememberSystemUiController()

    DisposableEffect(uiController) {
        uiController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_BARS_BY_TOUCH
        uiController.isStatusBarVisible = false
        onDispose { }
    }
}
