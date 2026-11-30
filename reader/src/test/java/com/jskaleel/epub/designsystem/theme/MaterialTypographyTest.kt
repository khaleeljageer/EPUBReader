package com.jskaleel.epub.designsystem.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MaterialTypographyTest {

    /** Material lerps between styles (text-field labels); mixing em and sp crashes it. */
    @Test
    fun materialStylesNeverUseEm() {
        val t = ReaderTypography().toMaterialTypography()
        listOf(
            t.titleMedium,
            t.titleSmall,
            t.bodyLarge,
            t.bodyMedium,
            t.bodySmall,
            t.labelLarge,
            t.labelMedium,
            t.labelSmall,
        ).forEach { style ->
            assertFalse("lineHeight in em: $style", style.lineHeight.isEm)
            assertFalse("letterSpacing in em: $style", style.letterSpacing.isEm)
        }
    }

    @Test
    fun inSpConvertsRelativeToFontSize() {
        val style = TextStyle(fontSize = 20.sp, lineHeight = 1.5.em, letterSpacing = 0.1.em).inSp()
        assertEquals(30f, style.lineHeight.value, 0.001f)
        assertEquals(2f, style.letterSpacing.value, 0.001f)
    }
}
