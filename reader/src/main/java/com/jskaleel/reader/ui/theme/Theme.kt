package com.jskaleel.reader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.MaterialTheme
import androidx.compose.material.lightColors
import androidx.compose.runtime.Composable

private val LightColorPalette = lightColors(
    primary = AppColor.DarkBlue,
    primaryVariant = AppColor.LightBlue,
    secondary = AppColor.DarkBlue,
    secondaryVariant = AppColor.LightBlue,
    onBackground = AppColor.Grey
)

@Composable
fun EPUBReaderTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colors = LightColorPalette,
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}