package com.jskaleel.epub.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.jskaleel.epub.R
import com.jskaleel.epub.model.BookFont

/** UI font for Latin text and numbers. */
internal val InterFamily = FontFamily(
    Font(R.font.epub_inter_regular, FontWeight.Normal),
    Font(R.font.epub_inter_medium, FontWeight.Medium),
    Font(R.font.epub_inter_semibold, FontWeight.SemiBold),
)

/** UI font for Tamil strings (book titles, excerpts); also covers Latin. */
internal val HindMaduraiFamily = FontFamily(Font(R.font.epub_hind_madurai, FontWeight.Normal))

/** Compose font for each book font, used by the font chips. */
internal val BookFont.fontFamily: FontFamily
    get() = when (this) {
        BookFont.HIND_MADURAI -> HindMaduraiFamily
        BookFont.KORKAI -> FontFamily(Font(R.font.epub_korkai))
        BookFont.MUKTA_MALAR -> FontFamily(Font(R.font.epub_mukta_malar))
        BookFont.NOTO_SANS_TAMIL -> FontFamily(Font(R.font.epub_noto_sans_tamil))
        BookFont.NOTO_SERIF_TAMIL -> FontFamily(Font(R.font.epub_noto_serif_tamil))
        BookFont.TIRO_TAMIL -> FontFamily(Font(R.font.epub_tiro_tamil))
    }

private const val TABULAR_FIGURES = "tnum"

/** Type tokens (CLAUDE.md §5.3). */
@Immutable
internal data class ReaderTypography(
    /** Sheet titles ("Appearance", "Add note"). */
    val titleMedium: TextStyle = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
    ),
    /** Top-bar book title (often Tamil). */
    val bookTitle: TextStyle = TextStyle(
        fontFamily = HindMaduraiFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    /** Contents header title. */
    val bookTitleLarge: TextStyle = TextStyle(
        fontFamily = HindMaduraiFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
    ),
    /** List rows, notes. */
    val body: TextStyle = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 1.45.em,
    ),
    val bodySmall: TextStyle = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 1.45.em,
    ),
    /** Stepper row labels. */
    val settingLabel: TextStyle = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
    ),
    /** Section labels ("Background", "Font"), chips. */
    val label: TextStyle = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
    ),
    /** Stepper values: tabular figures so the width doesn't jump. */
    val value: TextStyle = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        fontFeatureSettings = TABULAR_FIGURES,
    ),
    /** Page counter, metadata, swatch names. */
    val caption: TextStyle = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    /** Small icon labels in the selection bar and font chips. */
    val micro: TextStyle = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
    ),
    /** Labels under the selection-bar icons. */
    val actionLabel: TextStyle = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp,
    ),
    /** "CHAPTER 1", "VOLUME I". Callers pass upper-case text. */
    val overline: TextStyle = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 1.2.sp,
    ),
    /** Book text quoted in lists: bookmarks, notes, highlights, search results. */
    val bookExcerpt: TextStyle = TextStyle(
        fontFamily = HindMaduraiFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 1.65.em,
    ),
    /** "தமிழ்" sample inside a font chip; the chip swaps in its own family. */
    val fontSample: TextStyle = TextStyle(fontSize = 20.sp, lineHeight = 1.3.em),
    /** "அ" inside a theme swatch. */
    val swatchSample: TextStyle = TextStyle(fontFamily = HindMaduraiFamily, fontSize = 18.sp),
)

/**
 * Material typography mapped to the same tokens so stock components match.
 *
 * Every style is normalised to `sp` line heights: Material components lerp between styles
 * (e.g. a text field's label animates bodyLarge → bodySmall), and Compose throws
 * "Cannot perform operation for Em and Sp" when one side is `em` and the other `sp`.
 */
internal fun ReaderTypography.toMaterialTypography(): Typography {
    val base = Typography()
    return base.copy(
        titleLarge = base.titleLarge.copy(fontFamily = InterFamily),
        titleMedium = titleMedium.inSp(),
        titleSmall = label.copy(fontSize = 14.sp).inSp(),
        bodyLarge = body.inSp(),
        bodyMedium = bodySmall.inSp(),
        bodySmall = caption.inSp(),
        labelLarge = settingLabel.inSp(),
        labelMedium = label.inSp(),
        labelSmall = micro.inSp(),
    )
}

/** Converts `em` line height and letter spacing to `sp` (relative to this style's font size). */
internal fun TextStyle.inSp(): TextStyle {
    val size = fontSize
    if (!size.isSp) return this
    fun TextUnit.toSp(): TextUnit = if (isEm) (value * size.value).sp else this
    return copy(lineHeight = lineHeight.toSp(), letterSpacing = letterSpacing.toSp())
}
