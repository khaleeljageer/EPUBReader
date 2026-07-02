/*
 * One-shot events the state flow can't represent safely (a Toast/snackbar shouldn't reappear
 * on rotation; "finish the Activity" shouldn't refire on recomposition). Delivered via a
 * SharedFlow the screen collects once, separate from the replayed ReaderState.
 */
package com.jskaleel.reader.presentation

sealed interface ReaderEffect {

    data class ShowMessage(val message: String) : ReaderEffect

    /** Copy selected/annotation text to the clipboard — handled by the Activity, which has Context. */
    data class CopyToClipboard(val text: String) : ReaderEffect

    /** The screen should call finish() with this as the result payload. */
    data class Finish(val lastLocatorJson: String?) : ReaderEffect
}
