/*
 * Minimal Readium service holder. Compared to the test-app's Readium.kt this drops LCP,
 * content protections, the PDF parser, and cover storage. It is just enough to open an
 * unprotected EPUB from a file/Uri and hand back a Publication.
 *
 * Confirmed against readium-kotlin-toolkit 3.1.2.
 */
package com.jskaleel.reader.engine

import android.content.Context
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser

internal class ReadiumServices(context: Context) {

    private val appContext = context.applicationContext
    private val httpClient = DefaultHttpClient()

    val assetRetriever = AssetRetriever(appContext.contentResolver, httpClient)

    val publicationOpener = PublicationOpener(
        publicationParser = DefaultPublicationParser(
            appContext,
            assetRetriever = assetRetriever,
            httpClient = httpClient,
            pdfFactory = null,
        ),
        // No LCP / content protections in the minimal reader.
        contentProtections = emptyList(),
    )
}
