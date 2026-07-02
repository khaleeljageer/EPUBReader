/*
 * The bridge that lets a WebView-based Readium Fragment live inside a Compose tree.
 *
 * Readium 3.1.2 has no Compose navigator, so this hosts EpubNavigatorFragment in a
 * FrameLayout and commits it through the host Activity's FragmentManager, using the factory
 * produced by EpubNavigatorFactory.createFragmentFactory(...). Once committed, it wraps the
 * fragment in an [EpubNavigatorControllerImpl] and hands that — not the fragment — up to the
 * caller. This composable is the one deliberate exception to "presentation never touches
 * navigator types": Compose/Fragment interop is unavoidably concrete here, but everything
 * above this function (the Phase 3 ViewModel, use cases, domain) only ever sees the
 * [NavigatorController] interface produced at the bottom of this file, and this function's own
 * *public parameter list* stays domain-typed too — [initialPreferences] is the module's
 * [ReaderPreferences], mapped to Readium's EpubPreferences internally via
 * [ReaderPreferenceMapper], the same mapper [EpubNavigatorControllerImpl] uses for every later
 * preference change.
 *
 * API confirmed against readium-kotlin-toolkit 3.1.2: createFragmentFactory(initialLocator,
 * initialPreferences, listener, configuration) and the resulting EpubNavigatorFragment exposing
 * currentLocator: StateFlow<Locator>, go/goForward/goBackward, and submitPreferences.
 *
 * PHASE 6 CAVEAT (not verified against a live build here): the annotation wiring assumes
 * Configuration exposes `selectionActionModeCallback: ActionMode.Callback?` and
 * `decorationTemplates: HtmlDecorationTemplates` (with `HtmlDecorationTemplates.defaultTemplates()`
 * covering Highlight+Underline), and that the fragment exposes
 * `addDecorationListener(group, DecorableNavigator.Listener)` with
 * `Listener.onDecorationActivated(event): Boolean`. These are stable Readium 3.x concepts, but
 * the exact factory-name / event-shape has shifted across minor versions — if selection or
 * highlight-tap doesn't work on-device, verify these three call sites first.
 */
package com.jskaleel.reader.presentation.ui

import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.commit
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.jskaleel.reader.api.EpubReaderConfig
import com.jskaleel.reader.data.engine.ReaderPreferenceMapper
import com.jskaleel.reader.data.navigator.EpubNavigatorControllerImpl
import com.jskaleel.reader.domain.model.ReaderPreferences
import com.jskaleel.reader.domain.navigator.NavigatorController
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.readium.r2.navigator.DecorableNavigator
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.html.HtmlDecorationTemplates
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.data.ReadError

private const val NAVIGATOR_TAG = "reader_epub_navigator"
private const val HIGHLIGHT_GROUP = "highlights"

