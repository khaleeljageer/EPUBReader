package com.jskaleel.epub.engine.decoration

import androidx.compose.ui.graphics.Color
import com.jskaleel.epub.designsystem.theme.SearchHitFill
import com.jskaleel.epub.designsystem.theme.fill
import com.jskaleel.epub.engine.toLocator
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.Highlight
import kotlin.math.roundToInt
import kotlinx.parcelize.Parcelize
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.html.HtmlDecorationTemplate
import org.readium.r2.navigator.html.HtmlDecorationTemplates

/** Highlight fill drawn behind each line of the highlighted text, with the exact §5.2 colour. */
@Parcelize
internal data class HighlightFillStyle(val cssColor: String) : Decoration.Style

/** Never applied: only carries [ReaderDecorations]' page-layout stylesheet into every page. */
@Parcelize
internal data object LayoutFixesStyle : Decoration.Style

/** The sentence being read aloud (accent tint, CLAUDE.md §6.7). */
@Parcelize
internal data class TtsUtteranceStyle(val cssColor: String) : Decoration.Style

/** The search hit the reader jumped to (yellow at 0.55, CLAUDE.md §5.2). */
@Parcelize
internal data class SearchHitStyle(val cssColor: String) : Decoration.Style

/** Small chat-bubble icon drawn right after a highlight that has a note (CLAUDE.md §6.6). */
@Parcelize
internal data class NoteMarkerStyle(val cssColor: String) : Decoration.Style

internal object ReaderDecorations {
    const val HIGHLIGHTS_GROUP = "highlights"
    const val SEARCH_GROUP = "search"
    const val TTS_GROUP = "tts"

    private const val HIGHLIGHT_PREFIX = "hl-"
    private const val NOTE_PREFIX = "note-"

    /** The design's note icon (a chat bubble), 16 px. */
    private const val NOTE_ICON_PATH = "M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"

    /**
     * Page-layout fixes. Readium has no option for custom CSS, but it injects every registered decoration template's
     * stylesheet into each page at load, so these rules ride on a template that is never applied.
     *
     * Publisher tables with fixed cell widths (e.g. Google Docs exports, 450 pt wide) are wider than a page column;
     * in paginated mode they then spill over the text of the next page. Keep tables and cells within the column.
     */
    private val LAYOUT_FIXES = """
        table { width: auto !important; max-width: 100% !important; table-layout: auto !important; }
        td, th { width: auto !important; max-width: 100% !important; overflow-wrap: anywhere; }
    """.trimIndent()

    fun registerTemplates(templates: HtmlDecorationTemplates) {
        templates.set(
            LayoutFixesStyle::class,
            HtmlDecorationTemplate(
                layout = HtmlDecorationTemplate.Layout.BOUNDS,
                width = HtmlDecorationTemplate.Width.WRAP,
                element = { "<div></div>" },
                stylesheet = LAYOUT_FIXES,
            ),
        )
        templates.set(
            TtsUtteranceStyle::class,
            HtmlDecorationTemplate(
                layout = HtmlDecorationTemplate.Layout.BOXES,
                width = HtmlDecorationTemplate.Width.WRAP,
                element = { decoration ->
                    val style = decoration.style as TtsUtteranceStyle
                    """<div class="epub-reader-tts" style="background-color: ${style.cssColor} !important"></div>"""
                },
                stylesheet = ".epub-reader-tts { border-radius: 3px; }",
            ),
        )
        templates.set(
            SearchHitStyle::class,
            HtmlDecorationTemplate(
                layout = HtmlDecorationTemplate.Layout.BOXES,
                width = HtmlDecorationTemplate.Width.WRAP,
                element = { decoration ->
                    val style = decoration.style as SearchHitStyle
                    """<div class="epub-reader-search" style="background-color: ${style.cssColor} !important"></div>"""
                },
                stylesheet = ".epub-reader-search { border-radius: 2px; }",
            ),
        )
        templates.set(
            HighlightFillStyle::class,
            HtmlDecorationTemplate(
                layout = HtmlDecorationTemplate.Layout.BOXES,
                width = HtmlDecorationTemplate.Width.WRAP,
                element = { decoration ->
                    val style = decoration.style as HighlightFillStyle
                    // !important: ReadiumCSS makes every element's background transparent when the reader sets a
                    // custom page colour; an inline !important declaration still wins.
                    """<div class="epub-reader-hl" style="background-color: ${style.cssColor} !important"></div>"""
                },
                stylesheet = ".epub-reader-hl { border-radius: 2px; }",
            ),
        )
        templates.set(
            NoteMarkerStyle::class,
            HtmlDecorationTemplate(
                layout = HtmlDecorationTemplate.Layout.BOXES,
                width = HtmlDecorationTemplate.Width.WRAP,
                element = { decoration ->
                    val style = decoration.style as NoteMarkerStyle
                    // EPUB pages are XHTML, so the SVG needs its namespace to render.
                    """<div class="epub-reader-note"><svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" """ +
                        """fill="none" stroke="${style.cssColor}" """ +
                        """stroke-width="2" stroke-linecap="round" stroke-linejoin="round">""" +
                        """<path d="$NOTE_ICON_PATH"/></svg></div>"""
                },
                // One box per line; only the last line shows the icon, just after the highlighted text.
                stylesheet = """
                    .epub-reader-note:not(:last-child) { display: none; }
                    .epub-reader-note > svg {
                        position: absolute; left: 100%; bottom: 0.2em; margin-left: 2px; width: 16px; height: 16px;
                    }
                """.trimIndent(),
            ),
        )
    }

    /** The decorations for [highlights]: a fill for each and a note marker for those with a note. */
    fun decorationsFor(highlights: List<Highlight>, isDarkTheme: Boolean, accent: Color): List<Decoration> =
        highlights.flatMap { highlight ->
            val locator = highlight.location.toLocator() ?: return@flatMap emptyList()
            buildList {
                add(
                    Decoration(
                        id = HIGHLIGHT_PREFIX + highlight.id,
                        locator = locator,
                        style = HighlightFillStyle(highlight.color.fill(isDarkTheme).toCss()),
                    ),
                )
                if (highlight.hasNote) {
                    add(Decoration(NOTE_PREFIX + highlight.id, locator, NoteMarkerStyle(accent.toCss())))
                }
            }
        }

    fun searchHitDecoration(location: BookLocation?): List<Decoration> {
        val locator = location?.toLocator() ?: return emptyList()
        return listOf(Decoration(SEARCH_HIT_ID, locator, SearchHitStyle(SearchHitFill.toCss())))
    }

    private const val SEARCH_HIT_ID = "search-hit"
    private const val TTS_ID = "tts-utterance"

    fun ttsDecoration(location: BookLocation?, tint: Color): List<Decoration> {
        val locator = location?.toLocator() ?: return emptyList()
        return listOf(Decoration(TTS_ID, locator, TtsUtteranceStyle(tint.toCss())))
    }

    /** The highlight a tapped decoration belongs to (its fill or its note marker). */
    fun highlightIdOf(decorationId: String): Long? =
        decorationId.removePrefix(HIGHLIGHT_PREFIX).removePrefix(NOTE_PREFIX).toLongOrNull()
}

/** `rgba(r, g, b, a)` for CSS. */
internal fun Color.toCss(): String {
    fun channel(value: Float) = (value * 255).roundToInt().coerceIn(0, 255)
    val a = (alpha * 100).roundToInt() / 100.0
    return "rgba(${channel(red)}, ${channel(green)}, ${channel(blue)}, $a)"
}
