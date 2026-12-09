package com.jskaleel.epub.engine.tts

import com.jskaleel.epub.model.BookLocation

/** A text-to-speech voice for the book's language (CLAUDE.md §6.7). */
internal data class TtsVoice(
    /** The engine's voice name, e.g. `ta-in-x-tac-network`; never shown to the user. */
    val id: String,
    val isHighQuality: Boolean,
    val requiresNetwork: Boolean,
    /** An on-device neural voice (indic-tiny-tts) rather than one of Android's TextToSpeech voices. */
    val isNatural: Boolean = false,
)

/** One sentence of the read-along text. */
internal data class Sentence(val text: String, val location: BookLocation)

/** A paragraph of the read-along text, split into the sentences the engine speaks one by one. */
internal data class ReadAlongParagraph(val sentences: List<Sentence>)

internal sealed interface TtsProblem {
    /** No voice for the book's language, or its data isn't downloaded yet. */
    data class MissingVoice(val language: String?) : TtsProblem

    data class Failed(val message: String?) : TtsProblem
}

/** What is being read aloud right now. */
internal data class TtsState(
    val bookId: String,
    val isPlaying: Boolean,
    /** The sentence being spoken. */
    val utterance: String? = null,
    val utteranceLocation: BookLocation? = null,
    /** Title of the chapter being read, for media metadata; null when unknown or blank. */
    val chapterTitle: String? = null,
    val problem: TtsProblem? = null,
    val ended: Boolean = false,
)
