package com.jskaleel.epub.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.theme.Radius
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Sizes
import com.jskaleel.epub.designsystem.theme.Spacing
import com.jskaleel.epub.designsystem.theme.colors
import com.jskaleel.epub.designsystem.theme.fontFamily
import com.jskaleel.epub.designsystem.theme.labelRes
import com.jskaleel.epub.designsystem.theme.swatch
import com.jskaleel.epub.model.BookFont
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.model.ReadingTheme

/** Draws a ring [gap] outside the bounds, without changing the layout size. */
private fun Modifier.outerRing(visible: Boolean, color: Color, gap: Dp, width: Dp): Modifier = if (!visible) {
    this
} else {
    drawBehind {
        val strokePx = width.toPx()
        drawCircle(
            color = color,
            radius = size.minDimension / 2 + gap.toPx() + strokePx / 2,
            style = Stroke(strokePx),
        )
    }
}

/** A circular reading-theme swatch showing "அ" in that theme's colours, with its name underneath. */
@Composable
internal fun ThemeSwatch(theme: ReadingTheme, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ReaderTheme.colors
    val swatchColors = theme.colors
    val name = stringResource(theme.labelRes)
    val description = stringResource(R.string.epub_cd_theme_background, name)
    Column(
        modifier = modifier
            .widthIn(min = Sizes.touchTarget)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
                interactionSource = null,
                indication = ripple(bounded = false),
            )
            .clearAndSetSemantics {
                contentDescription = description
                this.selected = selected
                role = Role.RadioButton
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s6),
    ) {
        Box(
            modifier = Modifier
                .size(Sizes.swatch)
                .outerRing(selected, colors.accent, Sizes.swatchRingGap, Sizes.swatchRing)
                .clip(CircleShape)
                .background(swatchColors.page)
                .then(if (selected) Modifier else Modifier.border(Sizes.divider, colors.swatchOutline, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.epub_theme_swatch_sample),
                style = ReaderTheme.typography.swatchSample,
                color = swatchColors.text,
            )
        }
        Text(text = name, style = ReaderTheme.typography.caption, color = colors.muted)
    }
}

/** A font chip: "தமிழ்" in the font itself, with the font name underneath. */
@Composable
internal fun FontChip(font: BookFont, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ReaderTheme.colors
    val shape = RoundedCornerShape(Radius.chip)
    Column(
        modifier = modifier
            .widthIn(min = Sizes.fontChipMinWidth)
            .height(Sizes.fontChipHeight)
            .clip(shape)
            .background(if (selected) colors.accentTint else colors.chip)
            .border(Sizes.selectedBorder, if (selected) colors.accent else Color.Transparent, shape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .clearAndSetSemantics {
                contentDescription = font.familyName
                this.selected = selected
                role = Role.RadioButton
            }
            .padding(horizontal = Spacing.s10, vertical = Spacing.s6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s4 / 2, Alignment.CenterVertically),
    ) {
        Text(
            text = stringResource(R.string.epub_font_sample),
            style = ReaderTheme.typography.fontSample.copy(fontFamily = font.fontFamily),
            color = colors.text,
        )
        Text(text = font.familyName, style = ReaderTheme.typography.micro, color = colors.muted, maxLines = 1)
    }
}

/**
 * A 24 dp highlight-colour dot inside a 48 dp touch target. [ringColor] marks the selected one
 * (white on the dark selection bar, accent elsewhere). TalkBack reads the colour name.
 */
@Composable
internal fun HighlightColorDot(
    color: HighlightColor,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ringColor: Color = ReaderTheme.colors.accent,
    targetSize: Dp = Sizes.touchTarget,
    dotSize: Dp = Sizes.colorDot,
) {
    val description = stringResource(R.string.epub_cd_highlight_color, stringResource(color.labelRes))
    Box(
        modifier = modifier
            .size(targetSize)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
                interactionSource = null,
                indication = ripple(bounded = false, radius = targetSize / 2),
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(dotSize)
                .outerRing(selected, ringColor, Sizes.colorDotRing, Sizes.colorDotRing)
                .clip(CircleShape)
                .background(color.swatch),
        )
    }
}

/**
 * Icon-only single-choice control (the Appearance "Alignment" row). Each segment is a full 48 dp touch target;
 * the selected one gets a 40 dp pill in the sheet colour with an accent icon.
 */
@Composable
internal fun <T> IconSegmentedControl(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    groupDescription: String,
    icon: (T) -> ImageVector,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    Row(
        modifier = modifier
            .heightIn(min = Sizes.touchTarget)
            .clip(RoundedCornerShape(Radius.chip))
            .background(colors.chip)
            .padding(horizontal = Spacing.s4)
            .selectableGroup()
            .semantics { contentDescription = groupDescription },
        horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(Sizes.touchTarget)
                    .selectable(selected = isSelected, onClick = { onSelect(option) }, role = Role.RadioButton)
                    .padding(vertical = Spacing.s4),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(Radius.segment))
                        .background(if (isSelected) colors.sheet else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon(option),
                        contentDescription = label(option),
                        tint = if (isSelected) colors.accent else colors.muted,
                        modifier = Modifier.size(Sizes.smallIcon),
                    )
                }
            }
        }
    }
}
