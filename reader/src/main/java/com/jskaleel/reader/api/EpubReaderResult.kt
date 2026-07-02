package com.jskaleel.reader.api

sealed interface EpubReaderResult {

    /**
     * The reader closed normally. [lastLocatorJson] is the final reading position (Readium
     * Locator serialized via Locator.toJSON().toString()) at the moment of closing — the same
     * value already persisted internally, provided here too so the host can, for example,
     * update a library-shelf progress indicator without querying the reader's own storage.
     */
    data class Closed(val bookId: String, val lastLocatorJson: String?) : EpubReaderResult

    /** The reader finished without ever successfully opening a publication. */
    data object Cancelled : EpubReaderResult
}
