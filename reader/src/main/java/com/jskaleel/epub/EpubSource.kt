package com.jskaleel.epub

import android.net.Uri
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/** Where the reader loads an EPUB from. */
public sealed interface EpubSource : Parcelable {
    /** A `content://` (Storage Access Framework) or `file://` URI. */
    @Parcelize
    public data class FromUri(val uri: Uri) : EpubSource

    /** A file in the host app's `assets/` folder, for example `"books/sample.epub"`. */
    @Parcelize
    public data class FromAsset(val assetPath: String) : EpubSource

    /** An absolute path to a file the host app can read. */
    @Parcelize
    public data class FromFile(val path: String) : EpubSource
}
