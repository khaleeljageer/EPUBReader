/*
 * Registers bundled font families with the navigator so the காட்சி (Display) sheet's font-family
 * choices actually change the rendered typeface — most importantly a quality Tamil face, which
 * is the reader's headline differentiator for its audience.
 *
 * HOW FONTS GET HERE: drop the .ttf/.otf files into this module's assets/fonts/ (see
 * assets/fonts/README.md for the exact filenames this expects). They're served to the
 * navigator's WebView via the "fonts/.*" glob added to servedAssets. If a file is absent the
 * @font-face simply fails to load and the WebView falls back to its default — so wiring this
 * before the fonts are physically added is safe and non-crashing.
 *
 * The family NAMES here must match what ReaderPreferenceMapper emits:
 *   - "OpenDyslexic"  (ReaderFontFamily.DYSLEXIC)
 *   - "Baloo Thambi 2" (the bundled Tamil face; see note in ReaderPreferenceMapper)
 *
 * API caveat (not verified against a live build): the builder shape used below —
 * addFontFamilyDeclaration(FontFamily(name)) { addFontFace { addSource(path) } } — matches the
 * Readium 3.1.x EpubNavigatorFragment.Configuration DSL as documented.
 */
package com.jskaleel.reader.presentation.ui

import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.shared.ExperimentalReadiumApi

/** Assets glob that must be served so the WebView can fetch the bundled font files. */
const val FONT_ASSETS_GLOB: String = "fonts/.*"

@OptIn(ExperimentalReadiumApi::class)
fun EpubNavigatorFragment.Configuration.addBundledFontFamilies() {
    addFontFamilyDeclaration(FontFamily("Baloo Thambi 2")) {
        addFontFace {
            addSource("fonts/BalooThambi2-Regular.ttf")
            addSource("fonts/BalooThambi2-Medium.ttf")
        }
    }
    addFontFamilyDeclaration(FontFamily("OpenDyslexic")) {
        addFontFace {
            addSource("fonts/OpenDyslexic-Regular.otf")
        }
    }
}
