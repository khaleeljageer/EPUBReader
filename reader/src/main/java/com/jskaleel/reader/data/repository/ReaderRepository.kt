package com.jskaleel.reader.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.jskaleel.reader.data.db.BooksDao
import com.jskaleel.reader.domain.model.Book
import com.jskaleel.reader.utils.extensions.authorName
import com.jskaleel.reader.utils.extensions.copyToTempFile
import com.jskaleel.reader.utils.extensions.moveTo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.joda.time.DateTime
import org.readium.r2.shared.extensions.mediaType
import org.readium.r2.shared.extensions.tryOrNull
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.asset.FileAsset
import org.readium.r2.shared.publication.services.cover
import org.readium.r2.shared.util.mediatype.MediaType
import org.readium.r2.streamer.Streamer
import org.readium.r2.streamer.server.Server
import java.io.File
import java.io.FileOutputStream
import java.util.*
import javax.inject.Inject

/**
 * Created by Khaleel Jageer on 28/11/22.
 */
class ReaderRepository @Inject constructor(
    private val context: Context,
    private val server: Server,
    private val streamer: Streamer,
    private val booksDao: BooksDao
) {
    private val rootDir = context.filesDir.path + "/"

    private suspend fun importBook(source: File) {
        val sourceMediaType = source.mediaType()
        val publicationAsset = FileAsset(source, sourceMediaType)
        val mediaType = publicationAsset.mediaType()
        val fileName = "${UUID.randomUUID()}.${mediaType.fileExtension}"
        val libraryAsset = FileAsset(File(rootDir + fileName), mediaType)

        try {
            publicationAsset.file.moveTo(libraryAsset.file)
        } catch (e: Exception) {
            tryOrNull { publicationAsset.file.delete() }
            return
        }

        streamer.open(libraryAsset, allowUserInteraction = false)
            .onSuccess { publication ->
                addBookToDatabase(libraryAsset.file.path, libraryAsset.mediaType(), publication)
                    .let { id ->
                        storeCoverImage(publication = publication, imageName = id.toString())
                    }
            }
            .onFailure {
                tryOrNull { libraryAsset.file.delete() }
            }
    }

    private suspend fun addBookToDatabase(
        href: String,
        mediaType: MediaType,
        publication: Publication
    ): Long {
        val book = Book(
            creation = DateTime().toDate().time,
            title = publication.metadata.title,
            author = publication.metadata.authorName,
            href = href,
            identifier = publication.metadata.identifier ?: "",
            type = mediaType.toString(),
            progression = "{}"
        )
        return booksDao.insertBook(book)
    }

    private suspend fun storeCoverImage(publication: Publication, imageName: String) {
        val coverImageDir = File("${rootDir}covers/")
        if (!coverImageDir.exists()) {
            coverImageDir.mkdirs()
        }
        val coverImageFile = File("${rootDir}covers/${imageName}.png")

        val bitmap: Bitmap? = publication.cover()

        val resized = bitmap?.let { Bitmap.createScaledBitmap(it, 120, 200, true) }
        val fos = withContext(Dispatchers.IO) {
            FileOutputStream(coverImageFile)
        }
        resized?.compress(Bitmap.CompressFormat.PNG, 80, fos)
        withContext(Dispatchers.IO) {
            fos.flush()
            fos.close()
        }
    }

    suspend fun copyFromAsset(path: String) {
        val dir = File(rootDir)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val file = context.assets.open("books/$path").copyToTempFile(rootDir)
        if (file != null)
            importBook(file)
    }

    suspend fun copyFromStorage(path: String) {
        Uri.parse(path).copyToTempFile(context, rootDir)
            ?.let {
                importBook(it)
            }
    }
}