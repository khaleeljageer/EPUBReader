package com.jskaleel.reader.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val RATE_MIN = 0.5f
private const val RATE_MAX = 2.5f

/**
 * The வாசி (read-aloud) bar. Shown pinned to the bottom while TTS is active, replacing the
 * normal bottom toolbar so the two never overlap. Speed range mirrors the controller's clamp
 * (0.5x..2.5x).
 */
@Composable
fun TtsBar(
    isPlaying: Boolean,
    rate: Float,
    colors: ChromeColors,
    onTogglePlayback: () -> Unit,
    onRateChanged: (Float) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(onClick = onTogglePlayback) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = colors.accent,
            )
        }

        Text(
            text = "வாசி",
            color = colors.onBackground,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
        )

        Slider(
            value = rate,
            onValueChange = onRateChanged,
            valueRange = RATE_MIN..RATE_MAX,
            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )

        Text(
            text = "${"%.1f".format(rate)}x",
            color = colors.onBackgroundMuted,
            fontSize = 12.sp,
        )

        IconButton(onClick = onStop) {
            Icon(Icons.Filled.Close, contentDescription = "Stop reading", tint = colors.onBackground)
        }
    }
}
