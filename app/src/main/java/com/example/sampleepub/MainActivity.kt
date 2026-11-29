package com.example.sampleepub

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jskaleel.epub.EpubReader
import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.EpubSource
import dagger.hilt.android.AndroidEntryPoint

/** Sample host app: shows how another app opens books with the reader library. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                SampleScreen()
            }
        }
    }
}

private val SAMPLE_BOOKS = listOf("dheerkadharisi.epub", "cpim_constitution_tamil.epub")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SampleScreen() {
    val context = LocalContext.current
    val pickEpub = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            EpubReader.open(context, EpubReaderConfig(EpubSource.FromUri(uri)))
        }
    }
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SAMPLE_BOOKS.forEach { asset ->
                Button(
                    onClick = { EpubReader.open(context, EpubReaderConfig(EpubSource.FromAsset(asset))) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(asset) }
            }
            OutlinedButton(
                onClick = { pickEpub.launch(arrayOf("application/epub+zip")) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.open_epub_file)) }
        }
    }
}
