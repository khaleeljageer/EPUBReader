/*
 * Opens an EPUB from a content Uri or a File into a Readium Publication.
 * Returns a typed result so the UI can show a clean error instead of crashing.
 */
package com.jskaleel.reader.engine

import android.net.Uri
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.allAreHtml
import org.readium.r2.shared.publication.services.isRestricted
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.toUri
import org.readium.r2.shared.util.toUrl
import java.io.File

internal sealed interface OpenResult {
    data class Success(val publication: Publication) : OpenResult
    data class Failure(val message: String) : OpenResult
}

internal class EpubOpener(private val services: ReadiumServices) {

    suspend fun open(uri: Uri): OpenResult {
        val absolute = AbsoluteUrl(uri.toString())
            ?: return OpenResult.Failure("Invalid book location.")
        return open(absolute)
    }

    suspend fun open(file: File): OpenResult = open(file.toUrl(isDirectory = false))

    private suspend fun open(url: AbsoluteUrl): OpenResult {
        val asset = services.assetRetriever.retrieve(url).getOrElse {
            return OpenResult.Failure("Could not read this file.")
        }
        val publication = services.publicationOpener
            .open(asset, allowUserInteraction = false)
            .getOrElse { return OpenResult.Failure("This book could not be opened.") }

        if (publication.isRestricted) {
            return OpenResult.Failure("This book is protected and can't be opened here.")
        }
        if (!publication.readingOrder.allAreHtml) {
            return OpenResult.Failure("Only reflowable EPUBs are supported.")
        }
        return OpenResult.Success(publication)
    }
}
