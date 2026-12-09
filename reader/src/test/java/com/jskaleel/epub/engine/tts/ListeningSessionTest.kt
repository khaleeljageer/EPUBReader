package com.jskaleel.epub.engine.tts

import android.net.Uri
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaConstants
import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.EpubSource
import com.jskaleel.epub.ListenItem
import com.jskaleel.epub.engine.ReadableBook
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.TtsSettings
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class ListeningSessionTest {
    private class RecordingReadAloud : ReadAloud {
        override val state = MutableStateFlow<TtsState?>(null)
        val calls = mutableListOf<String>()

        override suspend fun start(
            book: ReadableBook,
            from: BookLocation?,
            settings: TtsSettings,
            playWhenReady: Boolean,
            closeWhenDone: Boolean,
        ) = Unit

        override fun isReading(book: ReadableBook) = false

        override fun play() {
            calls += "play"
        }

        override fun pause() {
            calls += "pause"
        }

        override fun next() {
            calls += "next"
        }

        override fun previous() {
            calls += "previous"
        }

        override fun back(sentences: Int) {
            calls += "back $sentences"
        }

        override fun nextChapter() {
            calls += "nextChapter"
        }

        override fun jumpTo(location: BookLocation) = Unit

        override fun apply(settings: TtsSettings, restartSentence: Boolean) = Unit

        override suspend fun chapterText(book: ReadableBook, location: BookLocation) = emptyList<ReadAlongParagraph>()

        override fun stop() = Unit
    }

    /** Stands in for Readium's player: one item, play/pause only. */
    private class ReadiumLikePlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        override fun getState(): State = State.Builder()
            .setAvailableCommands(Player.Commands.Builder().addAll(COMMAND_PLAY_PAUSE, COMMAND_GET_METADATA).build())
            .setPlaylist(
                listOf(
                    MediaItemData.Builder("uid")
                        .setMediaItem(
                            MediaItem.Builder().setMediaMetadata(
                                MediaMetadata.Builder().setTitle("பொன்னியின் செல்வன்").setArtist("கல்கி").build(),
                            ).build(),
                        )
                        .build(),
                ),
            )
            .build()
    }

    private val readAloud = RecordingReadAloud()
    private val player = SessionPlayer(ReadiumLikePlayer(), readAloud, bookId = "fte-1000")

    @Test
    fun `previous and next move by one sentence`() {
        assertTrue(player.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT))
        assertTrue(player.availableCommands.contains(Player.COMMAND_SEEK_TO_PREVIOUS))
        player.seekToNext()
        player.seekToPrevious()
        player.seekToNextMediaItem()
        assertEquals(listOf("next", "previous", "next"), readAloud.calls)
    }

    @Test
    fun `the current item is the book, with author and chapter as subtitle`() {
        assertEquals("கல்கி", player.mediaMetadata.subtitle.toString())
        player.onChapter("அத்தியாயம் 12")
        val item = player.currentMediaItem!!
        assertEquals("fte-1000", item.mediaId)
        assertEquals("பொன்னியின் செல்வன்", item.mediaMetadata.title.toString())
        assertEquals("கல்கி · அத்தியாயம் 12", item.mediaMetadata.subtitle.toString())
        // Cars show display title + subtitle only when a display title is set.
        assertEquals("பொன்னியின் செல்வன்", item.mediaMetadata.displayTitle.toString())
    }

    @Test
    fun `the host cover fills in when the EPUB has none`() {
        val seen = mutableListOf<Uri?>()
        player.addListener(
            object : Player.Listener {
                override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                    seen += mediaMetadata.artworkUri
                }
            },
        )
        val cover = Uri.parse("content://app.carcovers/cover/fte-1000")
        player.onArtwork(cover)
        assertEquals(cover, player.mediaMetadata.artworkUri)
        assertEquals(
            cover,
            player.currentTimeline.getWindow(
                0,
                androidx.media3.common.Timeline.Window(),
            ).mediaItem.mediaMetadata.artworkUri,
        )
        assertEquals(listOf<Uri?>(cover), seen)
    }

    @Test
    fun `controllers reading the timeline see the book too`() {
        player.onChapter("அத்தியாயம் 3")
        val window = player.currentTimeline.getWindow(0, androidx.media3.common.Timeline.Window())
        assertEquals("fte-1000", window.mediaItem.mediaId)
        assertEquals("கல்கி · அத்தியாயம் 3", window.mediaItem.mediaMetadata.subtitle.toString())
    }

    @Test
    fun `a chapter change tells the session`() {
        val seen = mutableListOf<CharSequence?>()
        player.addListener(
            object : Player.Listener {
                override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                    seen += mediaMetadata.subtitle
                }
            },
        )
        player.onChapter("ஒன்று")
        player.onChapter("ஒன்று")
        player.onChapter(null)
        assertEquals(listOf<CharSequence?>("கல்கி · ஒன்று", "கல்கி"), seen.map { it?.toString() })
    }

    @Test
    fun `setting items is ignored because the callback already started the book`() {
        player.setMediaItems(mutableListOf(MediaItem.Builder().setMediaId("other").build()))
        assertEquals("fte-1000", player.currentMediaItem!!.mediaId)
        assertTrue(readAloud.calls.isEmpty())
    }

    @Test
    fun `the idle player accepts a book and play`() {
        val idle = IdlePlayer()
        assertTrue(idle.isCommandAvailable(Player.COMMAND_SET_MEDIA_ITEM))
        assertTrue(idle.isCommandAvailable(Player.COMMAND_PLAY_PAUSE))
        assertEquals(Player.STATE_IDLE, idle.playbackState)
        assertNull(idle.currentMediaItem)
        idle.release()
    }

    @Test
    fun `pages of a list`() {
        val list = (1..5).toList()
        assertEquals(listOf(1, 2), list.page(0, 2))
        assertEquals(listOf(5), list.page(2, 2))
        assertEquals(emptyList<Int>(), list.page(3, 2))
        assertEquals(emptyList<Int>(), list.page(-1, 2))
        assertEquals(emptyList<Int>(), list.page(0, 0))
        assertEquals(list, list.page(0, Int.MAX_VALUE))
    }

    @Test
    fun `completion status follows progress`() {
        fun status(p: Double?) = completionExtras(p).getInt(MediaConstants.EXTRAS_KEY_COMPLETION_STATUS)
        assertEquals(MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_NOT_PLAYED, status(null))
        assertEquals(MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_NOT_PLAYED, status(0.0))
        assertEquals(MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_PARTIALLY_PLAYED, status(0.62))
        assertEquals(
            0.62,
            completionExtras(0.62).getDouble(MediaConstants.EXTRAS_KEY_COMPLETION_PERCENTAGE),
            0.0,
        )
        assertEquals(MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_FULLY_PLAYED, status(0.995))
    }

    @Test
    fun `books play, folders browse, messages do neither`() {
        val config = EpubReaderConfig(EpubSource.FromFile("/books/a.epub"), bookId = "fte-1")
        val cover = Uri.parse("content://app.covers/fte-1")
        val book = bookItem(ListenItem.Book(config, "தலைப்பு", "ஆசிரியர்", cover), progression = 0.5)
        assertEquals("fte-1", book.mediaId)
        assertTrue(book.mediaMetadata.isPlayable!!)
        assertFalse(book.mediaMetadata.isBrowsable!!)
        assertEquals(cover, book.mediaMetadata.artworkUri)
        assertEquals(MediaMetadata.MEDIA_TYPE_AUDIO_BOOK, book.mediaMetadata.mediaType)

        val folder = folderItem(ListenItem.Folder("continue", "தொடர்ந்து கேட்க", ListenItem.Style.GRID))
        assertTrue(folder.mediaMetadata.isBrowsable!!)
        assertFalse(folder.mediaMetadata.isPlayable!!)
        assertEquals(
            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
            folder.mediaMetadata.extras!!.getInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE),
        )

        val message = messageItem(ListenItem.Message("empty", "Download books on your phone"))
        assertFalse(message.mediaMetadata.isPlayable!!)
        assertFalse(message.mediaMetadata.isBrowsable!!)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a book needs an id`() {
        ListenItem.Book(EpubReaderConfig(EpubSource.FromFile("/a.epub")), "t", null)
    }
}
