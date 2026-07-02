package com.jskaleel.reader.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jskaleel.reader.api.ReaderFontFamily
import com.jskaleel.reader.api.ReaderMargin
import com.jskaleel.reader.api.ReaderTextAlign
import com.jskaleel.reader.api.ReaderTheme
import com.jskaleel.reader.domain.model.ReaderPreferences
import com.jskaleel.reader.api.ReaderLineHeight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisplaySheet(
    preferences: ReaderPreferences,
    brightness: Float,
    colors: ChromeColors,
    onPreferencesChanged: (ReaderPreferences) -> Unit,
    onBrightnessChanged: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.background) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(
                text = "காட்சி அமைப்பு",
                color = colors.onBackground,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                modifier = Modifier.padding(bottom = 16.dp),
            )

            SectionLabel("தீம்", colors)
            ThemeRow(
                selected = preferences.theme,
                accent = colors.accent,
                onSelect = { onPreferencesChanged(preferences.copy(theme = it)) },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = colors.divider)

            SectionLabel("எழுத்துரு", colors)
            SegmentedRow(
                options = listOf(
                    ReaderFontFamily.ORIGINAL,
                    ReaderFontFamily.SANS,
                    ReaderFontFamily.SERIF,
                    ReaderFontFamily.DYSLEXIC,
                ),
                selected = preferences.fontFamily,
                labels = mapOf(
                    ReaderFontFamily.ORIGINAL to "மூலம்",
                    ReaderFontFamily.SANS to "Sans",
                    ReaderFontFamily.SERIF to "Serif",
                    ReaderFontFamily.DYSLEXIC to "Dyslexic",
                ),
                colors = colors,
                onSelect = { onPreferencesChanged(preferences.copy(fontFamily = it)) },
            )

            SectionSpacer()
            SectionLabel("எழுத்து அளவு", colors)
            FontSizeStepper(
                sizePt = preferences.fontSizePt,
                colors = colors,
                onSizeChanged = { onPreferencesChanged(preferences.copy(fontSizePt = it)) },
            )

            SectionSpacer()
            SectionLabel("வரி இடைவெளி", colors)
            SegmentedRow(
                options = listOf(ReaderLineHeight.TIGHT, ReaderLineHeight.NORMAL, ReaderLineHeight.LOOSE),
                selected = preferences.lineHeight,
                labels = mapOf(
                    ReaderLineHeight.TIGHT to "இறுக்கம்",
                    ReaderLineHeight.NORMAL to "இயல்பு",
                    ReaderLineHeight.LOOSE to "தளர்வு",
                ),
                colors = colors,
                onSelect = { onPreferencesChanged(preferences.copy(lineHeight = it)) },
            )

            SectionSpacer()
            SectionLabel("சீரமைப்பு", colors)
            SegmentedRow(
                options = listOf(
                    ReaderTextAlign.START,
                    ReaderTextAlign.JUSTIFY,
                    ReaderTextAlign.CENTER,
                    ReaderTextAlign.END,
                ),
                selected = preferences.textAlign,
                labels = mapOf(
                    ReaderTextAlign.START to "இடது",
                    ReaderTextAlign.JUSTIFY to "நேர்",
                    ReaderTextAlign.CENTER to "மையம்",
                    ReaderTextAlign.END to "வலது",
                ),
                colors = colors,
                onSelect = { onPreferencesChanged(preferences.copy(textAlign = it)) },
            )

            SectionSpacer()
            SectionLabel("விளிம்பு", colors)
            SegmentedRow(
                options = listOf(ReaderMargin.SMALL, ReaderMargin.MEDIUM, ReaderMargin.LARGE),
                selected = preferences.margin,
                labels = mapOf(
                    ReaderMargin.SMALL to "சிறிய",
                    ReaderMargin.MEDIUM to "நடுத்தர",
                    ReaderMargin.LARGE to "பெரிய",
                ),
                colors = colors,
                onSelect = { onPreferencesChanged(preferences.copy(margin = it)) },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = colors.divider)

            SectionLabel("ஒளிர்வு", colors)
            BrightnessSlider(
                brightness = brightness,
                accent = colors.accent,
                onChanged = onBrightnessChanged,
            )
        }
    }
}

@Composable
private fun SectionSpacer() = androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 16.dp))

@Composable
private fun SectionLabel(text: String, colors: ChromeColors) {
    Text(
        text = text,
        color = colors.onBackgroundMuted,
        fontSize = 12.sp,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun ThemeRow(selected: ReaderTheme, accent: Color, onSelect: (ReaderTheme) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        ThemeDot(ReaderTheme.LIGHT, Color(0xFFFFFFFF), selected, accent, onSelect)
        ThemeDot(ReaderTheme.SEPIA, Color(0xFFF4ECD8), selected, accent, onSelect)
        ThemeDot(ReaderTheme.DARK, Color(0xFF1C1C1E), selected, accent, onSelect)
        ThemeDot(ReaderTheme.BLACK, Color(0xFF000000), selected, accent, onSelect)
    }
}

@Composable
private fun ThemeDot(
    theme: ReaderTheme,
    swatch: Color,
    selected: ReaderTheme,
    accent: Color,
    onSelect: (ReaderTheme) -> Unit,
) {
    val isSelected = theme == selected
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.selectable(selected = isSelected, onClick = { onSelect(theme) }),
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(swatch)
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) accent else Color(0x33000000),
                    shape = CircleShape,
                ),
        )
    }
}

@Composable
private fun <T> SegmentedRow(
    options: List<T>,
    selected: T,
    labels: Map<T, String>,
    colors: ChromeColors,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Text(
                text = labels[option] ?: option.toString(),
                color = if (isSelected) colors.background else colors.onBackground,
                fontSize = 13.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .then(if (isSelected) Modifier.background(colors.accent) else Modifier)
                    .selectable(selected = isSelected, onClick = { onSelect(option) })
                    .padding(vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun FontSizeStepper(sizePt: Int, colors: ChromeColors, onSizeChanged: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        IconButton(
            onClick = { onSizeChanged((sizePt - 1).coerceAtLeast(ReaderPreferences.FONT_SIZE_MIN)) },
            enabled = sizePt > ReaderPreferences.FONT_SIZE_MIN,
        ) {
            Icon(Icons.Filled.Remove, contentDescription = "Decrease font size", tint = colors.onBackground)
        }
        Text(text = "${sizePt}pt", color = colors.onBackground, fontSize = 15.sp)
        IconButton(
            onClick = { onSizeChanged((sizePt + 1).coerceAtMost(ReaderPreferences.FONT_SIZE_MAX)) },
            enabled = sizePt < ReaderPreferences.FONT_SIZE_MAX,
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Increase font size", tint = colors.onBackground)
        }
    }
}

@Composable
private fun BrightnessSlider(brightness: Float, accent: Color, onChanged: (Float) -> Unit) {
    val effectiveValue = if (brightness < 0f) 0.7f else brightness
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.LightMode, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Slider(
            value = effectiveValue,
            onValueChange = onChanged,
            valueRange = 0.35f..1f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
        Icon(
            Icons.Filled.LightMode,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(24.dp),
        )
    }
}
