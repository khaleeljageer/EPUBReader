/*
 * The center-tap-to-toggle-chrome + edge-tap-to-turn-page behavior. Reads taps WITHOUT
 * consuming them.
 *
 * WHY NON-CONSUMING: EpubNavigatorFragment's WebView handles its own touch dispatch natively
 * (internal link clicks route through it, and Phase 6's text selection will too). A Compose
 * overlay that *consumes* touches to recognize a tap would very likely prevent those events
 * from ever reaching the WebView underneath — meaning tapping a footnote link would silently
 * do nothing. Instead, this overlay reads pointer events at PointerEventPass.Final (Compose's
 * "observe after everything else has had a chance to handle it" pass) and never calls
 * `.consume()`, so it never competes with the WebView for a touch sequence — it purely
 * classifies gestures the WebView already saw.
 *
 * CAVEAT: whether Compose's AndroidView interop genuinely lets an overlapping sibling observe
 * touches this way without contention is the one piece of this file not verified against a
 * live build/device in this environment. If on-device testing shows link taps stop working, or
 * that this overlay's callbacks fire inconsistently, this file is the first place to look — the
 * fallback is to have EpubNavigatorFragment.Listener (or a Readium input-listener API, if
 * 3.1.2 exposes one) report taps instead of a Compose-side overlay.
 *
 * A "tap" here means: pointer down, then up, with total movement under touchSlop and total
 * duration under the system's long-press timeout — deliberately excluding long-presses so this
 * never fires during Phase 6's text-selection gesture.
 */
package com.jskaleel.reader.presentation.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize

private const val LEFT_ZONE_FRACTION = 0.3f
private const val RIGHT_ZONE_FRACTION = 0.7f

fun Modifier.tapZones(
    onLeftTap: () -> Unit,
    onCenterTap: () -> Unit,
    onRightTap: () -> Unit,
): Modifier = this
    .fillMaxSize()
    .pointerInput(onLeftTap, onCenterTap, onRightTap) {
        detectPassiveTapZones(
            onLeftTap = onLeftTap,
            onCenterTap = onCenterTap,
            onRightTap = onRightTap,
        )
    }

private suspend fun PointerInputScope.detectPassiveTapZones(
    onLeftTap: () -> Unit,
    onCenterTap: () -> Unit,
    onRightTap: () -> Unit,
) {
    val longPressTimeoutMillis = viewConfiguration.longPressTimeoutMillis
    val touchSlop = viewConfiguration.touchSlop

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
        val downPosition = down.position
        val downTimeMillis = down.uptimeMillis
        val pointerId = down.id

        while (true) {
            val event = awaitPointerEvent(pass = PointerEventPass.Final)
            val change = event.changes.firstOrNull { it.id == pointerId } ?: return@awaitEachGesture

            if (change.changedToUpIgnoreConsumed()) {
                val elapsed = change.uptimeMillis - downTimeMillis
                val movement = (change.position - downPosition).getDistance()
                if (elapsed < longPressTimeoutMillis && movement < touchSlop) {
                    dispatchZone(change.position.x, size, onLeftTap, onCenterTap, onRightTap)
                }
                return@awaitEachGesture
            }

            if (!change.pressed) {
                return@awaitEachGesture
            }
        }
    }
}

private fun dispatchZone(
    x: Float,
    size: IntSize,
    onLeftTap: () -> Unit,
    onCenterTap: () -> Unit,
    onRightTap: () -> Unit,
) {
    if (size.width <= 0) return
    val fraction = x / size.width
    when {
        fraction <= LEFT_ZONE_FRACTION -> onLeftTap()
        fraction >= RIGHT_ZONE_FRACTION -> onRightTap()
        else -> onCenterTap()
    }
}
