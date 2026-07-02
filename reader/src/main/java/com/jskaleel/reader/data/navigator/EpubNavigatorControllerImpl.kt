/*
 * The concrete half of the Bridge. Owned and constructed by the Compose host
 * (presentation/ui/NavigatorFragmentHost, Phase 4) once it has committed a live
 * EpubNavigatorFragment — never by the ViewModel.
 *
 * Readium's Navigator.go/goForward/goBackward are completion-callback APIs, not suspend
 * functions (the underlying page turn is a WebView/JS round-trip). This wraps them in
 * suspendCancellableCoroutine so the rest of the module gets a clean suspend surface instead
 * of every caller re-deriving its own callback-to-coroutine glue.
 *
 * CAVEAT: the exact go/goForward/goBackward signature (parameter order, whether `animated`
 * has a default) could not be verified against a live Gradle build in this environment. The
 * shape used below — (locator?, animated, completion) -> Boolean, completion invoked once the
 * turn completes — matches the Readium Kotlin Navigator interface as documented. Treat this
 * file as the first thing to check against your project's actual readium-navigator 3.1.2 jar
 * if Phase 4's on-device smoke test doesn't compile.
 */
package com.jskaleel.reader.data.navigator

import com.jskaleel.reader.data.engine.ReaderPreferenceMapper
import com.jskaleel.reader.domain.model.ReaderPreferences
import com.jskaleel.reader.domain.navigator.NavigatorController
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator

@OptIn(ExperimentalReadiumApi::class)
class EpubNavigatorControllerImpl(
    private val fragment: EpubNavigatorFragment,
) : NavigatorController {

    // EpubNavigatorFragment.currentLocator is itself a StateFlow<Locator>; widened to a
    // nullable-typed StateFlow at the interface boundary so the contract stays honest about
    // "no position yet" even though this implementation is only ever constructed after the
    // fragment (and therefore its first locator) exists.
    @Suppress("UNCHECKED_CAST")
    override val currentLocator: StateFlow<Locator?>
        get() = fragment.currentLocator as StateFlow<Locator?>

    override suspend fun go(locator: Locator, animated: Boolean): Boolean =
        awaitPageTurn { completion -> fragment.go(locator, animated, completion) }

    override suspend fun goForward(animated: Boolean): Boolean =
        awaitPageTurn { completion -> fragment.goForward(animated, completion) }

    override suspend fun goBackward(animated: Boolean): Boolean =
        awaitPageTurn { completion -> fragment.goBackward(animated, completion) }

    override fun applyPreferences(preferences: ReaderPreferences) {
        fragment.submitPreferences(ReaderPreferenceMapper.toEpub(preferences))
    }

    /**
     * Converts a "(completion) -> Boolean" navigator call into a single suspend result.
     * [call] returns immediately whether the turn is possible at all; if true, Readium invokes
     * [completion] once the turn has actually settled — that's the point we resume with `true`.
     * If [call] returns false (no turn possible, e.g. already at the end of the book),
     * [completion] is never invoked, so we resume with `false` right away instead of waiting
     * forever.
     *
     * `cont.isActive` guards against a double-resume if a Readium version somehow invokes
     * completion for a call that also returned false.
     */
    private suspend fun awaitPageTurn(
        call: (completion: () -> Unit) -> Boolean,
    ): Boolean = suspendCancellableCoroutine { cont ->
        val possible = call {
            if (cont.isActive) cont.resume(true)
        }
        if (!possible && cont.isActive) {
            cont.resume(false)
        }
    }
}
