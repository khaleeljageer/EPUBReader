/*
 * android.net.Uri is used here deliberately rather than an abstracted "source" String — it's
 * the idiomatic, unavoidable vocabulary for referencing on-device content in Android (the same
 * pragmatic call already made for android.app.Application-based Hilt scoping). It carries no
 * UI-framework or navigator dependency, unlike Fragment/View types, which this interface never
 * references.
 *
 * IMPORTANT — asset:// Uris: Readium's AssetRetriever cannot read asset:// paths directly. If
 * the host bundles the EPUB as an Android asset, it must copy it to a cache file first (see
 * api/EpubAssetCacheCopier) and pass THAT Uri here. Content ("content://") and file Uris work
 * directly.
 */
package com.jskaleel.reader.domain.repository

import android.net.Uri
import com.jskaleel.reader.domain.model.OpenPublicationResult

interface PublicationRepository {

    suspend fun open(source: Uri): OpenPublicationResult
}
