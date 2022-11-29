package com.jskaleel.epubreader.ui.theme

import androidx.compose.ui.graphics.Color


object AppColor {
    val LightBlue = Color(0xFF4893FF)
    val DarkBlue = Color(0xFF1160F7)
    val DarkBlue2 = Color(0xFF37517A)
    val Grey = Color(0xFF626680)
    val LightGreen = Color(0xFF4BC54E)
    val DarkGreen = Color(0xFF008000)
    val goldenYellow = Color(0xFF8C6B19)
    val LightGrey = Color(0xFF6B708F)
    val Red = Color(0xFFFF4B55)
    val AmericanSilver = Color(0xFFCACCD5)
}

data class AppColors(
    val success: Color,
    val successVariant: Color,
    val warning: Color,
    val fontVariant: Color,
    val onBackgroundVariant: Color,
    val outline: Color,
    val errorVariant: Color,
)

fun lightAppColors(
    success: Color = AppColor.LightGreen,
    successVariant: Color = AppColor.DarkGreen,
    warning: Color = AppColor.goldenYellow,
    fontVariant: Color = AppColor.DarkBlue2,
    onBackgroundVariant: Color = AppColor.LightGrey,
    outline: Color = AppColor.AmericanSilver,
    error: Color = AppColor.Red,
) = AppColors(
    success = success,
    successVariant = successVariant,
    warning = warning,
    fontVariant = fontVariant,
    onBackgroundVariant = onBackgroundVariant,
    outline = outline,
    errorVariant = error,
)