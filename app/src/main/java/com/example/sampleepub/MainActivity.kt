package com.example.sampleepub

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sampleepub.library.LibraryEvent
import com.example.sampleepub.library.LibraryScreen
import com.example.sampleepub.library.LibraryViewModel
import com.jskaleel.epub.EpubImportError
import com.jskaleel.epub.EpubReader
import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.EpubSource
import dagger.hilt.android.AndroidEntryPoint

/**
 * Sample host app: shows how another app embeds the reader library — a library screen backed by
 * [com.jskaleel.epub.EpubLibrary], import with the document picker, and EPUBs opened or shared from other apps.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: LibraryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIncoming(intent)
        // Gets the reader ready while the library is on screen, so the first book opens faster.
        EpubReader.prewarm(this)
        setContent {
            MaterialTheme {
                LibraryRoute(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncoming(intent)
    }

    /** An EPUB opened from a file manager (VIEW) or shared from another app (SEND). */
    private fun handleIncoming(intent: Intent) {
        val uri: Uri? = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        }
        uri?.let(viewModel::importAndOpen)
    }
}

private val SAMPLE_BOOKS = listOf(
    "White_Nights-Fyodor_Dostoevsky.epub",
    "dsa.epub",
    "meelaa_ninaivugal.epub",
    "november_2026.epub",
    "dheerkadharisi.epub",
    "cpim_constitution_tamil.epub",
    "sindhanai_malargal.epub",
    "august_2026.epub",
    "ilaipillai_kaan.epub",
)

@androidx.compose.runtime.Composable
private fun LibraryRoute(viewModel: LibraryViewModel) {
    val context = LocalContext.current
    val books by viewModel.books.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val errors = mapOf(
        EpubImportError.NOT_FOUND to stringResource(R.string.import_error_not_found),
        EpubImportError.ACCESS_DENIED to stringResource(R.string.import_error_access),
        EpubImportError.UNSUPPORTED_FORMAT to stringResource(R.string.import_error_format),
        EpubImportError.CORRUPTED to stringResource(R.string.import_error_corrupted),
    )
    val pickEpub = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importAndOpen)
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is LibraryEvent.Open -> EpubReader.open(context, event.book.toConfig())
                is LibraryEvent.ImportFailed -> snackbar.showSnackbar(errors.getValue(event.error))
            }
        }
    }
    LibraryScreen(
        books = books,
        samples = SAMPLE_BOOKS,
        importing = importing,
        snackbar = snackbar,
        onOpen = { EpubReader.open(context, it.toConfig()) },
        onOpenSample = { EpubReader.open(context, EpubReaderConfig(EpubSource.FromAsset(it))) },
        onImport = { pickEpub.launch(arrayOf("application/epub+zip")) },
        onDelete = viewModel::delete,
    )
}
