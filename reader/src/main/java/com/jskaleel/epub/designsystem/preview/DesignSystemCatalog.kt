package com.jskaleel.epub.designsystem.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.component.AccentPillButton
import com.jskaleel.epub.designsystem.component.FontChip
import com.jskaleel.epub.designsystem.component.HighlightColorDot
import com.jskaleel.epub.designsystem.component.IconSegmentedControl
import com.jskaleel.epub.designsystem.component.ReaderIconButton
import com.jskaleel.epub.designsystem.component.ReaderIconToggleButton
import com.jskaleel.epub.designsystem.component.SettingGroup
import com.jskaleel.epub.designsystem.component.SettingStepper
import com.jskaleel.epub.designsystem.component.SheetHandle
import com.jskaleel.epub.designsystem.component.StepperSpec
import com.jskaleel.epub.designsystem.component.ThemeSwatch
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Spacing
import com.jskaleel.epub.designsystem.theme.icon
import com.jskaleel.epub.designsystem.theme.labelRes
import com.jskaleel.epub.model.BookFont
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.model.ReaderTextAlign
import com.jskaleel.epub.model.ReadingTheme

/** Every design-system component in one interactive preview, rendered in each reading theme. */
@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun DesignSystemCatalogPreview(@PreviewParameter(ReadingThemePreviewProvider::class) theme: ReadingTheme) {
    EpubTheme(theme) { DesignSystemCatalog() }
}

@Composable
private fun DesignSystemCatalog() {
    val colors = ReaderTheme.colors
    var theme by remember { mutableStateOf(ReadingTheme.PAPER) }
    var font by remember { mutableStateOf(BookFont.DEFAULT) }
    var size by remember { mutableDoubleStateOf(18.0) }
    var lineHeight by remember { mutableDoubleStateOf(1.8) }
    var align by remember { mutableStateOf(ReaderTextAlign.JUSTIFY) }
    var highlight by remember { mutableStateOf(HighlightColor.YELLOW) }
    var bookmarked by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .background(colors.sheet)
            .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.s8),
        verticalArrangement = Arrangement.spacedBy(Spacing.s18),
    ) {
        SheetHandle(Modifier.align(Alignment.CenterHorizontally))
        Text("Appearance", style = ReaderTheme.typography.titleMedium, color = colors.text)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ReadingTheme.entries.forEach {
                ThemeSwatch(it, it == theme, { theme = it })
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BookFont.entries.forEach { FontChip(it, it == font, { font = it }) }
        }
        SettingGroup {
            SettingStepper("Font size", size, size.toInt().toString(), StepperSpec(14.0, 28.0, 1.0), { size = it })
            SettingStepper("Line spacing", lineHeight, "%.1f".format(lineHeight), StepperSpec(1.2, 2.2, 0.1), {
                lineHeight = it
            })
        }
        IconSegmentedControl(
            options = ReaderTextAlign.entries,
            selected = align,
            onSelect = { align = it },
            groupDescription = stringResource(R.string.epub_text_alignment),
            icon = { it.icon },
            label = { stringResource(it.labelRes) },
            modifier = Modifier.fillMaxWidth(),
        )
        Row {
            HighlightColor.entries.forEach { HighlightColorDot(it, it == highlight, { highlight = it }) }
        }
        Row {
            ReaderIconButton(Icons.Rounded.Search, "Search in book", {})
            ReaderIconToggleButton(
                checked = bookmarked,
                onCheckedChange = { bookmarked = it },
                icon = Icons.Outlined.BookmarkBorder,
                checkedIcon = Icons.Rounded.Bookmark,
                contentDescription = "Bookmark this page",
                checkedContentDescription = "Remove bookmark",
            )
            AccentPillButton("Listen", Icons.Rounded.Headphones, {})
        }
        Text("CHAPTER 1", style = ReaderTheme.typography.overline, color = colors.muted)
        Text("தமிழ் ஒரு செம்மொழி.", style = ReaderTheme.typography.bookExcerpt, color = colors.text)
    }
}
