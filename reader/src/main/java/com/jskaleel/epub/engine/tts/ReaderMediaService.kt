package com.jskaleel.epub.engine.tts

import android.content.Intent
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps read-aloud going with the screen off and shows the media notification and lock-screen controls
 * (play/pause, previous/next sentence). Publishes [TtsController.player] as a Media3 session.
 */
@AndroidEntryPoint
internal class ReaderMediaService : MediaSessionService() {
    @Inject
    lateinit var tts: TtsController

    private val scope = MainScope()
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            tts.player.collect { player ->
                mediaSession?.let { session ->
                    removeSession(session)
                    session.release()
                }
                mediaSession =
                    player?.let { MediaSession.Builder(this@ReaderMediaService, it).setId(SESSION_ID).build() }
                mediaSession?.let(::addSession)
                if (player == null) stopSelf()
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        tts.stop()
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    private companion object {
        const val SESSION_ID = "epub_reader_tts"
    }
}
