package com.jskaleel.epub.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.engine.navigator.ReaderFragmentFactory
import com.jskaleel.epub.engine.navigator.WebViewWarmUp
import com.jskaleel.epub.engine.navigator.removeStaleNavigators
import com.jskaleel.epub.feature.reader.PageKeyHost
import com.jskaleel.epub.session.ReaderSession
import com.jskaleel.epub.ui.navigation.ReaderNavHost
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Hosts the whole reader UI. A [FragmentActivity] because Readium's navigator is a Fragment. */
@AndroidEntryPoint
internal class EpubReaderActivity :
    FragmentActivity(),
    PageKeyHost {
    @Inject
    lateinit var session: ReaderSession

    override var pageKeyHandler: ((forward: Boolean) -> Boolean)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        supportFragmentManager.fragmentFactory = ReaderFragmentFactory()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val config = IntentCompat.getParcelableExtra(intent, EXTRA_CONFIG, EpubReaderConfig::class.java)
        if (config == null) {
            finish()
            return
        }
        supportFragmentManager.removeStaleNavigators()
        session.open(config)
        // No-op when the host already called EpubReader.prewarm; otherwise overlaps Chromium start-up with
        // the book opening on a background thread.
        WebViewWarmUp.request(this)
        setContent {
            ReaderNavHost(onClose = ::finish)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val forward = when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> true
            KeyEvent.KEYCODE_VOLUME_UP -> false
            else -> null
        }
        if (forward != null && pageKeyHandler?.invoke(forward) == true) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        val isVolume = keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP
        if (isVolume && pageKeyHandler != null) return true
        return super.onKeyUp(keyCode, event)
    }

    companion object {
        const val EXTRA_CONFIG = "com.jskaleel.epub.extra.CONFIG"

        fun createIntent(context: Context, config: EpubReaderConfig): Intent =
            Intent(context, EpubReaderActivity::class.java).putExtra(EXTRA_CONFIG, config)
    }
}
