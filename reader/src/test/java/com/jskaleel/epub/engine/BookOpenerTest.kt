package com.jskaleel.epub.engine

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.EpubSource
import com.jskaleel.epub.data.FakeClock
import com.jskaleel.epub.data.db.EpubReaderDatabase
import com.jskaleel.epub.data.inMemoryDatabase
import com.jskaleel.epub.data.repository.DefaultLibraryRepository
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BookOpenerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: EpubReaderDatabase
    private lateinit var library: DefaultLibraryRepository
    private lateinit var opener: BookOpener

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        library = DefaultLibraryRepository(db, FakeClock())
        val assetRetriever = ReadiumModule.provideAssetRetriever(context)
        opener = BookOpener(
            context = context,
            sourceResolver = BookSourceResolver(context),
            assetRetriever = assetRetriever,
            publicationOpener = ReadiumModule.providePublicationOpener(context, assetRetriever),
            library = library,
        )
    }

    @After
    fun tearDown() = db.close()

    private fun fixture(): File {
        val file = tmp.newFile("book.epub")
        javaClass.getResourceAsStream("/epub/tamil_sample.epub")!!.use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        return file
    }

    /** The fixture with its `dc:title` removed, saved as [name], like a book stored under a generated name. */
    private fun untitledFixture(name: String): File {
        val out = tmp.newFile(name)
        ZipFile(fixture()).use { zip ->
            ZipOutputStream(out.outputStream()).use { zipOut ->
                for (entry in zip.entries()) {
                    var bytes = zip.getInputStream(entry).use { it.readBytes() }
                    if (entry.name.endsWith(".opf")) {
                        bytes = String(bytes).replace(Regex("<dc:title[^>]*>[^<]*</dc:title>"), "").toByteArray()
                    }
                    val copy = ZipEntry(entry.name).apply {
                        method = entry.method
                        if (method == ZipEntry.STORED) {
                            size = bytes.size.toLong()
                            crc = CRC32().apply { update(bytes) }.value
                        }
                    }
                    zipOut.putNextEntry(copy)
                    zipOut.write(bytes)
                    zipOut.closeEntry()
                }
            }
        }
        return out
    }

    @Test
    fun `a book with no title takes the host's title`() = runTest {
        val file = untitledFixture("0a1b2c3d.epub")
        val result = opener.open(EpubReaderConfig(EpubSource.FromFile(file.path), title = "Innal Itharkku Munnal"))

        val opened = (result as OpenBookResult.Success).book
        assertEquals("Innal Itharkku Munnal", opened.book.title)
        opened.close()
    }

    @Test
    fun `a book with no title keeps the host's title when it is opened again without one`() = runTest {
        val file = untitledFixture("0a1b2c3d.epub")
        val config = EpubReaderConfig(EpubSource.FromFile(file.path), bookId = "host-7")
        (opener.open(config.copy(title = "Innal Itharkku Munnal")) as OpenBookResult.Success).book.close()

        val reopened = (opener.open(config) as OpenBookResult.Success).book
        assertEquals("Innal Itharkku Munnal", reopened.book.title)
        reopened.close()
    }

    @Test
    fun `a book with no title anywhere is named after its file, without the extension`() = runTest {
        val file = untitledFixture("innal_itharkku_munnal.epub")
        val opened = (opener.open(EpubReaderConfig(EpubSource.FromFile(file.path))) as OpenBookResult.Success).book
        assertEquals("innal_itharkku_munnal", opened.book.title)
        opened.close()
    }

    @Test
    fun `the book's own title wins over the host's`() = runTest {
        val config = EpubReaderConfig(EpubSource.FromFile(fixture().path), title = "Something else")
        val opened = (opener.open(config) as OpenBookResult.Success).book
        assertEquals("Dheerkadharisi", opened.book.title)
        opened.close()
    }

    @Test
    fun `file titles drop only the epub extension`() {
        assertEquals("book", BookOpener.fileTitle("file:///data/books/book.epub"))
        assertEquals("book", BookOpener.fileTitle("file:///data/books/book.EPUB"))
        assertEquals("notes.txt", BookOpener.fileTitle("file:///notes.txt"))
        assertEquals(".epub", BookOpener.fileTitle("file:///.epub"))
    }

    @Test
    fun `opens a tamil epub, records it and detects tamil despite the en metadata`() = runTest {
        val result = opener.open(EpubReaderConfig(EpubSource.FromFile(fixture().path)))

        assertTrue("$result", result is OpenBookResult.Success)
        val opened = (result as OpenBookResult.Success).book
        assertEquals("ta", opened.book.language)
        assertEquals("Dheerkadharisi", opened.book.title)
        assertTrue(opened.tableOfContents.isNotEmpty())
        assertNotNull(library.getBook(opened.book.id))
        opened.close()
    }

    @Test
    fun `the host's book id is used when given`() = runTest {
        val result = opener.open(EpubReaderConfig(EpubSource.FromFile(fixture().path), bookId = "host-42"))
        val opened = (result as OpenBookResult.Success).book
        assertEquals("host-42", opened.book.id)
        opened.close()
    }

    @Test
    fun `a missing file is reported, not thrown`() = runTest {
        val result = opener.open(EpubReaderConfig(EpubSource.FromFile("/nope/missing.epub")))
        assertEquals(OpenBookResult.Failure(OpenBookError.NotFound), result)
    }

    @Test
    fun `garbage bytes are reported as a failure, not a crash`() = runTest {
        val junk = tmp.newFile("junk.epub").apply { writeBytes(ByteArray(2048) { it.toByte() }) }
        val result = opener.open(EpubReaderConfig(EpubSource.FromFile(junk.path)))
        assertTrue("$result", result is OpenBookResult.Failure)
    }

    @Test
    fun `a truncated zip is reported as a failure, not a crash`() = runTest {
        val full = fixture().readBytes()
        val truncated = tmp.newFile("truncated.epub").apply { writeBytes(full.copyOf(full.size / 3)) }
        val result = opener.open(EpubReaderConfig(EpubSource.FromFile(truncated.path)))
        assertTrue("$result", result is OpenBookResult.Failure)
    }

    @Test
    fun `stable ids are deterministic`() {
        assertEquals(BookOpener.stableId("uuid:1"), BookOpener.stableId("uuid:1"))
        assertEquals(24, BookOpener.stableId("x").length)
    }
}
