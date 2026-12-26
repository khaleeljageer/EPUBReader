package com.jskaleel.epub.designsystem.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.unit.dp

/** Spacing scale (CLAUDE.md §5.4). Feature code uses these, never raw numbers. */
internal object Spacing {
    val s4 = 4.dp
    val s6 = 6.dp
    val s8 = 8.dp
    val s10 = 10.dp
    val s12 = 12.dp
    val s14 = 14.dp
    val s16 = 16.dp
    val s18 = 18.dp
    val s20 = 20.dp
    val s24 = 24.dp
    val s28 = 28.dp

    /** Side padding of every screen. */
    val screenHorizontal = s20

    /** Padding inside the reader top bar. */
    val topBarPadding = s4
}

internal object Radius {
    val chip = 12.dp
    val settingGroup = 16.dp
    val sheetTop = 20.dp
    val selectionBar = 16.dp
    val quoteBox = 12.dp
    val voiceCard = 14.dp
    val segment = 9.dp
    val cover = 4.dp
    val ttsSentence = 3.dp
    val sheetHandle = 3.dp
}

internal object Sizes {
    val touchTarget = 48.dp
    val icon = 24.dp
    val smallIcon = 20.dp

    val topBarHeight = 56.dp
    val divider = 1.dp

    val swatch = 44.dp
    val swatchRingGap = 2.dp
    val swatchRing = 2.dp
    val colorDot = 24.dp
    val colorDotRing = 2.dp

    val stepperButton = 44.dp
    val stepperValueWidth = 56.dp
    val stepperRowMinHeight = 56.dp

    val fontChipMinWidth = 96.dp
    val fontChipHeight = 68.dp
    val selectedBorder = 2.dp

    val segmentHeight = 40.dp
    val segmentLabelWidth = 92.dp

    val pillHeight = 44.dp
    val sheetHandleWidth = 36.dp
    val sheetHandleHeight = 5.dp
    val sheetMaxHeight = 600.dp

    val ribbonWidth = 22.dp
    val ribbonHeight = 34.dp
    val ribbonEndOffset = 28.dp

    val pageInsetTop = 84.dp
    val pageInsetBottom = 64.dp
    val pageCounterBottom = 22.dp
    val readingColumnMaxWidth = 680.dp

    val coverWidth = 52.dp
    val coverHeight = 76.dp
    val tabHeight = 48.dp
    val tocRowHeight = 52.dp
    val tocIndentPerLevel = 16.dp
    val searchFieldHeight = 44.dp
    val selectionBarHeight = 64.dp

    /** With the colour dots in a row of their own, above the actions. */
    val selectionBarStackedHeight = 104.dp

    /** Narrower actions than this don't fit their labels, so the bar stacks. */
    val selectionActionMinWidth = 44.dp
    val selectionDotTarget = 44.dp
    val selectionDotWidth = 36.dp
    val selectionBarMaxWidth = 480.dp
    val selectionActionHeight = 52.dp
    val selectionDividerHeight = 32.dp
    val selectionPointerWidth = 18.dp
    val selectionPointerHeight = 10.dp
    val noteDot = 26.dp
    val dictionaryMessageMinHeight = 160.dp
    val playButton = 64.dp
    val voiceCardHeight = 52.dp
    val listenSheetHeight = 488.dp

    /** Contents beside the page on tablets (≥ 840 dp). */
    val contentsPanelWidth = 400.dp
}

internal object Elevation {
    /** Material 3 tonal elevation level 3, used for bottom sheets. */
    val sheet = 6.dp
}

internal object Motion {
    const val PAGE_TURN_MILLIS = 320
    const val TTS_HIGHLIGHT_FADE_MILLIS = 200
    const val STEPPER_REPEAT_DELAY_MILLIS = 400L
    const val STEPPER_REPEAT_INTERVAL_MILLIS = 120L
    const val SETTINGS_DEBOUNCE_MILLIS = 60L
    const val SEARCH_DEBOUNCE_MILLIS = 300L

    /** cubic-bezier(.2, .8, .2, 1) from the design. */
    val Standard: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

    /** False when the user turned on "Remove animations" (animator duration scale 0). */
    fun animationsEnabled(context: Context): Boolean = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) != 0f
}
