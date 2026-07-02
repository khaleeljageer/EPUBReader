/*
 * The public front door. An app integrates the reader in two ways:
 *
 *  1) Launch the bundled Activity via the ActivityResultContract:
 *
 *       val launcher = registerForActivityResult(EpubReaderContract()) { /* closed */ }
 *       launcher.launch(EpubReaderInput(bookId = "42", uri = fileUri))
 *
 *  2) Or drop [com.jskaleel.reader.ui.EpubReaderScreen] into your own Compose graph and supply
 *     the ViewModel yourself (see README) — useful if you want one back stack.
 *
 * The host app provides the EpubReaderStore once via [EpubReaderEntryPoint].
 */
package com.jskaleel.reader.api

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jskaleel.reader.engine.EpubReaderViewModel
import com.jskaleel.reader.store.EpubReaderStore
import com.jskaleel.reader.store.InMemoryReaderStore
import com.jskaleel.reader.ui.EpubReaderScreen

/** Everything the reader needs to open a book. [config] is optional; sensible FTE defaults apply. */
data class EpubReaderInput(
    val bookId: String,
    val uri: Uri,
    val config: EpubReaderConfig = EpubReaderConfig(),
)

/**
 * Global hook the host app sets once (e.g. in Application.onCreate) so the bundled Activity can
 * reach the app's storage. Keeps the contract free of Parcelable storage wiring.
 */
object EpubReaderEntryPoint {
    @Volatile
    var storeProvider: (Context) -> EpubReaderStore = { InMemoryReaderStore() }
}

class EpubReaderContract : ActivityResultContract<EpubReaderInput, Unit>() {
    override fun createIntent(context: Context, input: EpubReaderInput): Intent =
        Intent(context, EpubReaderActivity::class.java).apply {
            putExtra(EpubReaderActivity.EXTRA_BOOK_ID, input.bookId)
            putExtra(EpubReaderActivity.EXTRA_URI, input.uri)
            putExtra(EpubReaderActivity.EXTRA_CONFIG, EpubReaderConfigParcel.from(input.config))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

    override fun parseResult(resultCode: Int, intent: Intent?) = Unit
}

class EpubReaderActivity : FragmentActivity() {

    private val vm: EpubReaderViewModel by viewModels {
        val bookId = requireNotNull(intent.getStringExtra(EXTRA_BOOK_ID))
        @Suppress("DEPRECATION")
        val uri = requireNotNull(intent.getParcelableExtra<Uri>(EXTRA_URI))
        val config = (intent.getParcelableExtraCompat(EXTRA_CONFIG) ?: EpubReaderConfigParcel.from(EpubReaderConfig())).toConfig()
        val store = EpubReaderEntryPoint.storeProvider(applicationContext)
        viewModelFactory {
            initializer { EpubReaderViewModel(application, bookId, uri, config, store) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { EpubReaderScreen(vm = vm, onBack = { finish() }) }
    }

    companion object {
        const val EXTRA_BOOK_ID = "fte.bookId"
        const val EXTRA_URI = "fte.uri"
        const val EXTRA_CONFIG = "fte.config"
    }
}

private inline fun <reified T> android.content.Intent.getParcelableExtraCompat(key: String): T? =
    if (android.os.Build.VERSION.SDK_INT >= 33) getParcelableExtra(key, T::class.java)
    else @Suppress("DEPRECATION") getParcelableExtra(key) as? T
