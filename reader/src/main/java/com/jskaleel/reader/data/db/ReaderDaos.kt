package com.jskaleel.reader.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingPositionDao {
    @Query("SELECT * FROM reading_position WHERE bookId = :bookId LIMIT 1")
    suspend fun get(bookId: String): ReadingPositionEntity?

    @Query("SELECT * FROM reading_position WHERE bookId = :bookId LIMIT 1")
    fun observe(bookId: String): Flow<ReadingPositionEntity?>

    @Upsert
    suspend fun upsert(entity: ReadingPositionEntity)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmark WHERE bookId = :bookId ORDER BY createdAt DESC")
    fun observeAll(bookId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmark WHERE bookId = :bookId AND locatorJson = :locatorJson LIMIT 1")
    suspend fun findAt(bookId: String, locatorJson: String): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BookmarkEntity)

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun delete(id: String)

    /**
     * Atomic add-or-remove for the top-bar bookmark toggle. Runs the existence check and the
     * write inside a single Room transaction so a concurrent call (e.g. a fast double-tap)
     * can't read stale state between the check and the write — the race the plain
     * findAt()-then-insert()/delete() sequence was exposed to.
     *
     * Returns true if a bookmark now exists at [entity]'s locator, false if it was removed.
     */
    @Transaction
    suspend fun toggle(entity: BookmarkEntity): Boolean {
        val existing = findAt(entity.bookId, entity.locatorJson)
        return if (existing != null) {
            delete(existing.id)
            false
        } else {
            insert(entity)
            true
        }
    }
}

@Dao
interface HighlightDao {
    @Query("SELECT * FROM highlight WHERE bookId = :bookId ORDER BY createdAt DESC")
    fun observeAll(bookId: String): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlight WHERE id = :id LIMIT 1")
    suspend fun find(id: String): HighlightEntity?

    @Upsert
    suspend fun upsert(entity: HighlightEntity)

    @Query("DELETE FROM highlight WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface PreferencesDao {
    @Query("SELECT * FROM reader_preferences WHERE bookId = :bookId LIMIT 1")
    suspend fun get(bookId: String): PreferencesEntity?

    @Query("SELECT * FROM reader_preferences WHERE bookId = :bookId LIMIT 1")
    fun observe(bookId: String): Flow<PreferencesEntity?>

    @Upsert
    suspend fun upsert(entity: PreferencesEntity)

    @Delete
    suspend fun delete(entity: PreferencesEntity)
}
