package com.jskaleel.reader.utils.extensions

import org.readium.r2.shared.publication.Metadata

val Metadata.authorName: String
    get() =
        authors.firstOrNull()?.name ?: ""
