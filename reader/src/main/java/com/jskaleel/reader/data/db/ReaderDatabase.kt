/*
 * The reader's private database. Its filename is namespaced ("reader_db") so it can never
 * collide with a table/db name already used by the host app.
 *
 * Schema changes after v1 ship: bump [version], add a Migration to MIGRATIONS below, and the
 * exported schema JSON (room.schemaLocation = "$projectDir/schemas", set in build.gradle.kts)
 * gives you the before/after to write the migration against.
 */
package com.jskaleel.reader.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(
    entities = [
        ReadingPositionEntity::class,
        BookmarkEntity::class,
        HighlightEntity::class,
        PreferencesEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class ReaderDatabase : RoomDatabase() {
    abstract fun readingPositionDao(): ReadingPositionDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun highlightDao(): HighlightDao
    abstract fun preferencesDao(): PreferencesDao

    companion object {
        const val DATABASE_NAME = "reader_db"

        /** Empty for v1. Append Migration(1, 2) etc. here as the schema evolves. */
        val MIGRATIONS: Array<Migration> = emptyArray()
    }
}
