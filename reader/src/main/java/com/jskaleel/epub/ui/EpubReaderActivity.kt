package com.jskaleel.epub.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioManager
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

    /**
     * Media keys (headset buttons, Bluetooth controls) go to the read-aloud media session. Without this the book's
     * WebView takes them while the reader is on screen, so a headset button couldn't pause reading aloud.
     * Lint's RestrictedApi hit is a false positive: androidx.core's ComponentActivity marks its override restricted,
     * but Activity.dispatchKeyEvent is public API; onKeyDown would be too late (the WebView consumes the key first).
     */
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode in MEDIA_KEYS) {
            getSystemService(AudioManager::class.java)?.dispatchMediaKeyEvent(event)
            return true
        }
        return super.dispatchKeyEvent(event)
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
        /** The keys a media session handles (KeyEvent.isMediaSessionKey needs API 29+). */
        private val MEDIA_KEYS = setOf(
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK,
            KeyEvent.KEYCODE_MEDIA_STOP,
            KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            KeyEvent.KEYCODE_MEDIA_REWIND,
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
        )

        const val EXTRA_CONFIG = "com.jskaleel.epub.extra.CONFIG"

        fun createIntent(context: Context, config: EpubReaderConfig): Intent =
            Intent(context, EpubReaderActivity::class.java).putExtra(EXTRA_CONFIG, config)
    }
}
