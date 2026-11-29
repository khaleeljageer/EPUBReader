package com.jskaleel.epub.data.db

import com.jskaleel.epub.model.Book
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.Bookmark
import com.jskaleel.epub.model.Highlight

internal fun BookEntity.toModel() = Book(
    id = id,
    title = title,
    author = author,
    source = source,
    coverPath = coverPath,
    language = language,
    lastLocation = lastLocatorJson?.let(::BookLocation),
    progression = progression,
    addedAt = addedAt,
    openedAt = openedAt,
)

internal fun BookmarkEntity.toModel() = Bookmark(
    id = id,
    bookId = bookId,
    location = BookLocation(locatorJson),
    chapterTitle = chapterTitle,
    excerpt = excerpt,
    progression = progression,
    createdAt = createdAt,
)

internal fun Bookmark.toEntity() = BookmarkEntity(
    id = id,
    bookId = bookId,
    locatorJson = location.json,
    chapterTitle = chapterTitle,
    excerpt = excerpt,
    progression = progression,
    createdAt = createdAt,
)

internal fun HighlightEntity.toModel() = Highlight(
    id = id,
    bookId = bookId,
    location = BookLocation(locatorJson),
    color = color,
    text = text,
    note = note,
    chapterTitle = chapterTitle,
    progression = progression,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal fun Highlight.toEntity() = HighlightEntity(
    id = id,
    bookId = bookId,
    locatorJson = location.json,
    color = color,
    text = text,
    note = note,
    chapterTitle = chapterTitle,
    progression = progression,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
