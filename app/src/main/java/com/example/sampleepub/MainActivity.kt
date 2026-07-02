package com.example.sampleepub

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.sampleepub.ui.theme.SampleEpubTheme
import com.jskaleel.reader.api.EpubAssetCacheCopier
import com.jskaleel.reader.api.EpubReaderConfig
import com.jskaleel.reader.api.EpubReaderContract
import com.jskaleel.reader.api.EpubReaderInput
import com.jskaleel.reader.api.EpubReaderResult
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.io.File

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val readerLauncher = registerForActivityResult(EpubReaderContract()) { result ->
        when (result) {
            is EpubReaderResult.Closed -> {
                // result.lastLocatorJson is the final position — update your shelf's progress, etc.
//                updateProgress(result.bookId, result.lastLocatorJson)
            }

            EpubReaderResult.Cancelled -> {
                // user cancelled the activity
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SampleEpubTheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Column(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Button(
                            modifier = Modifier.padding(innerPadding),
                            onClick = {
//                                scope.launch {
//                                    val uri = EpubAssetCacheCopier.copyAssetToCache(
//                                        context = context,
//                                        assetPath = "cpim_constitution_tamil.epub",
//                                        cacheFileName = "cpim_constitution_tamil",
//                                    )
//
//                                    readerLauncher.launch(
//                                        EpubReaderInput(
//                                            bookId = "cpim_constitution_tamil",
//                                            uri = uri
//                                        )
//                                    )
//                                }

                                val file = copyAssetToCache(context, "cpim_constitution_tamil.epub")
                                readerLauncher.launch(
                                    EpubReaderInput(
                                        bookId = "cpim_constitution_tamil",
                                        uri = Uri.fromFile(file),          // file:// URI
                                        config = EpubReaderConfig()        // defaults: terracotta accent, light theme
                                    )
                                )
                            }) {
                            Text(
                                text = "Open Book",
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Button(modifier = Modifier.padding(innerPadding), onClick = {
//                            scope.launch {
//                                val uri = EpubAssetCacheCopier.copyAssetToCache(
//                                    context = context,
//                                    assetPath = "dheerkadharisi.epub",
//                                    cacheFileName = "dheerkadharisi",
//                                )
//
//                                readerLauncher.launch(
//                                    EpubReaderInput(
//                                        bookId = "dheerkadharisi",
//                                        uri = uri
//                                    )
//                                )
//                            }
//
                            val file = copyAssetToCache(context, "dheerkadharisi.epub")
                            readerLauncher.launch(
                                EpubReaderInput(
                                    bookId = "dheerkadharisi",
                                    uri = Uri.fromFile(file),          // file:// URI
                                    config = EpubReaderConfig()        // defaults: terracotta accent, light theme
                                )
                            )
                        }) {
                            Text(
                                text = "Open Book",
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun copyAssetToCache(context: Context, name: String): File {
    val out = File(context.cacheDir, name)
    if (!out.exists()) {
        context.assets.open(name).use { input ->
            out.outputStream().use { input.copyTo(it) }
        }
    }
    return out
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {

}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    SampleEpubTheme {
        Greeting("Android")
    }
}