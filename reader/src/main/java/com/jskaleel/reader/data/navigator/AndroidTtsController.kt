/*
 * Wraps Readium's Android TTS navigator behind the domain TtsController.
 *
 * ============================ READ BEFORE TRUSTING ============================
 * This is the single least-verified file in the module. Readium's TTS navigator
 * (readium-navigator-media-tts) has a broad, generic API — TtsNavigator is parameterized over
 * settings/preferences/error types and its factory/observable shape shifted noticeably across
 * 3.0 → 3.1. None of the calls below could be run against a live Gradle build in this
 * environment. The structure is faithful to the 3.1.x TTS navigator as documented, but treat
 * EVERY Readium symbol here as "verify on-device first":
 *
 *   - AndroidTtsNavigatorFactory(application, publication)  -> nullable factory
 *   - factory.createNavigator()                             -> Try<TtsNavigator, *>
 *   - navigator.playback: StateFlow<Playback> with an isPlaying/state field
 *   - navigator.location: StateFlow<*> exposing the spoken utterance's Locator
 *   - navigator.play() / pause() / stop() / close()
 *   - navigator.submitPreferences(TtsPreferences(speed = ...))
 *
 * If read-aloud doesn't compile, this file + its factory are where to look; the rest of the
 * module does not depend on these symbols (it only depends on the TtsController interface).
 * ==============================================================================
 */
package com.jskaleel.reader.data.navigator

import android.app.Application
import com.jskaleel.reader.domain.navigator.TtsController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.readium.navigator.media.tts.AndroidTtsNavigatorFactory
import org.readium.navigator.media.tts.TtsNavigator
import org.readium.navigator.media.tts.android.AndroidTtsPreferences
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

@OptIn(ExperimentalReadiumApi::class)
class AndroidTtsController(
    private val application: Application,
    private val publication: Publication,
) : TtsController {

    private val scope = CoroutineScope(SupervisorJob())

    private val _isPlaying = MutableStateFlow(false)
    override val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _speakingLocator = MutableStateFlow<Locator?>(null)
    override val speakingLocator: StateFlow<Locator?> = _speakingLocator.asStateFlow()

    private var navigator: TtsNavigator<*, *, *, *>? = null
    private var rate: Float = 1.0f

    override suspend fun start(fromLocator: Locator?) {
        if (navigator == null) {
            val factory = AndroidTtsNavigatorFactory(application, publication) ?: return
            val created = factory.createNavigator(
                initialLocator = fromLocator,
                listener = object : TtsNavigator.Listener {
                    override fun onStopRequested() {

                    }
                },
                initialPreferences = null
            ).getOrNull() ?: return
            navigator = created
            observe(created)
        }
        play()
    }

    private fun observe(nav: TtsNavigator<*, *, *, *>) {
        nav.playback
            .onEach { playback -> _isPlaying.value = playback.state == TtsNavigator.State.Ready }
            .launchIn(scope)

        nav.location
            .onEach { location -> _speakingLocator.value = location.utteranceLocator }
            .launchIn(scope)
    }

    override fun play() {
        navigator?.play()
    }

    override fun pause() {
        navigator?.pause()
        _isPlaying.value = false
    }

    override fun stop() {
        navigator?.close()
        _isPlaying.value = false
        _speakingLocator.value = null
    }

    override fun setRate(rate: Float) {
        this.rate = rate.coerceIn(MIN_RATE, MAX_RATE)
//        navigator?.submitPreferences(
//            AndroidTtsPreferences(
//                language = null,
//                pitch = null,
//                voices = null,
//                speed = this.rate.toDouble()
//            )
//        )
    }

    override fun release() {
        runCatching {
            navigator?.close()
        }
        navigator = null
        _isPlaying.value = false
        _speakingLocator.value = null
        scope.cancel()
    }

    private companion object {
        const val MIN_RATE = 0.5f
        const val MAX_RATE = 2.5f
    }
}
