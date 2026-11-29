package com.jskaleel.epub.feature.notes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.component.HighlightColorDot
import com.jskaleel.epub.designsystem.theme.Radius
import com.jskaleel.epub.designsystem.theme.ReaderColors
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Sizes
import com.jskaleel.epub.designsystem.theme.Spacing
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.model.PageRect
import kotlin.math.max
import kotlin.math.roundToInt

/** Where the selection bar goes: above the selection, or below it when there's no room (CLAUDE.md §6.5). */
internal data class BarPlacement(val x: Int, val y: Int, val above: Boolean, val pointerX: Int)

internal object SelectionBarPlacement {
    fun place(
        anchor: PageRect,
        barWidth: Int,
        barHeight: Int,
        containerWidth: Int,
        containerHeight: Int,
        minTop: Int,
        margin: Int,
        gap: Int,
        pointerInset: Int,
    ): BarPlacement {
        val aboveY = anchor.top.roundToInt() - gap - barHeight
        val belowY = anchor.bottom.roundToInt() + gap
        val fitsAbove = aboveY >= minTop
        val fitsBelow = belowY + barHeight <= containerHeight
        val above = fitsAbove || !fitsBelow
        val y = if (above) max(aboveY, minTop) else belowY
        val centerX = anchor.centerX.roundToInt()
        val maxX = max(margin, containerWidth - margin - barWidth)
        val x = (centerX - barWidth / 2).coerceIn(margin, maxX)
        val pointerX = (centerX - x).coerceIn(pointerInset, max(pointerInset, barWidth - pointerInset))
        return BarPlacement(x, y, above, pointerX)
    }
}

/**
 * The dark floating bar over selected text or a tapped highlight: four colour dots, then Note (or Edit note),
 * Copy, Speak, Search, and Delete for an existing highlight. Positioned relative to [anchor] (in this overlay's
 * coordinates), with a pointer toward it.
 */
@Composable
internal fun SelectionBarOverlay(
    anchor: PageRect,
    minTop: Dp,
    selectedColor: HighlightColor?,
    isExistingHighlight: Boolean,
    onColor: (HighlightColor) -> Unit,
    onNote: () -> Unit,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onSearch: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            SelectionBar(selectedColor, isExistingHighlight, onColor, onNote, onCopy, onSpeak, onSearch, onDelete)
            Pointer(pointingDown = true)
            Pointer(pointingDown = false)
        },
    ) { measurables, constraints ->
        val margin = Spacing.s8.roundToPx()
        val gap = Sizes.selectionPointerHeight.roundToPx() + Spacing.s4.roundToPx()
        val bar = measurables[0].measure(Constraints(maxWidth = (constraints.maxWidth - 2 * margin).coerceAtLeast(0)))
        val down = measurables[1].measure(Constraints())
        val up = measurables[2].measure(Constraints())
        val placement = SelectionBarPlacement.place(
            anchor = anchor,
            barWidth = bar.width,
            barHeight = bar.height,
            containerWidth = constraints.maxWidth,
            containerHeight = constraints.maxHeight,
            minTop = minTop.roundToPx(),
            margin = margin,
            gap = gap,
            pointerInset = Radius.selectionBar.roundToPx() + down.width / 2,
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            bar.place(placement.x, placement.y)
            val pointerLeft = placement.x + placement.pointerX - down.width / 2
            if (placement.above) {
                down.place(pointerLeft, placement.y + bar.height)
            } else {
                up.place(pointerLeft, placement.y - up.height)
            }
        }
    }
}

@Composable
private fun Pointer(pointingDown: Boolean) {
    Canvas(Modifier.size(Sizes.selectionPointerWidth, Sizes.selectionPointerHeight)) {
        val path = Path().apply {
            if (pointingDown) {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
            } else {
                moveTo(0f, size.height)
                lineTo(size.width, size.height)
                lineTo(size.width / 2f, 0f)
            }
            close()
        }
        drawPath(path, ReaderColors.SelectionBar)
    }
}

@Composable
private fun SelectionBar(
    selectedColor: HighlightColor?,
    isExistingHighlight: Boolean,
    onColor: (HighlightColor) -> Unit,
    onNote: () -> Unit,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onSearch: () -> Unit,
    onDelete: () -> Unit,
) {
    val description = stringResource(R.string.epub_selection_actions)
    // Spans the page like the design; the actions share whatever width is left after the colour dots.
    Row(
        modifier = Modifier
            .widthIn(max = Sizes.selectionBarMaxWidth)
            .fillMaxWidth()
            .height(Sizes.selectionBarHeight)
            .clip(RoundedCornerShape(Radius.selectionBar))
            .background(ReaderColors.SelectionBar)
            .padding(horizontal = Spacing.s8)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.selectableGroup()) {
            HighlightColor.entries.forEach { color ->
                HighlightColorDot(
                    color = color,
                    selected = color == selectedColor,
                    onClick = { onColor(color) },
                    ringColor = ReaderColors.OnSelectionBar,
                    targetSize = Sizes.selectionDotTarget,
                    modifier = Modifier.width(Sizes.selectionDotWidth),
                )
            }
        }
        Box(
            Modifier
                .padding(horizontal = Spacing.s6)
                .width(Sizes.divider)
                .height(Sizes.selectionDividerHeight)
                .background(ReaderColors.SelectionBarDivider),
        )
        BarAction(
            icon = Icons.Rounded.ChatBubbleOutline,
            label = stringResource(
                if (isExistingHighlight) R.string.epub_action_edit_note else R.string.epub_action_note,
            ),
            onClick = onNote,
        )
        BarAction(Icons.Rounded.ContentCopy, stringResource(R.string.epub_action_copy), onCopy)
        BarAction(Icons.AutoMirrored.Rounded.VolumeUp, stringResource(R.string.epub_action_speak), onSpeak)
        BarAction(Icons.Rounded.Search, stringResource(R.string.epub_action_search), onSearch)
        if (isExistingHighlight) {
            BarAction(Icons.Rounded.DeleteOutline, stringResource(R.string.epub_action_delete), onDelete)
        }
    }
}

@Composable
private fun RowScope.BarAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f)
            .height(Sizes.selectionActionHeight)
            .clip(RoundedCornerShape(Spacing.s10))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = ReaderColors.OnSelectionBar,
            modifier = Modifier.size(Sizes.smallIcon),
        )
        BasicText(
            text = label,
            style = ReaderTheme.typography.actionLabel.copy(color = ReaderColors.OnSelectionBar),
            maxLines = 1,
            // Shrinks long labels ("Edit note") on narrow phones instead of cutting them.
            autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 10.sp),
        )
    }
}
