package com.jskaleel.reader.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Renders the full 4-item layout the mockup specifies even though only "Display" is wired yet
 * — TOC/Marks land in Phase 5/6, TTS in Phase 7. Shipping the final layout now (with the
 * not-yet-wired icons disabled rather than absent) means the toolbar never visually shifts as
 * later phases land.
 */
@Composable
fun ReaderBottomToolbar(
    colors: ChromeColors,
    onOpenDisplay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        ToolbarItem(
            icon = Icons.Filled.List,
            label = "உள்ளடக்கம்",
            enabled = false, // Phase 5
            colors = colors,
            onClick = {},
        )
        ToolbarItem(
            icon = Icons.Filled.TextFields,
            label = "காட்சி",
            enabled = true,
            colors = colors,
            onClick = onOpenDisplay,
        )
        ToolbarItem(
            icon = Icons.Filled.VolumeUp,
            label = "வாசி",
            enabled = false, // Phase 7
            colors = colors,
            onClick = {},
        )
        ToolbarItem(
            icon = Icons.Filled.Bookmarks,
            label = "குறிப்புகள்",
            enabled = false, // Phase 6
            colors = colors,
            onClick = {},
        )
    }
}

@Composable
private fun ToolbarItem(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    colors: ChromeColors,
    onClick: () -> Unit,
) {
    val tint = if (enabled) colors.onBackground else colors.onBackgroundMuted
    TextButton(onClick = onClick, enabled = enabled) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)) {
            Icon(icon, contentDescription = label, tint = tint)
            Text(
                text = label,
                color = tint,
                fontSize = 11.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }
    }
}
