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
 * turn completes — matches the Readium Kotlin Navigator interface as documented. The same
 * caveat applies to the Phase 6 additions: applyDecorations(list, group), currentSelection():
 * Selection?, clearSelection(), and Decoration.Style.Highlight/Underline(tint: Int). Treat
 * this file as the first thing to check against your project's actual readium-navigator 3.1.2
 * jar if a later on-device smoke test doesn't compile — the decoration/selection method names
 * are stable across Readium 3.x but the exact package of `Decoration` (navigator root vs
 * navigator.preferences) has moved between minor versions.
 */
package com.jskaleel.reader.data.navigator

import com.jskaleel.reader.data.engine.ReaderPreferenceMapper
import com.jskaleel.reader.domain.model.Highlight
import com.jskaleel.reader.domain.model.HighlightStyle
import com.jskaleel.reader.domain.model.ReaderPreferences
import com.jskaleel.reader.domain.model.ReaderSelection
import com.jskaleel.reader.domain.navigator.NavigatorController
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator

private const val HIGHLIGHT_GROUP = "highlights"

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
        awaitPageTurn { completion -> fragment.go(locator, animated) }

    override suspend fun goForward(animated: Boolean): Boolean =
        awaitPageTurn { completion -> fragment.goForward(animated) }

    override suspend fun goBackward(animated: Boolean): Boolean =
        awaitPageTurn { completion -> fragment.goBackward(animated) }

    override fun applyPreferences(preferences: ReaderPreferences) {
        fragment.submitPreferences(ReaderPreferenceMapper.toEpub(preferences))
    }

    override suspend fun applyHighlightDecorations(highlights: List<Highlight>) {
        val decorations = highlights.mapNotNull { highlight ->
            val locator = highlight.locatorJson.toLocatorOrNull() ?: return@mapNotNull null
            Decoration(
                id = highlight.id,
                locator = locator,
                style = when (highlight.style) {
                    HighlightStyle.HIGHLIGHT -> Decoration.Style.Highlight(tint = highlight.tint.toInt())
                    HighlightStyle.UNDERLINE -> Decoration.Style.Underline(tint = highlight.tint.toInt())
                },
            )
        }
        // Replaces the whole "highlights" group each call — adds/removes/recolors all covered.
        fragment.applyDecorations(decorations, HIGHLIGHT_GROUP)
    }

    override suspend fun currentSelection(): ReaderSelection? {
        val selection = fragment.currentSelection() ?: return null
        val quote = selection.locator.text.highlight.orEmpty()
        if (quote.isBlank()) return null
        return ReaderSelection(
            locatorJson = selection.locator.toJSON().toString(),
            quote = quote,
        )
    }

    override fun clearSelection() {
        fragment.clearSelection()
    }

    private fun String.toLocatorOrNull(): Locator? =
        runCatching { Locator.fromJSON(org.json.JSONObject(this)) }.getOrNull()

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
            if (cont.isActive) cont.resume(value = true) { cause, _, _ ->
                throw cause
            }
        }
        if (!possible && cont.isActive) {
            cont.resume(value = false) { cause, _, _ ->
                throw cause
            }
        }
    }
}