@OptIn(ExperimentalReadiumApi::class)
@Composable
fun NavigatorFragmentHost(
    publication: Publication,
    config: EpubReaderConfig,
    initialLocator: Locator?,
    initialPreferences: ReaderPreferences,
    onNavigatorReady: (NavigatorController) -> Unit,
    onLocatorChanged: (Locator) -> Unit,
    onSelectionActionInvoked: () -> Unit = {},
    onHighlightActivated: (String) -> Unit = {},
    onResourceLoadFailed: (String) -> Unit = {},
    onExternalLinkActivated: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as FragmentActivity
    val containerId = remember { View.generateViewId() }
    val factory = remember(publication) { EpubNavigatorFactory(publication) }

    // rememberUpdatedState so the selection callback captured by the (remembered) ActionMode
    // callback always calls the latest lambda, without rebuilding the fragment config.
    val currentOnSelection by rememberUpdatedState(onSelectionActionInvoked)

    val listener = remember(onResourceLoadFailed, onExternalLinkActivated) {
        ForwardingNavigatorListener(
            onResourceLoadFailed = onResourceLoadFailed,
            onExternalLinkActivated = onExternalLinkActivated,
        )
    }

    val selectionCallback = remember {
        HighlightSelectionActionModeCallback(onHighlight = { currentOnSelection() })
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx -> FrameLayout(ctx).apply { id = containerId } },
        update = { container ->
            val fm = activity.supportFragmentManager
            if (fm.findFragmentByTag(NAVIGATOR_TAG) == null) {
                fm.fragmentFactory = factory.createFragmentFactory(
                    initialLocator = initialLocator,
                    initialPreferences = ReaderPreferenceMapper.toEpub(initialPreferences),
                    listener = listener,
                    configuration = EpubNavigatorFragment.Configuration {
                        // Always serve bundled fonts (plus any host-provided globs) so the
                        // Display sheet's Tamil/dyslexic font choices can actually load.
                        servedAssets = config.servedAssetGlobs + FONT_ASSETS_GLOB
                        selectionActionModeCallback = selectionCallback
                        decorationTemplates = HtmlDecorationTemplates.defaultTemplates()
                        addBundledFontFamilies()
                    },
                )
                fm.commit {
                    add(container.id, EpubNavigatorFragment::class.java, null, NAVIGATOR_TAG)
                }
            }
        },
    )

    // Once the fragment is committed, wrap it and publish the bridge + start forwarding its
    // locator stream. Keyed on `factory` so a new publication rebuilds the bridge too.
    LaunchedEffect(factory) {
        val fm = activity.supportFragmentManager
        val frag =
            fm.findFragmentByTag(NAVIGATOR_TAG) as? EpubNavigatorFragment ?: return@LaunchedEffect
        val controller = EpubNavigatorControllerImpl(frag)
        onNavigatorReady(controller)

        // Notify when an existing highlight decoration is tapped.
        frag.addDecorationListener(
            HIGHLIGHT_GROUP,
            object : DecorableNavigator.Listener {
                override fun onDecorationActivated(event: DecorableNavigator.OnActivatedEvent): Boolean {
                    onHighlightActivated(event.decoration.id)
                    return true
                }
            },
        )

        frag.currentLocator
            .flowWithLifecycle(activity.lifecycle)
            .onEach(onLocatorChanged)
            .launchIn(activity.lifecycleScope)
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!activity.isChangingConfigurations) {
                val fm = activity.supportFragmentManager
                fm.findFragmentByTag(NAVIGATOR_TAG)?.let { f -> fm.commit { remove(f) } }
            }
        }
    }
}

/**
 * Replaces the WebView's native text-selection contextual menu with a single "Highlight" action.
 * Tapping it invokes [onHighlight] (which the ViewModel turns into "read currentSelection() and
 * show the color popover") and finishes the action mode. Copy stays available through the
 * popover rather than here, to keep this menu to one tap.
 */
private class HighlightSelectionActionModeCallback(
    private val onHighlight: () -> Unit,
) : ActionMode.Callback {
    override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
        menu.add(0, MENU_HIGHLIGHT, 0, "Highlight")
        return true
    }

    override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean = false

    override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean =
        if (item.itemId == MENU_HIGHLIGHT) {
            onHighlight()
            mode.finish()
            true
        } else {
            false
        }

    override fun onDestroyActionMode(mode: ActionMode) = Unit

    private companion object {
        const val MENU_HIGHLIGHT = 1
    }
}

/**
 * Forwards the three EpubNavigatorFragment.Listener callbacks confirmed against 3.1.2 to plain
 * lambdas, so nothing above this file needs to import ReadError/AbsoluteUrl/Url. Internal
 * links are followed by default (returns true); a host that wants to intercept them (e.g. to
 * open an external browser for off-publication links some publishers mis-tag as internal) can
 * do so through [onExternalLinkActivated] instead, which already fires for genuinely external
 * URLs.
 */
@OptIn(ExperimentalReadiumApi::class)
private class ForwardingNavigatorListener(
    private val onResourceLoadFailed: (String) -> Unit,
    private val onExternalLinkActivated: (String) -> Unit,
) : EpubNavigatorFragment.Listener {

    override fun onResourceLoadFailed(href: Url, error: ReadError) {
        onResourceLoadFailed(error.toString())
    }

    override fun onExternalLinkActivated(url: AbsoluteUrl) {
        onExternalLinkActivated(url.toString())
    }
}
