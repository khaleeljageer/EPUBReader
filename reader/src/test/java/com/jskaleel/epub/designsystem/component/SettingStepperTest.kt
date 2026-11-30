package com.jskaleel.epub.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.jskaleel.epub.designsystem.theme.EpubTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingStepperTest {
    @get:Rule
    val compose = createComposeRule()

    private var value by mutableDoubleStateOf(1.8)

    private fun setContent(start: Double) {
        value = start
        compose.setContent {
            EpubTheme {
                SettingStepper(
                    label = "Line spacing",
                    value = value,
                    valueText = "%.1f".format(value),
                    spec = StepperSpec(1.2, 2.2, 0.1),
                    onValueChange = { value = it },
                )
            }
        }
    }

    @Test
    fun tapsStepByOneAndUpdateTheValue() {
        setContent(1.8)
        compose.onNodeWithContentDescription("Increase line spacing").performClick()
        compose.onNodeWithText("1.9").assertExists()
        compose.onNodeWithContentDescription("Decrease line spacing").performClick()
        compose.onNodeWithContentDescription("Decrease line spacing").performClick()
        assertEquals(1.7, value, 0.0)
    }

    @Test
    fun endButtonsAreDisabledAtTheLimits() {
        setContent(2.2)
        compose.onNodeWithContentDescription("Increase line spacing").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Decrease line spacing").assertIsEnabled()
    }

    @Test
    fun holdingRepeatsAfterTheDelayAndReleaseDoesNotAddAnExtraStep() {
        setContent(1.2)
        compose.mainClock.autoAdvance = false
        val plus = compose.onNodeWithContentDescription("Increase line spacing")
        plus.performTouchInput { down(center) }
        // 400 ms delay, then one step every 120 ms: steps at 400, 520, 640.
        compose.mainClock.advanceTimeBy(700)
        plus.performTouchInput { up() }
        compose.mainClock.advanceTimeBy(100)
        assertEquals(1.5, value, 0.0)
    }
}
