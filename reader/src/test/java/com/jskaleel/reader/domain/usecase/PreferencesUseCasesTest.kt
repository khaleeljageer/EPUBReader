package com.jskaleel.reader.domain.usecase

import com.jskaleel.reader.api.ReaderTheme
import com.jskaleel.reader.data.repository.InMemoryPreferencesRepository
import com.jskaleel.reader.domain.model.ReaderPreferences
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesUseCasesTest {

    private val repository = InMemoryPreferencesRepository()
    private val get = GetPreferencesUseCase(repository)
    private val save = SavePreferencesUseCase(repository)

    @Test
    fun `first open returns the provided fallback, not the generic default`() = runTest {
        val sepiaFallback = ReaderPreferences.default().copy(theme = ReaderTheme.SEPIA)
        val result = get(bookId = "never-saved", fallback = sepiaFallback)
        assertEquals("unsaved book must use the caller's fallback", ReaderTheme.SEPIA, result.theme)
    }

    @Test
    fun `after saving, the saved value wins over the fallback`() = runTest {
        save("b1", ReaderPreferences.default().copy(theme = ReaderTheme.DARK))
        val result = get("b1", fallback = ReaderPreferences.default().copy(theme = ReaderTheme.SEPIA))
        assertEquals(ReaderTheme.DARK, result.theme)
    }

    @Test
    fun `preferences are scoped per book`() = runTest {
        save("b1", ReaderPreferences.default().copy(theme = ReaderTheme.BLACK))
        val other = get("b2", fallback = ReaderPreferences.default())
        assertEquals("b2 must not see b1's saved theme", ReaderTheme.LIGHT, other.theme)
    }
}
