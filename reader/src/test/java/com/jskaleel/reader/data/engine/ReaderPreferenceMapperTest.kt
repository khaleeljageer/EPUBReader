/*
 * The mapper is the one piece of translation the whole reading experience rides on, and it's
 * pure (no Android, no live Readium runtime), so it gets the most thorough test in the module.
 */
package com.jskaleel.reader.data.engine

import com.jskaleel.reader.api.ReaderFontFamily
import com.jskaleel.reader.api.ReaderLineHeight
import com.jskaleel.reader.api.ReaderMargin
import com.jskaleel.reader.api.ReaderTextAlign
import com.jskaleel.reader.api.ReaderTheme
import com.jskaleel.reader.domain.model.ReaderPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.readium.r2.navigator.preferences.Theme as ReadiumTheme

class ReaderPreferenceMapperTest {

    private fun prefs(
        theme: ReaderTheme = ReaderTheme.LIGHT,
        fontFamily: ReaderFontFamily = ReaderFontFamily.ORIGINAL,
        fontSizePt: Int = 18,
        lineHeight: ReaderLineHeight = ReaderLineHeight.NORMAL,
        textAlign: ReaderTextAlign = ReaderTextAlign.JUSTIFY,
        margin: ReaderMargin = ReaderMargin.MEDIUM,
    ) = ReaderPreferences(theme, fontFamily, fontSizePt, lineHeight, textAlign, margin)

    @Test
    fun `light theme maps to Readium light with no background override`() {
        val result = ReaderPreferenceMapper.toEpub(prefs(theme = ReaderTheme.LIGHT))
        assertEquals(ReadiumTheme.LIGHT, result.theme)
        assertNull("LIGHT must not force a background color", result.backgroundColor)
    }

    @Test
    fun `black theme reuses Readium dark but forces a true-black background`() {
        val result = ReaderPreferenceMapper.toEpub(prefs(theme = ReaderTheme.BLACK))
        assertEquals("BLACK is DARK + black bg, not a distinct Readium theme", ReadiumTheme.DARK, result.theme)
        assertNotNull("BLACK must set an explicit background", result.backgroundColor)
    }

    @Test
    fun `dark theme maps to Readium dark without a background override`() {
        val result = ReaderPreferenceMapper.toEpub(prefs(theme = ReaderTheme.DARK))
        assertEquals(ReadiumTheme.DARK, result.theme)
        assertNull(result.backgroundColor)
    }

    @Test
    fun `font size is expressed relative to the 16pt base`() {
        // 16pt should be ~1.0x; 32pt would be ~2.0x. We clamp to 15..30, so check the endpoints.
        assertEquals(1.0, ReaderPreferenceMapper.toEpub(prefs(fontSizePt = 16)).fontSize!!, 0.001)
        assertEquals(30.0 / 16.0, ReaderPreferenceMapper.toEpub(prefs(fontSizePt = 30)).fontSize!!, 0.001)
    }

    @Test
    fun `font size below the minimum is clamped, not passed through`() {
        // 10pt is below FONT_SIZE_MIN (15); it must clamp to 15/16, never 10/16.
        val result = ReaderPreferenceMapper.toEpub(prefs(fontSizePt = 10))
        assertEquals(15.0 / 16.0, result.fontSize!!, 0.001)
    }

    @Test
    fun `original font family leaves the publication CSS font in place`() {
        assertNull(
            "ORIGINAL must not impose a family",
            ReaderPreferenceMapper.toEpub(prefs(fontFamily = ReaderFontFamily.ORIGINAL)).fontFamily,
        )
    }

    @Test
    fun `line height maps each step to a distinct multiplier`() {
        val tight = ReaderPreferenceMapper.toEpub(prefs(lineHeight = ReaderLineHeight.TIGHT)).lineHeight
        val normal = ReaderPreferenceMapper.toEpub(prefs(lineHeight = ReaderLineHeight.NORMAL)).lineHeight
        val loose = ReaderPreferenceMapper.toEpub(prefs(lineHeight = ReaderLineHeight.LOOSE)).lineHeight
        assertNotNull(tight); assertNotNull(normal); assertNotNull(loose)
        assert(tight!! < normal!! && normal < loose!!) { "line height must increase tight<normal<loose" }
    }

    @Test
    fun `margin maps each step to an increasing page-margin multiplier`() {
        val small = ReaderPreferenceMapper.toEpub(prefs(margin = ReaderMargin.SMALL)).pageMargins
        val medium = ReaderPreferenceMapper.toEpub(prefs(margin = ReaderMargin.MEDIUM)).pageMargins
        val large = ReaderPreferenceMapper.toEpub(prefs(margin = ReaderMargin.LARGE)).pageMargins
        assertNotNull(small); assertNotNull(medium); assertNotNull(large)
        assert(small!! < medium!! && medium < large!!)
    }
}
