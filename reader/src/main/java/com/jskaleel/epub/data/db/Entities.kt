package com.jskaleel.epub.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.jskaleel.epub.model.HighlightColor

@Entity(tableName = "book")
internal data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String?,
    val source: String,
    val coverPath: String?,
    val language: String?,
    val lastLocatorJson: String?,
    val progression: Double,
    val addedAt: Long,
    val openedAt: Long?,
)

@Entity(
    tableName = "bookmark",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("bookId")],
)
internal data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: String,
    val locatorJson: String,
    val chapterTitle: String?,
    val excerpt: String,
    @ColumnInfo(defaultValue = "0") val progression: Double,
    val createdAt: Long,
)

@Entity(
    tableName = "highlight",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("bookId")],
)
internal data class HighlightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: String,
    val locatorJson: String,
    val color: HighlightColor,
    val text: String,
    val note: String?,
    val chapterTitle: String?,
    @ColumnInfo(defaultValue = "0") val progression: Double,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "recent_search",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("bookId")],
)
internal data class RecentSearchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: String,
    val query: String,
    val searchedAt: Long,
)
