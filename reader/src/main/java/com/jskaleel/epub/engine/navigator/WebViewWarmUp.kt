package com.jskaleel.epub.engine.navigator

import android.content.Context
import android.os.Looper
import android.webkit.WebView
import timber.log.Timber

/**
 * Loads Chromium ahead of the first book page. The first WebView in a process costs several hundred ms to create
 * (about 350 ms on a Galaxy A13); paying it early keeps it off the path to the first page (CLAUDE.md §12: first
 * page < 1.5 s). Runs once per process, when the main thread is next idle, so it never delays a frame in progress.
 */
internal object WebViewWarmUp {
    private var requested = false

    fun request(context: Context) {
        check(Looper.myLooper() == Looper.getMainLooper()) { "WebView warm-up must be requested on the main thread" }
        if (requested) return
        requested = true
        val appContext = context.applicationContext
        Looper.myQueue().addIdleHandler {
            // A missing or updating WebView package must not take the host app down; the reader reports it later.
            runCatching { WebView(appContext).destroy() }.onFailure { Timber.w(it, "WebView warm-up failed") }
            false
        }
    }
}
