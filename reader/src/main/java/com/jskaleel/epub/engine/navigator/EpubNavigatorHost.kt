package com.jskaleel.epub.engine.navigator

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.FragmentManager
import com.jskaleel.epub.engine.OpenedBook
import com.jskaleel.epub.engine.ReaderSettingsMapper
import com.jskaleel.epub.engine.toBookLocation
import com.jskaleel.epub.engine.toLocator
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.ReaderSettings
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.toUri
import timber.log.Timber

internal const val NAVIGATOR_TAG = "epub_reader_navigator"

/**
 * Shows [book] with Readium's paginated EPUB navigator inside Compose. Settings changes are applied live.
 * Requires the hosting activity to be a [FragmentActivity] with a [ReaderFragmentFactory] installed.
 */
@Composable
internal fun EpubNavigatorHost(
    book: OpenedBook,
    initialLocation: BookLocation?,
    settings: ReaderSettings,
    onNavigatorReady: (ReaderNavigator?) -> Unit,
    onLocationChanged: (location: BookLocation, progression: Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activity = LocalActivity.current as FragmentActivity
    val context = LocalContext.current
    val fragmentManager = activity.supportFragmentManager
    val containerId = rememberSaveable { View.generateViewId() }
    var navigator by remember { mutableStateOf<EpubNavigatorFragment?>(null) }
    val currentOnReady by rememberUpdatedState(onNavigatorReady)
    val currentOnLocationChanged by rememberUpdatedState(onLocationChanged)
    val language = book.book.language
    val preferences = remember(settings, language) { ReaderSettingsMapper.toEpubPreferences(settings, language) }
    val latestPreferences by rememberUpdatedState(preferences)

    AndroidView(
        modifier = modifier,
        factory = { viewContext -> FragmentContainerView(viewContext).apply { id = containerId } },
    )

    DisposableEffect(book, containerId) {
        val factory = fragmentManager.fragmentFactory as? ReaderFragmentFactory
            ?: error("The reader activity must install ReaderFragmentFactory")
        factory.delegate = book.navigatorFactory.createFragmentFactory(
            initialLocator = initialLocation?.toLocator(),
            initialPreferences = latestPreferences,
            listener = ExternalLinkOpener(context),
            configuration = navigatorConfiguration(),
        )
        val callbacks = object : FragmentManager.FragmentLifecycleCallbacks() {
            override fun onFragmentViewCreated(fm: FragmentManager, f: Fragment, v: View, savedInstanceState: Bundle?) {
                if (f is EpubNavigatorFragment && f.tag == NAVIGATOR_TAG) navigator = f
            }
        }
        fragmentManager.registerFragmentLifecycleCallbacks(callbacks, false)
        fragmentManager.beginTransaction()
            .replace(containerId, EpubNavigatorFragment::class.java, Bundle(), NAVIGATOR_TAG)
            .commit()

        onDispose {
            fragmentManager.unregisterFragmentLifecycleCallbacks(callbacks)
            fragmentManager.findFragmentByTag(NAVIGATOR_TAG)?.let { fragment ->
                if (!fragmentManager.isDestroyed) {
                    fragmentManager.beginTransaction().remove(fragment).commitAllowingStateLoss()
                }
            }
            factory.delegate = null
            navigator = null
            currentOnReady(null)
        }
    }

    LaunchedEffect(navigator) {
        val fragment = navigator ?: return@LaunchedEffect
        currentOnReady(EpubReaderNavigator(fragment))
        fragment.currentLocator.collect { locator ->
            currentOnLocationChanged(locator.toBookLocation(), locator.locations.totalProgression ?: 0.0)
        }
    }

    LaunchedEffect(navigator, preferences) {
        navigator?.submitPreferences(preferences)
    }
}

/** Links that leave the book open in the browser (only when the user taps them). */
private class ExternalLinkOpener(private val context: Context) : EpubNavigatorFragment.Listener {
    override fun onExternalLinkActivated(url: AbsoluteUrl) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            Timber.w(e, "No app can open %s", url)
        }
    }
}

/** Removes navigator fragments Android restored before the book was open again (process death). */
internal fun FragmentManager.removeStaleNavigators() {
    val stale = fragments.filter { it is EpubNavigatorFragment || it.tag == NAVIGATOR_TAG }
    if (stale.isEmpty()) return
    beginTransaction().apply { stale.forEach { remove(it) } }.commitNow()
}
