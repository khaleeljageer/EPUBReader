/*
 * The வாசி (read-aloud) surface the ViewModel is allowed to see. Like NavigatorController, it
 * touches only the Readium *shared* Locator type (to report which passage is currently being
 * spoken, so the visible page can follow along) and nothing from the media/TTS packages.
 *
 * The concrete implementation (data/navigator/AndroidTtsController) wraps Readium's
 * TtsNavigator, which is a *separate* navigator from the EpubNavigatorFragment — it reads the
 * publication independently and reports its position; the ViewModel bridges the two by calling
 * NavigatorController.go(speakingLocator) so the page keeps up with the voice.
 */
package com.jskaleel.reader.domain.navigator

import kotlinx.coroutines.flow.StateFlow
import org.readium.r2.shared.publication.Locator

interface TtsController {

    val isPlaying: StateFlow<Boolean>

    /** The passage currently being spoken, for page-follow + optional highlight. Null when idle. */
    val speakingLocator: StateFlow<Locator?>

    /** Begins reading, optionally from a specific locator (else from the current position). */
    suspend fun start(fromLocator: Locator?)

    fun play()

    fun pause()

    fun stop()

    /** Speech rate multiplier; 1.0 is normal. Clamped by the implementation to a sane range. */
    fun setRate(rate: Float)

    /** Frees the underlying TTS engine + navigator. Safe to call more than once. */
    fun release()
}
