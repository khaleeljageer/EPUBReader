package com.jskaleel.epub

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * What to open and how.
 *
 * @param source the EPUB to open.
 * @param bookId a stable id the host app uses for this book. Bookmarks, highlights, notes and the reading
 *   position are stored under it. When null, the reader derives one from the book's identifier.
 */
@Parcelize
public data class EpubReaderConfig(val source: EpubSource, val bookId: String? = null) : Parcelable
