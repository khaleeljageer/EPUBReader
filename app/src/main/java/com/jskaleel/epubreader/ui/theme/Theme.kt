package com.jskaleel.epubreader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.MaterialTheme
import androidx.compose.material.lightColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf

private val LightColorPalette = lightColors(
    primary = AppColor.DarkBlue,
    primaryVariant = AppColor.LightBlue,
    secondary = AppColor.DarkBlue,
    secondaryVariant = AppColor.LightBlue,
    onBackground = AppColor.Grey
)

val LocalAppColors = compositionLocalOf { lightAppColors() }


@Composable
fun EPUBReaderTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val appColors = lightAppColors()

    CompositionLocalProvider(
        LocalAppColors provides appColors,
    ) {
        MaterialTheme(
            colors = LightColorPalette,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}