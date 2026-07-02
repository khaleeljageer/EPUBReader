/*
 * The floating card shown when text is selected (create mode) or an existing highlight is
 * tapped (edit mode). Rendered as a centered Popup rather than anchored to the exact selection
 * rectangle: getting a pixel-accurate anchor over the navigator's WebView is fragile across
 * devices, and a centered card is predictable and always fully on-screen. Anchoring to the
 * selection rect is a possible refinement once the passive-selection plumbing is verified on a
 * real device (see the Phase 6 caveats in ARCHITECTURE.md).
 */
package com.jskaleel.reader.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

@Composable
fun HighlightPopover(
    colors: ChromeColors,
    isEditingExisting: Boolean,
    onColorPicked: (Long) -> Unit,
    onNote: () -> Unit,
    onCopy: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    Popup(
        alignment = Alignment.Center,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.surface,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HighlightSwatches.all.forEach { tint ->
                    ColorSwatch(tint = tint, onClick = { onColorPicked(tint) })
                }

                Spacer(Modifier.size(4.dp))

                IconButton(onClick = onNote) {
                    Icon(Icons.Filled.EditNote, contentDescription = "Add note", tint = colors.onBackground)
                }
                IconButton(onClick = onCopy) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", tint = colors.onBackground)
                }
                if (isEditingExisting) {
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove highlight", tint = colors.onBackground)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(tint: Long, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color(tint))
                .border(1.dp, Color(0x33000000), CircleShape),
        )
    }
}
