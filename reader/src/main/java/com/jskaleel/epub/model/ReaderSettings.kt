package com.jskaleel.epub.model

import kotlinx.serialization.Serializable

/** Allowed range of a numeric setting (also drives the steppers). */
internal data class SettingRange(val min: Double, val max: Double, val step: Double) {
    fun clamp(value: Double): Double = value.coerceIn(min, max)
}

/** Reading settings (features 8–13), global for all books. Stored in DataStore. */
internal data class ReaderSettings(
    val theme: ReadingTheme = ReadingTheme.PAPER,
    val font: BookFont = BookFont.DEFAULT,
    val fontSizeSp: Int = 18,
    val lineHeight: Double = 1.8,
    val letterSpacingSp: Double = 0.0,
    val marginDp: Int = 24,
    val align: ReaderTextAlign = ReaderTextAlign.JUSTIFY,
    val volumeKeysTurnPages: Boolean = false,
    /** Keep the screen on for this long after the last interaction (CLAUDE.md §9). */
    val keepScreenOnMinutes: Int = 5,
    /** Silence notifications (except calls and alarms) with Do Not Disturb while the Reader is on screen. */
    val distractionFree: Boolean = false,
) {
    /** Clamps every value into the global ranges. */
    fun clamped(): ReaderSettings = copy(
        fontSizeSp = FONT_SIZE.clamp(fontSizeSp.toDouble()).toInt(),
        lineHeight = LINE_HEIGHT.clamp(lineHeight),
        letterSpacingSp = LETTER_SPACING.clamp(letterSpacingSp),
        marginDp = MARGIN.clamp(marginDp.toDouble()).toInt(),
    )

    /**
     * The settings actually applied to a book in [language]. Tamil needs more vertical room and breaks
     * conjuncts with negative letter spacing (CLAUDE.md §11), so those limits are raised for it.
     */
    fun effectiveFor(language: String?): ReaderSettings {
        val ranges = Ranges.forLanguage(language)
        return clamped().copy(
            lineHeight = ranges.lineHeight.clamp(lineHeight),
            letterSpacingSp = ranges.letterSpacing.clamp(letterSpacingSp),
        )
    }

    /** Ranges of the steppers, per book language. */
    data class Ranges(
        val fontSize: SettingRange,
        val lineHeight: SettingRange,
        val letterSpacing: SettingRange,
        val margin: SettingRange,
    ) {
        companion object {
            fun forLanguage(language: String?): Ranges = if (isTamil(language)) {
                Ranges(
                    fontSize = FONT_SIZE,
                    lineHeight = LINE_HEIGHT.copy(min = TAMIL_MIN_LINE_HEIGHT),
                    letterSpacing = LETTER_SPACING.copy(min = 0.0),
                    margin = MARGIN,
                )
            } else {
                Ranges(FONT_SIZE, LINE_HEIGHT, LETTER_SPACING, MARGIN)
            }
        }
    }

    companion object {
        val DEFAULT = ReaderSettings()

        val FONT_SIZE = SettingRange(min = 14.0, max = 28.0, step = 1.0)
        val LINE_HEIGHT = SettingRange(min = 1.2, max = 2.2, step = 0.1)
        val LETTER_SPACING = SettingRange(min = -0.5, max = 2.0, step = 0.1)
        val MARGIN = SettingRange(min = 12.0, max = 56.0, step = 4.0)
        const val TAMIL_MIN_LINE_HEIGHT = 1.6

        fun isTamil(language: String?): Boolean = language?.substringBefore('-')?.lowercase() == "ta"
    }
}

/** Text-to-speech settings, remembered per language (CLAUDE.md §6.7). */
@Serializable
internal data class TtsSettings(
    val speed: Double = 1.0,
    val pitch: Double = 1.0,
    /** Engine voice name; null = the first voice in the sorted list. */
    val voiceId: String? = null,
) {
    fun clamped(): TtsSettings = copy(speed = SPEED.clamp(speed), pitch = PITCH.clamp(pitch))

    companion object {
        val DEFAULT = TtsSettings()
        val SPEED = SettingRange(min = 0.5, max = 2.0, step = 0.25)
        val PITCH = SettingRange(min = 0.5, max = 2.0, step = 0.1)
    }
}
