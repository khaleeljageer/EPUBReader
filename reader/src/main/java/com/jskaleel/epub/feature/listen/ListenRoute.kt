package com.jskaleel.epub.feature.listen

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jskaleel.epub.model.BookLocation

/**
 * Listen as a full-screen layer over the Reader. Starts reading at [startFrom] (a selection) or at the current
 * page; asks once for the notification permission so the playback notification can show (Android 13+).
 */
@Composable
internal fun ListenRoute(startFrom: BookLocation?, onClose: () -> Unit, viewModel: ListenViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(startFrom) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.start(startFrom)
    }
    ListenScreen(
        state = state,
        actions = ListenActions(
            onBack = onClose,
            onTogglePlay = viewModel::togglePlay,
            onPrevious = viewModel::previous,
            onNext = viewModel::next,
            onSentence = { viewModel.jumpTo(it.location) },
            onToggleHighlight = viewModel::toggleHighlight,
            onSpeed = viewModel::setSpeed,
            onPitch = viewModel::setPitch,
            onVoice = viewModel::selectVoice,
            onReset = viewModel::reset,
        ),
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
    )
}
