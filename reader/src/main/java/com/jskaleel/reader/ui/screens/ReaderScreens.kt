package com.jskaleel.reader.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * Created by Khaleel Jageer on 28/11/22.
 */
@Composable
fun ReaderScreens(loading: Boolean) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        when (loading) {
            true -> {
                CircularProgressIndicator()
            }
            false -> {

            }
        }
    }
}