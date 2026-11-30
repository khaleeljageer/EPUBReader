package com.jskaleel.epub.feature.appearance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jskaleel.epub.data.settings.ReaderSettingsRepository
import com.jskaleel.epub.designsystem.theme.Motion
import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.session.OpenState
import com.jskaleel.epub.session.ReaderSession
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class AppearanceUiState(
    /** The values shown, already limited for the book's language (e.g. Tamil line height ≥ 1.6). */
    val settings: ReaderSettings,
    val ranges: ReaderSettings.Ranges,
)

/**
 * Edits the global reading settings. Changes show in the sheet and on the page at once (through the session's
 * preview) and are saved after [Motion.SETTINGS_DEBOUNCE_MILLIS], so holding a stepper doesn't write on every step
 * (CLAUDE.md §6.2).
 */
@OptIn(FlowPreview::class)
@HiltViewModel
internal class AppearanceViewModel @Inject constructor(
    private val repository: ReaderSettingsRepository,
    private val session: ReaderSession,
) : ViewModel() {
    private val language: StateFlow<String?> = session.openState
        .map { (it as? OpenState.Ready)?.book?.book?.language }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val draft = MutableStateFlow<ReaderSettings?>(null)

    val uiState: StateFlow<AppearanceUiState?> = combine(draft, repository.settings, language) { edited, saved, lang ->
        AppearanceUiState(
            settings = (edited ?: saved).effectiveFor(lang),
            ranges = ReaderSettings.Ranges.forLanguage(lang),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            draft.filterNotNull().debounce(Motion.SETTINGS_DEBOUNCE_MILLIS).collect { edited ->
                repository.update { edited }
                // Saved: the page can follow the stored settings again (unless a newer edit is showing).
                if (session.settingsPreview.value == edited) session.previewSettings(null)
            }
        }
    }

    fun update(transform: (ReaderSettings) -> ReaderSettings) {
        val current = uiState.value?.settings ?: return
        edit(transform(current).effectiveFor(language.value))
    }

    private fun edit(settings: ReaderSettings) {
        draft.value = settings
        session.previewSettings(settings)
    }

    /** Restores the reading defaults from CLAUDE.md §6.2 (TTS and other preferences are kept). */
    fun reset() {
        val current = uiState.value?.settings ?: ReaderSettings.DEFAULT
        val defaults = ReaderSettings.DEFAULT
        edit(
            current.copy(
                theme = defaults.theme,
                font = defaults.font,
                fontSizeSp = defaults.fontSizeSp,
                lineHeight = defaults.lineHeight,
                letterSpacingSp = defaults.letterSpacingSp,
                marginDp = defaults.marginDp,
                align = defaults.align,
            ).effectiveFor(language.value),
        )
    }
}
