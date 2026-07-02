/*
 * The minimal set of Readium services this reader needs to open a reflowable EPUB.
 * Deliberately excludes contentProtections (LCP/DRM) — this is a minimal, non-DRM reader;
 * a publication requiring protection will surface as
 * OpenFailureReason.PROTECTED_PUBLICATION via [PublicationRepositoryImpl].
 *
 * Confirmed against readium-kotlin-toolkit 3.1.2:
 *   AssetRetriever(contentResolver, httpClient)
 *   PublicationOpener(DefaultPublicationParser(context, assetRetriever, httpClient, pdfFactory = null), contentProtections)
 */
package com.jskaleel.reader.data.engine

import android.content.Context
import org.readium.r2.shared.publication.services.PublicationOpener
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.shared.util.http.HttpClient
import org.readium.r2.streamer.parser.DefaultPublicationParser

/**
 * Owns the long-lived Readium service objects. One instance per process (see
 * di/ReadiumModule.kt, which provides this as a Hilt @Singleton).
 */
class ReadiumServices(context: Context) {

    val httpClient: HttpClient = DefaultHttpClient()

    val assetRetriever: AssetRetriever = AssetRetriever(
        contentResolver = context.contentResolver,
        httpClient = httpClient,
    )

    val publicationOpener: PublicationOpener = PublicationOpener(
        publicationParser = DefaultPublicationParser(
            context = context,
            httpClient = httpClient,
            assetRetriever = assetRetriever,
            pdfFactory = null, // this reader is EPUB-only
        ),
        contentProtections = emptyList(),
    )
}
