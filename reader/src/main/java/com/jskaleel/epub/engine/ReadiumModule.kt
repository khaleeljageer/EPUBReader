package com.jskaleel.epub.engine

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser

/**
 * Readium singletons. The reader only opens local files and content URIs; the HTTP client is required by the
 * API but never used (the reader's only network call is the dictionary). No content protections: DRM is out of scope.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ReadiumModule {
    @Provides
    @Singleton
    fun provideAssetRetriever(@ApplicationContext context: Context): AssetRetriever =
        AssetRetriever(context.contentResolver, DefaultHttpClient())

    @Provides
    @Singleton
    fun providePublicationOpener(
        @ApplicationContext context: Context,
        assetRetriever: AssetRetriever,
    ): PublicationOpener = PublicationOpener(
        publicationParser = DefaultPublicationParser(
            context = context,
            httpClient = DefaultHttpClient(),
            assetRetriever = assetRetriever,
            pdfFactory = null,
        ),
        contentProtections = emptyList(),
    )
}
