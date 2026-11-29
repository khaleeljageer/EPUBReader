package com.jskaleel.epub.engine

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.jskaleel.epub.EpubImportError
import com.jskaleel.epub.EpubImportResult
import com.jskaleel.epub.EpubSource
import com.jskaleel.epub.data.FakeClock
import com.jskaleel.epub.data.db.EpubReaderDatabase
import com.jskaleel.epub.data.inMemoryDatabase
import com.jskaleel.epub.data.repository.DefaultLibraryRepository
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DefaultEpubLibraryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: EpubReaderDatabase
    private lateinit var library: DefaultEpubLibrary
    private val resolver = BookSourceResolver(context)

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        val repository = DefaultLibraryRepository(db, FakeClock())
        val assetRetriever = ReadiumModule.provideAssetRetriever(context)
        val opener = BookOpener(
            context = context,
            sourceResolver = resolver,
            assetRetriever = assetRetriever,
            publicationOpener = ReadiumModule.providePublicationOpener(context, assetRetriever),
            library = repository,
        )
        library = DefaultEpubLibrary(context, repository, opener, resolver)
    }

    @After
    fun tearDown() = db.close()

    private fun fixture(name: String = "book.epub"): File {
        val file = tmp.newFile(name)
        javaClass.getResourceAsStream("/epub/tamil_sample.epub")!!.use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        return file
    }

    @Test
    fun `importing lists the book with its metadata, and importing again doesn't duplicate it`() = runTest {
        val first = library.import(Uri.fromFile(fixture("a.epub")))
        val second = library.import(Uri.fromFile(fixture("b.epub")))

        assertTrue(first is EpubImportResult.Success)
        val book = (first as EpubImportResult.Success).book
        assertEquals("Dheerkadharisi", book.title)
        assertEquals("ta", book.language)
        assertEquals(book.id, (second as EpubImportResult.Success).book.id)
        assertEquals(1, library.books.first().size)
    }

    @Test
    fun `broken files are reported`() = runTest {
        val junk = tmp.newFile("junk.epub").apply { writeBytes(ByteArray(1024) { 7 }) }
        val result = library.import(Uri.fromFile(junk))
        assertTrue("$result", result is EpubImportResult.Failure)
        val missing = library.import(Uri.fromFile(File(tmp.root, "missing.epub")))
        assertEquals(EpubImportResult.Failure(EpubImportError.NOT_FOUND), missing)
    }

    @Test
    fun `sources round-trip so a library book reopens from where it came from`() {
        val sources = listOf(
            EpubSource.FromAsset("books/sample.epub"),
            EpubSource.FromFile("/data/books/a.epub"),
            EpubSource.FromUri(Uri.parse("content://com.android.providers.downloads.documents/document/42")),
        )
        sources.forEach { assertEquals(it, resolver.parse(resolver.describe(it))) }
    }

    @Test
    fun `deleting removes the book`() = runTest {
        val book = (library.import(Uri.fromFile(fixture())) as EpubImportResult.Success).book
        library.delete(book.id)
        assertTrue(library.books.first().isEmpty())
    }
}
