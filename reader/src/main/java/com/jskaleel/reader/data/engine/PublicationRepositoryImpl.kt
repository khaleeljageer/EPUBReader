/*
 * Bridges android.net.Uri -> Readium Asset -> Publication, then collapses every Readium
 * failure shape into the domain's [OpenPublicationResult] so nothing above this layer needs
 * to know Readium's error types.
 *
 * Confirmed against readium-kotlin-toolkit 3.1.2:
 *   assetRetriever.retrieve(url): Try<Asset, AssetRetriever.RetrieveError>
 *   publicationOpener.open(asset, allowUserInteraction): Try<Publication, PublicationOpener.OpenError>
 */
package com.jskaleel.reader.data.engine

import android.net.Uri
import com.jskaleel.reader.di.IoDispatcher
import com.jskaleel.reader.domain.model.OpenFailureReason
import com.jskaleel.reader.domain.model.OpenPublicationResult
import com.jskaleel.reader.domain.repository.PublicationRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.getOrElse
import javax.inject.Inject

class PublicationRepositoryImpl @Inject constructor(
    private val services: ReadiumServices,
    @IoDispatcher private val io: CoroutineDispatcher,
) : PublicationRepository {

    override suspend fun open(source: Uri): OpenPublicationResult = withContext(io) {
        val url = AbsoluteUrl(source.toString())
            ?: return@withContext OpenPublicationResult.Failure(
                reason = OpenFailureReason.SOURCE_UNREADABLE,
                message = "\"$source\" is not a resolvable URL. If this is a bundled asset, " +
                        "copy it to a cache file first (see EpubAssetCacheCopier).",
            )

        val assetResult = services.assetRetriever.retrieve(url)
        val asset = assetResult.getOrElse {
            return@withContext OpenPublicationResult.Failure(
                reason = OpenFailureReason.SOURCE_UNREADABLE,
                message = it.toString(),
            )
        }

        val publicationResult = services.publicationOpener.open(asset, allowUserInteraction = false)
        val publication = publicationResult.getOrElse { error ->
            asset.close()
            val reason = if (error.toString().contains("protect", ignoreCase = true)) {
                OpenFailureReason.PROTECTED_PUBLICATION
            } else {
                OpenFailureReason.OPEN_FAILED
            }
            return@withContext OpenPublicationResult.Failure(
                reason = reason,
                message = error.toString()
            )
        }

        if (publication.metadata.title.isNullOrBlank() && publication.readingOrder.isEmpty()) {
            publication.close()
            return@withContext OpenPublicationResult.Failure(
                reason = OpenFailureReason.UNSUPPORTED_FORMAT,
                message = "The file was opened but contains no readable content.",
            )
        }

        OpenPublicationResult.Success(publication)
    }
}
