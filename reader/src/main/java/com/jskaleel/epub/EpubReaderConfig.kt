package com.jskaleel.epub

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * What to open and how.
 *
 * @param source the EPUB to open.
 * @param bookId a stable id the host app uses for this book. Bookmarks, highlights, notes and the reading
 *   position are stored under it. When null, the reader derives one from the book's identifier.
 * @param title the title to show when the EPUB has none (no `dc:title`), such as the name of the file the user
 *   picked. The book's own title always wins. When both are missing, the reader keeps the title it stored for this
 *   book before, or else uses the file name without `.epub`.
 */
@Parcelize
public data class EpubReaderConfig(val source: EpubSource, val bookId: String? = null, val title: String? = null) :
    Parcelable
