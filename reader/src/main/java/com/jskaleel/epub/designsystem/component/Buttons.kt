package com.jskaleel.epub.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jskaleel.epub.designsystem.theme.Radius
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Sizes
import com.jskaleel.epub.designsystem.theme.Spacing

/** 48 dp icon button tinted with the reading theme's text colour. */
@Composable
internal fun ReaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = ReaderTheme.colors.text,
) {
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = tint)
    }
}

/**
 * On/off icon button (the bookmark toggle). The state is announced as a toggle, the icon and content
 * description switch with it, and the checked icon is drawn in accent.
 */
@Composable
internal fun ReaderIconToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
    checkedIcon: ImageVector,
    contentDescription: String,
    checkedContentDescription: String,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    IconToggleButton(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier) {
        Icon(
            imageVector = if (checked) checkedIcon else icon,
            contentDescription = if (checked) checkedContentDescription else contentDescription,
            tint = if (checked) colors.accent else colors.text,
        )
    }
}

/** Accent-tint pill with an icon and label (the Reader's "Listen" button). */
@Composable
internal fun AccentPillButton(text: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ReaderTheme.colors
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(Sizes.pillHeight)
            .clip(CircleShape)
            .background(colors.accentTint)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.s16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(Sizes.smallIcon),
        )
        Text(
            text = text,
            style = ReaderTheme.typography.label.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = colors.accent,
        )
    }
}

/** Drag handle at the top of a bottom sheet. */
@Composable
internal fun SheetHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(Sizes.sheetHandleWidth)
            .height(Sizes.sheetHandleHeight)
            .clip(RoundedCornerShape(Radius.sheetHandle))
            .background(ReaderTheme.colors.divider),
    )
}
