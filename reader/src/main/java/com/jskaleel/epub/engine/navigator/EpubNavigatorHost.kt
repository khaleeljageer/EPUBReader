package com.jskaleel.epub.engine.navigator

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.FragmentManager
import com.jskaleel.epub.engine.OpenedBook
import com.jskaleel.epub.engine.ReadableBook
import com.jskaleel.epub.engine.ReaderSettingsMapper
import com.jskaleel.epub.engine.decoration.ReaderDecorations
import com.jskaleel.epub.engine.toBookLocation
import com.jskaleel.epub.engine.toLocator
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.PageRect
import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.model.TextSelection
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.readium.r2.navigator.DecorableNavigator
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.toUri
import timber.log.Timber

internal const val NAVIGATOR_TAG = "epub_reader_navigator"

/**
 * Shows [book] with Readium's paginated EPUB navigator inside Compose. Settings changes are applied live.
 * Requires the hosting activity to be a [FragmentActivity] with a [ReaderFragmentFactory] installed.
 *
 * @param onTap a tap on the page that Readium didn't consume (e.g. not a link), with x and the page width in px.
 * @param onPageChanged page index (0-based) and page count inside the current resource.
 * @param onSelectionChanged the user selected text (null when the selection is cleared).
 * @param onHighlightTapped the user tapped a highlight or its note marker.
 */
