package com.jskaleel.epub.engine.tts

import com.jskaleel.epub.engine.ReadableBook
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.TtsSettings
import kotlinx.coroutines.flow.StateFlow

/** Reading the book aloud (feature 7). One session at a time; it keeps playing when the screen is off. */
internal interface ReadAloud {
    /** Null while nothing is being read. */
    val state: StateFlow<TtsState?>

    /**
     * Starts reading [book] at [from] (or where it is). Replaces any running session. With [playWhenReady] false the
     * session is ready but paused. With [closeWhenDone] the session owns [book] and closes it when it stops or another
     * book starts (listening without the reader screen, where no reader session owns the book).
     */
    suspend fun start(
        book: ReadableBook,
        from: BookLocation?,
        settings: TtsSettings,
        playWhenReady: Boolean = true,
        closeWhenDone: Boolean = false,
    )

    /** Whether the running session reads this very [book] instance (not just a book with the same id). */
    fun isReading(book: ReadableBook): Boolean

    fun play()

    fun pause()

    fun next()

    fun previous()

    /** Goes back [sentences] sentences ("back 30 s" in a car: the voice sets how long a sentence takes). */
    fun back(sentences: Int)

    /** Starts the next chapter (the next file of the book's reading order). Does nothing in the last one. */
    fun nextChapter()

    /** Restarts reading at [location] (a tapped sentence). */
    fun jumpTo(location: BookLocation)

    /**
     * Applies speed, pitch and voice. With [restartSentence] the sentence being spoken restarts so the change is
     * heard at once (CLAUDE.md §6.7); otherwise it applies from the next sentence.
     */
    fun apply(settings: TtsSettings, restartSentence: Boolean)

    /** The sentences of the chapter that contains [location], for the read-along text. */
    suspend fun chapterText(book: ReadableBook, location: BookLocation): List<ReadAlongParagraph>

    fun stop()
}
