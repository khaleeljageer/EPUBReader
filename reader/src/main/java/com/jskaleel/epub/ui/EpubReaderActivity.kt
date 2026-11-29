package com.jskaleel.epub.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.content.IntentCompat
import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.theme.EpubTheme
import dagger.hilt.android.AndroidEntryPoint

/** Hosts the whole reader UI (Reader, Contents, Search, Listen…) behind one internal NavHost. */
@AndroidEntryPoint
internal class EpubReaderActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val config = IntentCompat.getParcelableExtra(intent, EXTRA_CONFIG, EpubReaderConfig::class.java)
        if (config == null) {
            finish()
            return
        }
        setContent {
            EpubTheme {
                // Phase 0 placeholder: Phase 4 replaces this with the Reader screen.
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.epub_opening_book) + "\n" + config.source,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_CONFIG = "com.jskaleel.epub.extra.CONFIG"

        fun createIntent(context: Context, config: EpubReaderConfig): Intent =
            Intent(context, EpubReaderActivity::class.java).putExtra(EXTRA_CONFIG, config)
    }
}
