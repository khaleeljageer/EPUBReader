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
