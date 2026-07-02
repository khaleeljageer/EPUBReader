/*
 * The bridge that lets a WebView-based Readium Fragment live inside a Compose tree.
 *
 * Readium 3.1.2 has no Compose navigator, so we host EpubNavigatorFragment in a
 * FragmentContainerView and commit it through the host Activity's FragmentManager, using the
 * factory produced by EpubNavigatorFactory.createFragmentFactory(...). The minimal Compose chrome
 * (top bar, toolbar, sheets) is drawn on top of this view.
 *
 * API confirmed against readium-kotlin-toolkit 3.1.2: createFragmentFactory(initialLocator,
 * initialPreferences, listener, configuration) and the resulting EpubNavigatorFragment exposing
 * currentLocator: StateFlow<Locator> and go(Locator).
 */
package com.jskaleel.reader.ui

import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.commit
import androidx.fragment.app.findFragment
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.findViewTreeLifecycleOwner
import com.jskaleel.reader.engine.EpubReaderViewModel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.readium.r2.navigator.DecorableNavigator
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator

private const val NAVIGATOR_TAG = "fte_epub_navigator"

@OptIn(ExperimentalReadiumApi::class)
@androidx.compose.runtime.Composable
internal fun NavigatorFragmentHost(
    vm: EpubReaderViewModel,
    config: com.jskaleel.reader.api.EpubReaderConfig,
    onLocator: (Locator) -> Unit,
    onNavigatorReady: (EpubNavigatorFragment) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as FragmentActivity
    val containerId = remember { View.generateViewId() }
    var navigator by remember { mutableStateOf<EpubNavigatorFragment?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            FrameLayout(ctx).apply { id = containerId }
        },
        update = { container ->
            val factory = vm.navigatorFactory ?: return@AndroidView
            val fm = activity.supportFragmentManager
            if (fm.findFragmentByTag(NAVIGATOR_TAG) == null) {
                fm.fragmentFactory = factory.createFragmentFactory(
                    initialLocator = vm.initialLocator,
                    initialPreferences = vm.currentEpubPreferences(),
                    listener = vm,
                    configuration = EpubNavigatorFragment.Configuration {
                        servedAssets = config.servedAssetGlobs
                    },
                )
                fm.commit {
                    add(container.id, EpubNavigatorFragment::class.java, null, NAVIGATOR_TAG)
                }
            }
        },
    )

    // After the fragment is committed, grab it and observe its locator stream.
    LaunchedEffect(vm.navigatorFactory) {
        val fm = activity.supportFragmentManager
        val frag = fm.findFragmentByTag(NAVIGATOR_TAG) as? EpubNavigatorFragment
        if (frag != null && navigator == null) {
            navigator = frag
            onNavigatorReady(frag)
            val lifecycleOwner = activity
            frag.currentLocator
                .flowWithLifecycle(lifecycleOwner.lifecycle)
                .onEach(onLocator)
                .launchIn(lifecycleOwner.lifecycleScope)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val fm = activity.supportFragmentManager
            if (!activity.isChangingConfigurations) {
                fm.findFragmentByTag(NAVIGATOR_TAG)?.let { f -> fm.commit { remove(f) } }
            }
        }
    }
}
