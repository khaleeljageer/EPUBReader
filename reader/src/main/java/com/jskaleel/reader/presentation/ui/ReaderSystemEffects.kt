/*
 * Two small, independent side-effects, both driven purely off ReaderState — neither owns any
 * state itself, so they stay trivially testable/removable and never fight the ViewModel for
 * being the source of truth.
 */
package com.jskaleel.reader.presentation.ui

import android.app.Activity
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Hides/shows the system status + navigation bars in lockstep with [chromeVisible], with
 * BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPES so a user can still swipe from the screen edge to peek
 * the system bars without that swipe also being interpreted as a page-turn gesture.
 */
@Composable
fun ImmersiveSystemBarsEffect(chromeVisible: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return

    LaunchedEffect(chromeVisible) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPES
        if (chromeVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

/**
 * Applies [brightness] (0f..1f, or ReaderState.BRIGHTNESS_FOLLOW_SYSTEM to clear the override)
 * to the window directly, independent of the device's system-wide brightness setting.
 */
@Composable
fun BrightnessOverrideEffect(brightness: Float) {
    val view = LocalView.current
    if (view.isInEditMode) return

    LaunchedEffect(brightness) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val layoutParams = window.attributes
        layoutParams.screenBrightness = if (brightness < 0f) {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        } else {
            brightness.coerceIn(0f, 1f)
        }
        window.attributes = layoutParams
    }
}
