package com.jskaleel.epub.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.engine.navigator.ReaderFragmentFactory
import com.jskaleel.epub.engine.navigator.removeStaleNavigators
import com.jskaleel.epub.feature.reader.ReaderRoute
import dagger.hilt.android.AndroidEntryPoint

/** Hosts the whole reader UI. A [FragmentActivity] because Readium's navigator is a Fragment. */
@AndroidEntryPoint
internal class EpubReaderActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        supportFragmentManager.fragmentFactory = ReaderFragmentFactory()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (!intent.hasExtra(EXTRA_CONFIG)) {
            finish()
            return
        }
        supportFragmentManager.removeStaleNavigators()
        setContent {
            ReaderRoute(onClose = ::finish)
        }
    }

    companion object {
        const val EXTRA_CONFIG = "com.jskaleel.epub.extra.CONFIG"

        fun createIntent(context: Context, config: EpubReaderConfig): Intent =
            Intent(context, EpubReaderActivity::class.java).putExtra(EXTRA_CONFIG, config)
    }
}
