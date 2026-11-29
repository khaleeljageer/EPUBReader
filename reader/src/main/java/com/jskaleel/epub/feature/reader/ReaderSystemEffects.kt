package com.jskaleel.epub.feature.reader

import android.content.Context
import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay

/**
 * Window-level effects of the Reader: system-bar icon contrast follows the reading theme, the system bars hide
 * with the reader bars (immersive; swipe from an edge to peek), and the screen stays on for
 * [keepScreenOnMinutes] after the last interaction ([interactionKey] changes on every page turn or tap).
 */
@Composable
internal fun ReaderSystemEffects(
    isDarkTheme: Boolean,
    barsVisible: Boolean,
    keepScreenOnMinutes: Int,
    interactionKey: Any?,
) {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }

    LaunchedEffect(controller, isDarkTheme) {
        controller.isAppearanceLightStatusBars = !isDarkTheme
        controller.isAppearanceLightNavigationBars = !isDarkTheme
        // Let the page colour show behind 3-button navigation instead of a white/black scrim.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
    }

    LaunchedEffect(controller, barsVisible) {
        if (barsVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(controller) {
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }

    LaunchedEffect(view, interactionKey, keepScreenOnMinutes) {
        view.keepScreenOn = true
        delay(keepScreenOnMinutes * MILLIS_PER_MINUTE)
        view.keepScreenOn = false
    }
    DisposableEffect(view) {
        onDispose { view.keepScreenOn = false }
    }
}

private const val MILLIS_PER_MINUTE = 60_000L

/** True while TalkBack (touch exploration) is on; the reader then keeps its bars visible (CLAUDE.md §8). */
@Composable
internal fun rememberTouchExplorationEnabled(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager }
    var enabled by remember { mutableStateOf(manager.isTouchExplorationEnabled) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager.addTouchExplorationStateChangeListener(listener)
        onDispose { manager.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}

/** Implemented by the reader activity so the Reader can turn pages with the volume keys. */
internal interface PageKeyHost {
    /** Returns true when the key turned a page. Null when volume-key paging is off. */
    var pageKeyHandler: ((forward: Boolean) -> Boolean)?
}
