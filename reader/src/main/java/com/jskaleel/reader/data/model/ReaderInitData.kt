package com.jskaleel.reader.data.model

import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import java.net.URL

data class ReaderInitData(
    val bookId: Long,
    val publication: Publication,
    val baseUrl: URL? = null,
    val initialLocation: Locator? = null
)