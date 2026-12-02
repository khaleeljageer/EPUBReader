package com.jskaleel.epub.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.model.TtsSettings
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Reading and TTS settings, global for all books (CLAUDE.md §6.2, §7). */
internal interface ReaderSettingsRepository {
    val settings: Flow<ReaderSettings>

    /** Applies [transform] to the current settings; the result is clamped to the allowed ranges. */
    suspend fun update(transform: (ReaderSettings) -> ReaderSettings)

    /** Restores the reading defaults (keeps TTS settings). */
    suspend fun reset()

    /** TTS speed, pitch and voice for a language ("ta", "en"…). */
    fun ttsSettings(language: String): Flow<TtsSettings>

    suspend fun updateTts(language: String, transform: (TtsSettings) -> TtsSettings)
}

internal class DataStoreReaderSettingsRepository @Inject constructor(private val dataStore: DataStore<Preferences>) :
    ReaderSettingsRepository {
    private val json = Json { ignoreUnknownKeys = true }

    private val preferences: Flow<Preferences> = dataStore.data.catch { error ->
        // A corrupt or unreadable file must not take the reader down: fall back to defaults.
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    override val settings: Flow<ReaderSettings> = preferences.map { it.toSettings() }.distinctUntilChanged()

    override suspend fun update(transform: (ReaderSettings) -> ReaderSettings) {
        dataStore.edit { prefs ->
            val updated = transform(prefs.toSettings()).clamped()
            prefs[Keys.THEME] = updated.theme.name
            prefs[Keys.FONT] = updated.font.name
            prefs[Keys.FONT_SIZE] = updated.fontSizeSp
            prefs[Keys.LINE_HEIGHT] = updated.lineHeight
            prefs[Keys.LETTER_SPACING] = updated.letterSpacingSp
            prefs[Keys.MARGIN] = updated.marginDp
            prefs[Keys.ALIGN] = updated.align.name
            prefs[Keys.VOLUME_KEYS] = updated.volumeKeysTurnPages
            prefs[Keys.KEEP_SCREEN_ON] = updated.keepScreenOnMinutes
            prefs[Keys.DISTRACTION_FREE] = updated.distractionFree
        }
    }

    override suspend fun reset() {
        dataStore.edit { prefs -> Keys.READING.forEach { prefs.remove(it) } }
    }

    override fun ttsSettings(language: String): Flow<TtsSettings> = preferences
        .map { prefs -> prefs.ttsByLanguage()[language.ttsKey()] ?: TtsSettings.DEFAULT }
        .distinctUntilChanged()

    override suspend fun updateTts(language: String, transform: (TtsSettings) -> TtsSettings) {
        dataStore.edit { prefs ->
            val all = prefs.ttsByLanguage().toMutableMap()
            val key = language.ttsKey()
            all[key] = transform(all[key] ?: TtsSettings.DEFAULT).clamped()
            prefs[Keys.TTS] = json.encodeToString(all)
        }
    }

    private fun Preferences.toSettings(): ReaderSettings {
        val defaults = ReaderSettings.DEFAULT
        return ReaderSettings(
            theme = enumOr(this[Keys.THEME], defaults.theme),
            font = enumOr(this[Keys.FONT], defaults.font),
            fontSizeSp = this[Keys.FONT_SIZE] ?: defaults.fontSizeSp,
            lineHeight = this[Keys.LINE_HEIGHT] ?: defaults.lineHeight,
            letterSpacingSp = this[Keys.LETTER_SPACING] ?: defaults.letterSpacingSp,
            marginDp = this[Keys.MARGIN] ?: defaults.marginDp,
            align = enumOr(this[Keys.ALIGN], defaults.align),
            volumeKeysTurnPages = this[Keys.VOLUME_KEYS] ?: defaults.volumeKeysTurnPages,
            keepScreenOnMinutes = this[Keys.KEEP_SCREEN_ON] ?: defaults.keepScreenOnMinutes,
            distractionFree = this[Keys.DISTRACTION_FREE] ?: defaults.distractionFree,
        ).clamped()
    }

    private fun Preferences.ttsByLanguage(): Map<String, TtsSettings> {
        val raw = this[Keys.TTS] ?: return emptyMap()
        return try {
            json.decodeFromString<Map<String, TtsSettings>>(raw)
        } catch (_: SerializationException) {
            emptyMap()
        } catch (_: IllegalArgumentException) {
            emptyMap()
        }
    }

    /** "ta-IN" and "ta" share settings. */
    private fun String.ttsKey(): String = substringBefore('-').lowercase()

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val FONT = stringPreferencesKey("font")
        val FONT_SIZE = intPreferencesKey("font_size_sp")
        val LINE_HEIGHT = doublePreferencesKey("line_height")
        val LETTER_SPACING = doublePreferencesKey("letter_spacing_sp")
        val MARGIN = intPreferencesKey("margin_dp")
        val ALIGN = stringPreferencesKey("align")
        val VOLUME_KEYS = booleanPreferencesKey("volume_keys_turn_pages")
        val KEEP_SCREEN_ON = intPreferencesKey("keep_screen_on_minutes")
        val DISTRACTION_FREE = booleanPreferencesKey("distraction_free")
        val TTS = stringPreferencesKey("tts_by_language")

        val READING = listOf(THEME, FONT, FONT_SIZE, LINE_HEIGHT, LETTER_SPACING, MARGIN, ALIGN)
    }

    companion object {
        /** DataStore file name; host apps back up `datastore/epub_reader_settings.preferences_pb`. */
        const val FILE_NAME = "epub_reader_settings"

        private inline fun <reified E : Enum<E>> enumOr(value: String?, default: E): E =
            enumValues<E>().firstOrNull { it.name == value } ?: default
    }
}
