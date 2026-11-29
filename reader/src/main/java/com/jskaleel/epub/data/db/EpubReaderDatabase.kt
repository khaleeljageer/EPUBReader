package com.jskaleel.epub.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.jskaleel.epub.model.HighlightColor

@Database(
    entities = [BookEntity::class, BookmarkEntity::class, HighlightEntity::class, RecentSearchEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
internal abstract class EpubReaderDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    abstract fun bookmarkDao(): BookmarkDao

    abstract fun highlightDao(): HighlightDao

    abstract fun recentSearchDao(): RecentSearchDao

    companion object {
        /** Prefixed so it can't clash with the host app's databases. Host apps back it up by this name. */
        const val NAME = "epub_reader.db"
    }
}

internal class Converters {
    @TypeConverter
    fun fromHighlightColor(color: HighlightColor): String = color.name

    /** Unknown values (from a newer version) fall back to yellow instead of crashing. */
    @TypeConverter
    fun toHighlightColor(value: String): HighlightColor =
        HighlightColor.entries.firstOrNull { it.name == value } ?: HighlightColor.YELLOW
}
