package com.jskaleel.epub.engine.tts

import android.net.Uri
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Readium's TTS player as the media session shows it:
 * - previous/next go one sentence back or forward (Readium's player has no skip commands);
 * - the current item has the book id as its media id, and "author · chapter" as its subtitle;
 * - setting media items is accepted and ignored: the session's callback has already started the chosen book, and
 *   this player is that book.
 */
@OptIn(UnstableApi::class)
internal class SessionPlayer(player: Player, private val readAloud: ReadAloud, val bookId: String) :
    ForwardingPlayer(player) {
    private val listeners = mutableListOf<Player.Listener>()
    private var chapterTitle: String? = null
    private var artworkUri: Uri? = null

    /**
     * The host's cover for the book, used when the EPUB has none of its own (catalogue books often don't): Readium
     * takes the cover from the publication only.
     */
    fun onArtwork(uri: Uri?) {
        if (uri == artworkUri) return
        artworkUri = uri
        notifyMetadataChanged()
    }

    /** Updates the subtitle when the chapter being read changes. */
    fun onChapter(title: String?) {
        if (title == chapterTitle) return
        chapterTitle = title
        notifyMetadataChanged()
    }

    private fun notifyMetadataChanged() {
        val metadata = mediaMetadata
        val timeline = currentTimeline
        listeners.toList().forEach {
            it.onTimelineChanged(timeline, TIMELINE_CHANGE_REASON_SOURCE_UPDATE)
            it.onMediaMetadataChanged(metadata)
        }
    }

    override fun addListener(listener: Player.Listener) {
        super.addListener(listener)
        listeners += listener
    }

    override fun removeListener(listener: Player.Listener) {
        super.removeListener(listener)
        listeners -= listener
    }

    override fun getAvailableCommands(): Player.Commands =
        super.getAvailableCommands().buildUpon().addAll(*EXTRA_COMMANDS).build()

    override fun isCommandAvailable(command: Int): Boolean =
        command in EXTRA_COMMANDS || super.isCommandAvailable(command)

    override fun hasNextMediaItem(): Boolean = true

    override fun hasPreviousMediaItem(): Boolean = true

    override fun seekToNext() = readAloud.next()

    override fun seekToNextMediaItem() = readAloud.next()

    override fun seekToPrevious() = readAloud.previous()

    override fun seekToPreviousMediaItem() = readAloud.previous()

    override fun setMediaItem(mediaItem: MediaItem) = Unit

    override fun setMediaItem(mediaItem: MediaItem, resetPosition: Boolean) = Unit

    override fun setMediaItem(mediaItem: MediaItem, startPositionMs: Long) = Unit

    override fun setMediaItems(mediaItems: MutableList<MediaItem>) = Unit

    override fun setMediaItems(mediaItems: MutableList<MediaItem>, resetPosition: Boolean) = Unit

    override fun setMediaItems(mediaItems: MutableList<MediaItem>, startIndex: Int, startPositionMs: Long) = Unit

    override fun getMediaMetadata(): MediaMetadata = withSubtitle(super.getMediaMetadata())

    override fun getCurrentMediaItem(): MediaItem? = super.getCurrentMediaItem()?.asBook()

    /** Controllers read the current item from the timeline, so its item is the book too. */
    override fun getCurrentTimeline(): Timeline = super.getCurrentTimeline().let {
        if (it.isEmpty) it else BookTimeline(it)
    }

    private fun MediaItem.asBook(): MediaItem =
        buildUpon().setMediaId(bookId).setMediaMetadata(withSubtitle(mediaMetadata)).build()

    /** Readium's timeline with its item replaced by [asBook]. */
    private inner class BookTimeline(private val base: Timeline) : Timeline() {
        override fun getWindowCount(): Int = base.windowCount

        override fun getWindow(windowIndex: Int, window: Window, defaultPositionProjectionUs: Long): Window {
            base.getWindow(windowIndex, window, defaultPositionProjectionUs)
            window.mediaItem = window.mediaItem.asBook()
            return window
        }

        override fun getPeriodCount(): Int = base.periodCount

        override fun getPeriod(periodIndex: Int, period: Period, setIds: Boolean): Period =
            base.getPeriod(periodIndex, period, setIds)

        override fun getIndexOfPeriod(uid: Any): Int = base.getIndexOfPeriod(uid)

        override fun getUidOfPeriod(periodIndex: Int): Any = base.getUidOfPeriod(periodIndex)
    }

    private fun withSubtitle(metadata: MediaMetadata): MediaMetadata {
        val subtitle = listOfNotNull(metadata.artist?.toString(), chapterTitle).joinToString(" · ")
        // A display title makes Media3 show this subtitle on cars (legacy controllers); without one, Android Auto
        // shows title and artist, and the chapter never appears.
        val builder = metadata.buildUpon()
            .setDisplayTitle(metadata.displayTitle ?: metadata.title)
            .setSubtitle(subtitle.takeIf { it.isNotEmpty() })
        if (metadata.artworkData == null && metadata.artworkUri == null) builder.setArtworkUri(artworkUri)
        return builder.build()
    }

    private companion object {
        val EXTRA_COMMANDS = intArrayOf(
            COMMAND_SEEK_TO_NEXT,
            COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            COMMAND_SEEK_TO_PREVIOUS,
            COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            COMMAND_SET_MEDIA_ITEM,
            COMMAND_PREPARE,
        )
    }
}

/**
 * The session's player while nothing is being read. It accepts "play this book" (handled by the session callback,
 * which then swaps in a [SessionPlayer]) and "play" with nothing loaded, which makes Media3 ask the callback to
 * resume the last book.
 */
@OptIn(UnstableApi::class)
internal class IdlePlayer(looper: Looper = Looper.getMainLooper()) : SimpleBasePlayer(looper) {
    override fun getState(): State = State.Builder()
        .setAvailableCommands(
            Player.Commands.Builder().addAll(
                COMMAND_PLAY_PAUSE,
                COMMAND_PREPARE,
                COMMAND_SET_MEDIA_ITEM,
                COMMAND_CHANGE_MEDIA_ITEMS,
                COMMAND_GET_CURRENT_MEDIA_ITEM,
                COMMAND_GET_TIMELINE,
                COMMAND_GET_METADATA,
            ).build(),
        )
        .setPlaybackState(STATE_IDLE)
        .build()

    override fun handleSetMediaItems(
        mediaItems: MutableList<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<*> = Futures.immediateVoidFuture()

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> = Futures.immediateVoidFuture()

    override fun handlePrepare(): ListenableFuture<*> = Futures.immediateVoidFuture()

    override fun handleStop(): ListenableFuture<*> = Futures.immediateVoidFuture()

    override fun handleRelease(): ListenableFuture<*> = Futures.immediateVoidFuture()
}
