package com.jskaleel.reader.api

import android.net.Uri

/**
 * What the host provides to open a book. [uri] must be directly readable by Readium's
 * AssetRetriever — a content:// or file Uri. If the source is a bundled Android asset, copy
 * it to a cache file first with [EpubAssetCacheCopier.copyAssetToCache] and pass that Uri here.
 */
data class EpubReaderInput(
    val bookId: String,
    val uri: Uri,
    val config: EpubReaderConfig = EpubReaderConfig(),
)
