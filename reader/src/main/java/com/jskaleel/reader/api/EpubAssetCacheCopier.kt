/*
 * Readium's AssetRetriever cannot read "asset://" paths directly — a publication bundled as an
 * Android asset must be copied to a real file before EpubReaderActivity/EpubReaderContract is
 * launched with it. This is a small, dependency-free utility so every host doesn't have to
 * reimplement that copy.
 *
 * Usage (host side, before building EpubReaderInput):
 *   val cacheUri = EpubAssetCacheCopier.copyAssetToCache(context, "books/sample.epub", "sample")
 *   val input = EpubReaderInput(bookId = "sample", uri = cacheUri, config = ...)
 */
package com.jskaleel.reader.api

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object EpubAssetCacheCopier {

    /**
     * Copies [assetPath] (relative to the app's assets/ folder) into
     * `cacheDir/reader-assets/[cacheFileName].epub`, skipping the copy if a file with the same
     * name and size already exists there, then returns a content:// Uri for it via
     * [FileProvider].
     *
     * The host app must declare a FileProvider with an authority of
     * "${applicationId}.reader.fileprovider" (see the README for the manifest + xml snippet)
     * or pass its own [authority].
     */
    suspend fun copyAssetToCache(
        context: Context,
        assetPath: String,
        cacheFileName: String,
        authority: String = "${context.packageName}.reader.fileprovider",
    ): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "reader-assets").apply { mkdirs() }
        val outFile = File(dir, "$cacheFileName.epub")

        val assetSize = context.assets.openFd(assetPath).use { it.length }
        if (!outFile.exists() || outFile.length() != assetSize) {
            context.assets.open(assetPath).use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
        }

        FileProvider.getUriForFile(context, authority, outFile)
    }
}
