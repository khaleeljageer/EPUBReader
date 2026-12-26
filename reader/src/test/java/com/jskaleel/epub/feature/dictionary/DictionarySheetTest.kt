package com.jskaleel.epub.feature.dictionary

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.feature.dictionary.DictionaryUiState.Lookup
import com.jskaleel.epub.feature.reader.DESIGN_PHONE
import com.jskaleel.epub.model.DictionaryResult
import com.jskaleel.epub.model.MeaningGroup
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = DESIGN_PHONE)
class DictionarySheetTest {
    @get:Rule
    val compose = createComposeRule()

    private var retries = 0

    private fun show(lookup: Lookup) = compose.setContent {
        EpubTheme { DictionaryContent(DictionaryUiState("அன்பு", lookup), onRetry = { retries++ }) }
    }

    @Test
    fun showsALoaderWhileLookingUp() {
        show(Lookup.Loading)
        compose.onNodeWithText("அன்பு").assertIsDisplayed()
        compose.onNodeWithContentDescription("Looking up the meaning").assertIsDisplayed()
    }

    @Test
    fun showsMeaningsBySubject() {
        val groups = listOf(MeaningGroup("பொது · general", listOf("love", "kindness")))
        show(Lookup.Found(DictionaryResult("அன்பு", groups, listOf("aṉpu"))))
        compose.onNodeWithText("பொது · general").assertIsDisplayed()
        compose.onNodeWithText("love, kindness").assertIsDisplayed()
        compose.onNodeWithText("aṉpu").assertIsDisplayed()
    }

    @Test
    fun aFailureOffersRetry() {
        show(Lookup.Failed)
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, retries)
    }
}