@Composable
internal fun EpubNavigatorHost(
    book: ReadableBook,
    initialLocation: BookLocation?,
    settings: ReaderSettings,
    onNavigatorReady: (ReaderNavigator?) -> Unit,
    onLocationChanged: (location: BookLocation, progression: Double) -> Unit,
    onPageChanged: (pageIndex: Int, pageCount: Int) -> Unit,
    onTap: (x: Float, width: Float) -> Unit,
    onSwipe: () -> Unit,
    onSelectionChanged: (TextSelection?) -> Unit,
    onHighlightTapped: (highlightId: Long, rect: PageRect?) -> Unit,
    modifier: Modifier = Modifier,
    /** Hides the book from TalkBack while another screen covers it. */
    hiddenFromAccessibility: Boolean = false,
) {
    val openedBook = book as OpenedBook
    val activity = LocalActivity.current as FragmentActivity
    val context = LocalContext.current
    val fragmentManager = activity.supportFragmentManager
    val containerId = rememberSaveable { View.generateViewId() }
    var navigator by remember { mutableStateOf<EpubNavigatorFragment?>(null) }
    val currentOnReady by rememberUpdatedState(onNavigatorReady)
    val currentOnLocationChanged by rememberUpdatedState(onLocationChanged)
    val currentOnPageChanged by rememberUpdatedState(onPageChanged)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnSwipe by rememberUpdatedState(onSwipe)
    val currentOnSelectionChanged by rememberUpdatedState(onSelectionChanged)
    val currentOnHighlightTapped by rememberUpdatedState(onHighlightTapped)
    // Selection changes (start, handle drags) are coalesced before asking Readium for the selection.
    val selectionChanges = remember {
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }
    val language = book.book.language
    val preferences = remember(settings, language) { ReaderSettingsMapper.toEpubPreferences(settings, language) }
    val latestPreferences by rememberUpdatedState(preferences)

    // Size of the page area; it changes when the tablet Contents panel opens beside it or in multi-window.
    val viewSizes = remember { MutableStateFlow(IntSize.Zero) }

    AndroidView(
        modifier = modifier.onSizeChanged { viewSizes.value = it },
        factory = { viewContext ->
            SwipeObservingLayout(viewContext, onSwipe = { currentOnSwipe() }).apply {
                addView(FragmentContainerView(viewContext).apply { id = containerId })
            }
        },
        update = { view ->
            view.importantForAccessibility = if (hiddenFromAccessibility) {
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            } else {
                View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
            }
        },
    )

    DisposableEffect(openedBook, containerId) {
        val factory = fragmentManager.fragmentFactory as? ReaderFragmentFactory
            ?: error("The reader activity must install ReaderFragmentFactory")
        val paginationListener = object : EpubNavigatorFragment.PaginationListener {
            override fun onPageChanged(pageIndex: Int, totalPages: Int, locator: Locator) {
                currentOnPageChanged(pageIndex, totalPages)
            }
        }
        val selectionCallback = SelectionCallback(
            onChanged = { selectionChanges.tryEmit(Unit) },
            onCleared = { currentOnSelectionChanged(null) },
        )
        factory.delegate = openedBook.navigatorFactory.createFragmentFactory(
            initialLocator = initialLocation?.toLocator(),
            initialPreferences = latestPreferences,
            listener = ExternalLinkOpener(context),
            paginationListener = paginationListener,
            configuration = navigatorConfiguration(selectionCallback),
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
        fragment.addInputListener(
            object : InputListener {
                override fun onTap(event: TapEvent): Boolean {
                    currentOnTap(event.point.x, fragment.publicationView.width.toFloat())
                    return true
                }
            },
        )
        currentOnReady(EpubReaderNavigator(fragment))
        fragment.currentLocator.collect { locator ->
            currentOnLocationChanged(locator.toBookLocation(), locator.locations.totalProgression ?: 0.0)
        }
    }

    // Readium sets the page width (--RS__viewportWidth) when a chapter loads and updates it from a ResizeObserver on
    // the page body, but the body's width comes from that same value, so resizing the WebView alone never triggers
    // it: the text keeps its old line breaks and the page lands between two columns. Once the size settles, push
    // the new width into every loaded chapter (Readium then re-lays out) and go back to where the reader was.
    @OptIn(FlowPreview::class)
    LaunchedEffect(navigator) {
        val fragment = navigator ?: return@LaunchedEffect
        var resizePending = false
        var anchor: Locator? = fragment.currentLocator.value
        launch { fragment.currentLocator.collect { if (!resizePending) anchor = it } }
        viewSizes
            .filter { it != IntSize.Zero }
            .distinctUntilChanged()
            .drop(1)
            .onEach { resizePending = true }
            .debounce(RESIZE_SETTLE_MILLIS)
            .collect {
                fragment.view?.findWebViews()?.forEach { it.evaluateJavascript(UPDATE_VIEWPORT_WIDTH_JS, null) }
                delay(RELAYOUT_MILLIS)
                anchor?.let { fragment.go(it, animated = false) }
                resizePending = false
            }
    }

    LaunchedEffect(navigator, preferences) {
        navigator?.submitPreferences(preferences)
    }

    @OptIn(FlowPreview::class)
    LaunchedEffect(navigator) {
        val fragment = navigator ?: return@LaunchedEffect
        selectionChanges.debounce(SELECTION_DEBOUNCE_MILLIS).collect {
            val selection = fragment.currentSelection() ?: return@collect
            currentOnSelectionChanged(
                TextSelection(
                    location = selection.locator.toBookLocation(),
                    text = selection.locator.text.highlight.orEmpty(),
                    rect = selection.rect?.toPageRect(),
                ),
            )
        }
    }

    DisposableEffect(navigator) {
        val fragment = navigator
        val listener = object : DecorableNavigator.Listener {
            override fun onDecorationActivated(event: DecorableNavigator.OnActivatedEvent): Boolean {
                val id = ReaderDecorations.highlightIdOf(event.decoration.id) ?: return false
                currentOnHighlightTapped(id, event.rect?.toPageRect())
                return true
            }
        }
        fragment?.addDecorationListener(ReaderDecorations.HIGHLIGHTS_GROUP, listener)
        onDispose { fragment?.removeDecorationListener(listener) }
    }
}

private const val SELECTION_DEBOUNCE_MILLIS = 80L

/** Wait this long after the last size change (the side panel animates in) before re-laying out the page. */
private const val RESIZE_SETTLE_MILLIS = 250L

/** Time for Readium to re-lay out the columns before going back to the reading position. */
private const val RELAYOUT_MILLIS = 150L

/** Same value Readium's own script sets on load, read from the WebView's current width. */
private const val UPDATE_VIEWPORT_WIDTH_JS =
    "document.documentElement.style.setProperty('--RS__viewportWidth'," +
        "'calc(' + Android.getViewportWidth() + 'px / ' + window.devicePixelRatio + ')');"

private fun View.findWebViews(): List<WebView> = when (this) {
    is WebView -> listOf(this)
    is ViewGroup -> (0 until childCount).flatMap { getChildAt(it).findWebViews() }
    else -> emptyList()
}

private fun RectF.toPageRect() = PageRect(left, top, right, bottom)

/**
 * Takes over the WebView's selection action mode with an empty menu, so Android shows no menu of its own and the
 * reader's selection bar is used instead. Handle drags arrive as content-rect requests.
 */
private class SelectionCallback(private val onChanged: () -> Unit, private val onCleared: () -> Unit) :
    ActionMode.Callback2() {
    override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
        menu.clear()
        onChanged()
        return true
    }

    override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean = false

    override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean = false

    override fun onDestroyActionMode(mode: ActionMode) = onCleared()

    override fun onGetContentRect(mode: ActionMode, view: View, outRect: Rect) {
        super.onGetContentRect(mode, view, outRect)
        onChanged()
    }
}

/** Links that leave the book open in another app (only when the user taps them). */
private class ExternalLinkOpener(private val context: Context) : EpubNavigatorFragment.Listener {
    override fun onExternalLinkActivated(url: AbsoluteUrl) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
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
