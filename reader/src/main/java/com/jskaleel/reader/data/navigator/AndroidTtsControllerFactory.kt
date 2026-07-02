package com.jskaleel.reader.data.navigator

import android.app.Application
import com.jskaleel.reader.domain.navigator.TtsController
import com.jskaleel.reader.domain.navigator.TtsControllerFactory
import org.readium.r2.shared.publication.Publication
import javax.inject.Inject

class AndroidTtsControllerFactory @Inject constructor(
    private val application: Application,
) : TtsControllerFactory {

    /**
     * Always returns a controller here; the "no TTS available" case is detected lazily inside
     * AndroidTtsController.start() (where AndroidTtsNavigatorFactory(...) may be null), because
     * that null check needs the publication's fetcher to be live. The ViewModel treats a start()
     * that never begins playing the same as unavailable.
     */
    override fun create(publication: Publication): TtsController =
        AndroidTtsController(application, publication)
}
