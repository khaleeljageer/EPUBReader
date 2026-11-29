package com.jskaleel.epub.engine.navigator

import com.jskaleel.epub.engine.ReaderSettingsMapper
import com.jskaleel.epub.model.BookFont
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.css.FontStyle
import org.readium.r2.navigator.epub.css.FontWeight
import org.readium.r2.navigator.epub.css.Length
import org.readium.r2.navigator.epub.css.RsProperties
import org.readium.r2.navigator.preferences.FontFamily

/** Library assets the book's WebView may load: the four book fonts. */
private const val SERVED_FONTS = "epub_reader/fonts/.*"

internal fun navigatorConfiguration(): EpubNavigatorFragment.Configuration = EpubNavigatorFragment.Configuration {
    servedAssets = listOf(SERVED_FONTS)
    // The reader screen pads the page for the status bar, top bar and bottom bar itself.
    shouldApplyInsetsPadding = false
    // Fixed gutter so page margins in dp map exactly (see ReaderSettingsMapper).
    readiumCssRsProperties = RsProperties(pageGutter = Length.Px(ReaderSettingsMapper.PAGE_GUTTER_PX))
    BookFont.entries.forEach { font ->
        addFontFamilyDeclaration(FontFamily(font.familyName)) {
            addFontFace {
                addSource(font.assetPath)
                setFontStyle(FontStyle.NORMAL)
                setFontWeight(FontWeight.NORMAL)
            }
        }
    }
}
