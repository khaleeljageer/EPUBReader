/*
 * Room entities. Enum-typed domain fields are stored as their String .name rather than via
 * a TypeConverter, keeping the schema self-explanatory in SQL and avoiding converter
 * indirection for what is, in every case, a small closed set of values.
 */
package com.jskaleel.reader.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "reading_position")
data class ReadingPositionEntity(
    @PrimaryKey val bookId: String,
    val locatorJson: String,
    val updatedAt: Long,
)

@Entity(
    tableName = "bookmark",
    indices = [Index(value = ["bookId"]), Index(value = ["bookId", "locatorJson"])],
)
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val locatorJson: String,
    val label: String,
    val createdAt: Long,
)

@Entity(
    tableName = "highlight",
    indices = [Index(value = ["bookId"])],
)
data class HighlightEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val locatorJson: String,
    val tint: Long,
    /** Name of [com.jskaleel.reader.domain.model.HighlightStyle]. */
    val style: String,
    val quote: String,
    val note: String?,
    val createdAt: Long,
)

@Entity(tableName = "reader_preferences")
data class PreferencesEntity(
    @PrimaryKey val bookId: String,
    /** Name of [com.jskaleel.reader.api.ReaderTheme]. */
    val theme: String,
    /** Name of [com.jskaleel.reader.api.ReaderFontFamily]. */
    val fontFamily: String,
    val fontSizePt: Int,
    /** Name of [com.jskaleel.reader.api.ReaderLineHeight]. */
    val lineHeight: String,
    /** Name of [com.jskaleel.reader.api.ReaderTextAlign]. */
    val textAlign: String,
    /** Name of [com.jskaleel.reader.api.ReaderMargin]. */
    val margin: String,
    val updatedAt: Long,
)
