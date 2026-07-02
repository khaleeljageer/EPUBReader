/*
 * Creating a TtsController needs the Publication *and* an Application context (the TTS engine
 * is process-scoped). Injecting this factory rather than the controller keeps the ViewModel
 * free of both: it asks the factory for a controller when the reader taps வாசி, and the
 * factory (in the data layer) supplies the Application via Hilt.
 */
package com.jskaleel.reader.domain.navigator

import org.readium.r2.shared.publication.Publication

interface TtsControllerFactory {

    /**
     * Returns a controller for [publication], or null if this device/publication can't be read
     * aloud (no TTS engine, or the publication has no extractable text) — the ViewModel uses
     * null to keep the வாசி control disabled rather than crashing on a play attempt.
     */
    fun create(publication: Publication): TtsController?
}
