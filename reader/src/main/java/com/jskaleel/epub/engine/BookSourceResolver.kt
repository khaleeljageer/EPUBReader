package com.jskaleel.epub.engine

import android.content.Context
import android.net.Uri
import com.jskaleel.epub.EpubSource
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import javax.inject.Inject
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.toAbsoluteUrl

/** Where Readium should read a book from. */
internal sealed interface ResolvedSource {
    data class LocalFile(val file: File) : ResolvedSource

    data class Url(val url: AbsoluteUrl) : ResolvedSource
}

/** Turns an [EpubSource] into something Readium can open, and gives each source a stable string form. */
internal class BookSourceResolver @Inject constructor(@ApplicationContext private val context: Context) {

    /** Stable text form of a source, stored with the book and used to derive its id. */
    fun describe(source: EpubSource): String = when (source) {
        is EpubSource.FromAsset -> ASSET_PREFIX + source.assetPath
        is EpubSource.FromFile -> FILE_PREFIX + source.path
        is EpubSource.FromUri -> source.uri.toString()
    }

    /** The inverse of [describe]. */
    fun parse(text: String): EpubSource = when {
        text.startsWith(ASSET_PREFIX) -> EpubSource.FromAsset(text.removePrefix(ASSET_PREFIX))
        text.startsWith(FILE_PREFIX) -> EpubSource.FromFile(text.removePrefix(FILE_PREFIX))
        else -> EpubSource.FromUri(Uri.parse(text))
    }

    /**
     * Resolves [source]. Assets are copied once into the cache, because Readium needs a real file;
     * the copy is keyed by the app's install time so an app update with a new asset refreshes it.
     */
    fun resolve(source: EpubSource): Result<ResolvedSource> = runCatching {
        when (source) {
            is EpubSource.FromAsset -> ResolvedSource.LocalFile(copyAsset(source.assetPath))
            is EpubSource.FromFile -> ResolvedSource.LocalFile(existingFile(File(source.path)))
            is EpubSource.FromUri -> resolveUri(source.uri)
        }
    }

    private fun resolveUri(uri: Uri): ResolvedSource = when (uri.scheme) {
        "file" -> ResolvedSource.LocalFile(existingFile(File(checkNotNull(uri.path))))
        "content" -> ResolvedSource.Url(checkNotNull(uri.toAbsoluteUrl()) { "Invalid URI: $uri" })
        else -> throw IllegalArgumentException("Unsupported URI scheme: ${uri.scheme}")
    }

    private fun existingFile(file: File): File {
        if (!file.isFile) throw FileNotFoundException(file.path)
        return file
    }

    private companion object {
        const val ASSET_PREFIX = "asset:"
        const val FILE_PREFIX = "file:"
    }

    private fun copyAsset(assetPath: String): File {
        val installTime = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        val target = File(context.cacheDir, "epub_reader/assets/$installTime/$assetPath")
        if (target.isFile) return target
        target.parentFile?.mkdirs()
        val partial = File(target.path + ".part")
        try {
            context.assets.open(assetPath).use { input -> partial.outputStream().use { input.copyTo(it) } }
        } catch (e: IOException) {
            partial.delete()
            throw FileNotFoundException("Asset not found: $assetPath").apply { initCause(e) }
        }
        if (!partial.renameTo(target)) throw IOException("Couldn't move ${partial.path}")
        return target
    }
}
