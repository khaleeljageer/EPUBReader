/*
 * Hand-written fakes for the collaborators that can't be exercised with an InMemory repository:
 * publication opening (whose success path needs a real Readium Publication), the navigator
 * bridge, and the TTS factory. The reducer test uses the *failure* path of the publication
 * repo so it never needs to fabricate a Publication.
 */
package com.jskaleel.reader.testing

import android.net.Uri
import com.jskaleel.reader.domain.model.Highlight
import com.jskaleel.reader.domain.model.OpenPublicationResult
import com.jskaleel.reader.domain.model.ReaderPreferences
import com.jskaleel.reader.domain.model.ReaderSelection
import com.jskaleel.reader.domain.navigator.NavigatorController
import com.jskaleel.reader.domain.navigator.TtsController
import com.jskaleel.reader.domain.navigator.TtsControllerFactory
import com.jskaleel.reader.domain.repository.PublicationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

class FakePublicationRepository(
    private val result: OpenPublicationResult,
) : PublicationRepository {
    var openCount = 0
        private set

    override suspend fun open(source: Uri): OpenPublicationResult {
        openCount++
        return result
    }
}

class FakeNavigatorController : NavigatorController {
    override val currentLocator = MutableStateFlow<Locator?>(null)
    val appliedPreferences = mutableListOf<ReaderPreferences>()
    val appliedDecorations = mutableListOf<List<Highlight>>()
    var goCount = 0

    override suspend fun go(locator: Locator, animated: Boolean): Boolean { goCount++; return true }
    override suspend fun goForward(animated: Boolean): Boolean = true
    override suspend fun goBackward(animated: Boolean): Boolean = true
    override fun applyPreferences(preferences: ReaderPreferences) { appliedPreferences += preferences }
    override fun applyHighlightDecorations(highlights: List<Highlight>) { appliedDecorations += highlights }
    override suspend fun currentSelection(): ReaderSelection? = null
    override fun clearSelection() = Unit
}

class FakeTtsControllerFactory(
    private val controller: TtsController? = null,
) : TtsControllerFactory {
    override fun create(publication: Publication): TtsController? = controller
}
