package com.jskaleel.epub.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
internal interface BookDao {
    /** Most recently opened first; never-opened books last, newest import first. */
    @Query("SELECT * FROM book ORDER BY openedAt IS NULL, openedAt DESC, addedAt DESC")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM book WHERE id = :id")
    fun observe(id: String): Flow<BookEntity?>

    @Query("SELECT * FROM book WHERE id = :id")
    suspend fun get(id: String): BookEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(book: BookEntity): Long

    @Query(
        "UPDATE book SET title = :title, author = :author, source = :source, coverPath = :coverPath, " +
            "language = :language WHERE id = :id",
    )
    suspend fun updateMetadata(
        id: String,
        title: String,
        author: String?,
        source: String,
        coverPath: String?,
        language: String?,
    )

    @Query("UPDATE book SET openedAt = :openedAt WHERE id = :id")
    suspend fun markOpened(id: String, openedAt: Long)

    @Query("UPDATE book SET lastLocatorJson = :locatorJson, progression = :progression WHERE id = :id")
    suspend fun updatePosition(id: String, locatorJson: String, progression: Double)

    @Query("DELETE FROM book WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
internal interface BookmarkDao {
    @Query("SELECT * FROM bookmark WHERE bookId = :bookId ORDER BY progression, createdAt")
    fun observe(bookId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmark WHERE id = :id")
    suspend fun get(id: Long): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
internal interface HighlightDao {
    @Query("SELECT * FROM highlight WHERE bookId = :bookId ORDER BY progression, createdAt")
    fun observe(bookId: String): Flow<List<HighlightEntity>>

    @Query(
        "SELECT * FROM highlight WHERE bookId = :bookId AND note IS NOT NULL AND TRIM(note) != '' " +
            "ORDER BY progression, createdAt",
    )
    fun observeWithNotes(bookId: String): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlight WHERE id = :id")
    suspend fun get(id: Long): HighlightEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(highlight: HighlightEntity): Long

    @Update
    suspend fun update(highlight: HighlightEntity)

    @Query("DELETE FROM highlight WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
internal interface RecentSearchDao {
    @Query("SELECT * FROM recent_search WHERE bookId = :bookId ORDER BY searchedAt DESC, id DESC LIMIT :limit")
    fun observe(bookId: String, limit: Int): Flow<List<RecentSearchEntity>>

    @Insert
    suspend fun insert(search: RecentSearchEntity): Long

    @Query("DELETE FROM recent_search WHERE bookId = :bookId AND `query` = :query")
    suspend fun deleteQuery(bookId: String, query: String)

    /** Keeps only the newest [keep] searches of a book. */
    @Query(
        "DELETE FROM recent_search WHERE bookId = :bookId AND id NOT IN " +
            "(SELECT id FROM recent_search WHERE bookId = :bookId ORDER BY searchedAt DESC, id DESC LIMIT :keep)",
    )
    suspend fun trim(bookId: String, keep: Int)

    @Query("DELETE FROM recent_search WHERE bookId = :bookId")
    suspend fun clear(bookId: String)
}
