package com.jskaleel.epub.engine.tts

import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps read-aloud going with the screen off and shows the media notification and lock-screen controls
 * (play/pause, previous/next sentence, back, next chapter). Publishes [TtsController.player] as a Media3 session.
 *
 * It is a library service, so cars (Android Auto) and other media browsers can list the host's books through its
 * [com.jskaleel.epub.EpubListeningCatalog] and start one without the reader screen. While nothing is read, the session
 * holds an [IdlePlayer].
 */
@OptIn(UnstableApi::class)
@AndroidEntryPoint
internal class ReaderMediaService : MediaLibraryService() {
    @Inject
    lateinit var tts: TtsController

    @Inject
    lateinit var callback: ListeningSessionCallback

    private val scope = MainScope()
    private val idlePlayer = IdlePlayer()
    private var session: MediaLibrarySession? = null

    override fun onCreate() {
        super.onCreate()
        session = MediaLibrarySession.Builder(this, idlePlayer, callback)
            .setId(SESSION_ID)
            .setMediaButtonPreferences(callback.mediaButtons())
            .build()
        callback.attachPlayer = ::syncPlayer
        scope.launch { tts.player.collect { syncPlayer() } }
        scope.launch {
            tts.state.collect { state -> (session?.player as? SessionPlayer)?.onChapter(state?.chapterTitle) }
        }
    }

    /** Puts the player of the book being read into the session, or the idle player when nothing is read. */
    private fun syncPlayer() {
        val session = session ?: return
        val player = tts.player.value
        val bookId = tts.state.value?.bookId
        val current = session.player
        if (player == null || bookId == null) {
            if (current !== idlePlayer) {
                session.player = idlePlayer
                // Stays alive while a car is connected (bound); otherwise there is nothing left to do.
                stopSelf()
            }
            return
        }
        if (current is SessionPlayer && current.wrappedPlayer === player) return
        val sessionPlayer = SessionPlayer(player, tts, bookId).apply { onChapter(tts.state.value?.chapterTitle) }
        session.player = sessionPlayer
        scope.launch { sessionPlayer.onArtwork(callback.artworkFor(session, bookId)) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        tts.stop()
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        callback.release()
        session?.release()
        session = null
        idlePlayer.release()
        super.onDestroy()
    }

    private companion object {
        const val SESSION_ID = "epub_reader_tts"
    }
}
