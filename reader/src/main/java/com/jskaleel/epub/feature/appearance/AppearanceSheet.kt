package com.jskaleel.epub.feature.appearance

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.component.FontChip
import com.jskaleel.epub.designsystem.component.IconSegmentedControl
import com.jskaleel.epub.designsystem.component.SettingGroup
import com.jskaleel.epub.designsystem.component.SettingStepper
import com.jskaleel.epub.designsystem.component.SheetHandle
import com.jskaleel.epub.designsystem.component.StepperSpec
import com.jskaleel.epub.designsystem.component.ThemeSwatch
import com.jskaleel.epub.designsystem.preview.ReadingThemePreviewProvider
import com.jskaleel.epub.designsystem.theme.Elevation
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.designsystem.theme.Radius
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Sizes
import com.jskaleel.epub.designsystem.theme.Spacing
import com.jskaleel.epub.designsystem.theme.icon
import com.jskaleel.epub.designsystem.theme.labelRes
import com.jskaleel.epub.feature.reader.DoNotDisturb
import com.jskaleel.epub.model.BookFont
import com.jskaleel.epub.model.ReaderSettings
import com.jskaleel.epub.model.ReaderTextAlign
import com.jskaleel.epub.model.ReadingTheme
import com.jskaleel.epub.model.SettingRange
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * The Appearance sheet (features 8–13). No scrim, so the page stays visible and every change shows on it live;
 * tapping the page dismisses the sheet without turning the page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppearanceSheet(onDismiss: () -> Unit, viewModel: AppearanceViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Hidden or fully expanded only: the sheet is short enough to show in full.
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val dnd = remember(context) { DoNotDisturb(context) }
    val dndSupported = remember(dnd) { dnd.isSupported }
    var dndAccess by remember { mutableStateOf(dnd.hasAccess) }
    // The user may grant (or revoke) access in Settings and come back with the sheet still open.
    LifecycleResumeEffect(dnd) {
        dndAccess = dnd.hasAccess
        onPauseOrDispose { }
    }
    val current = state ?: return

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = Radius.sheetTop, topEnd = Radius.sheetTop),
        containerColor = ReaderTheme.colors.sheet,
        contentColor = ReaderTheme.colors.text,
        tonalElevation = 0.dp,
        scrimColor = Color.Transparent,
        dragHandle = { SheetHandle(Modifier.padding(top = Spacing.s8)) },
    ) {
        AppearanceSheetContent(
            state = current,
            onChange = viewModel::update,
            onReset = viewModel::reset,
            distractionFree = if (dndSupported) {
                DistractionFreeUi(
                    hasAccess = dndAccess,
                    onToggle = { on ->
                        viewModel.update { it.copy(distractionFree = on) }
                        if (on && !dndAccess) dnd.requestAccess(context)
                    },
                    onAllow = { dnd.requestAccess(context) },
                )
            } else {
                null
            },
            onDone = {
                scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
            },
        )
    }
}

/** The distraction-free row; null hides it (the device has no Do Not Disturb access settings). */
internal class DistractionFreeUi(val hasAccess: Boolean, val onToggle: (Boolean) -> Unit, val onAllow: () -> Unit)

private fun SettingRange.toSpec() = StepperSpec(min = min, max = max, step = step)

private fun Double.oneDecimal(): String = String.format(Locale.ROOT, "%.1f", this)

@Composable
internal fun AppearanceSheetContent(
    state: AppearanceUiState,
    onChange: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    distractionFree: DistractionFreeUi? = null,
) {
    val colors = ReaderTheme.colors
    val typography = ReaderTheme.typography
    val settings = state.settings
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = Sizes.sheetMaxHeight)
            .verticalScroll(rememberScrollState())
            .padding(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, bottom = Spacing.s28),
        verticalArrangement = Arrangement.spacedBy(Spacing.s18),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.epub_appearance),
                style = typography.titleMedium,
                color = colors.text,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            TextButton(onClick = onReset) {
                Text(stringResource(R.string.epub_reset), style = typography.settingLabel, color = colors.muted)
            }
            TextButton(onClick = onDone) {
                Text(
                    text = stringResource(R.string.epub_done),
                    style = typography.settingLabel.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.accent,
                )
            }
        }

        Section(stringResource(R.string.epub_background)) {
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
                ReadingTheme.entries.forEach { theme ->
                    ThemeSwatch(theme, theme == settings.theme, { onChange { it.copy(theme = theme) } })
                }
            }
        }

        Section(stringResource(R.string.epub_font)) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
            ) {
                BookFont.entries.forEach { font ->
                    FontChip(font, font == settings.font, { onChange { it.copy(font = font) } })
                }
            }
        }

        SettingGroup {
            SettingStepper(
                label = stringResource(R.string.epub_font_size),
                value = settings.fontSizeSp.toDouble(),
                valueText = settings.fontSizeSp.toString(),
                spec = state.ranges.fontSize.toSpec(),
                onValueChange = { value -> onChange { it.copy(fontSizeSp = value.toInt()) } },
            )
            SettingStepper(
                label = stringResource(R.string.epub_line_spacing),
                value = settings.lineHeight,
                valueText = settings.lineHeight.oneDecimal(),
                spec = state.ranges.lineHeight.toSpec(),
                onValueChange = { value -> onChange { it.copy(lineHeight = value) } },
            )
            SettingStepper(
                label = stringResource(R.string.epub_letter_spacing),
                value = settings.letterSpacingSp,
                valueText = settings.letterSpacingSp.oneDecimal(),
                spec = state.ranges.letterSpacing.toSpec(),
                onValueChange = { value -> onChange { it.copy(letterSpacingSp = value) } },
            )
            SettingStepper(
                label = stringResource(R.string.epub_page_margins),
                value = settings.marginDp.toDouble(),
                valueText = settings.marginDp.toString(),
                spec = state.ranges.margin.toSpec(),
                onValueChange = { value -> onChange { it.copy(marginDp = value.toInt()) } },
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s12)) {
            Text(
                text = stringResource(R.string.epub_alignment),
                style = typography.label,
                color = colors.muted,
                modifier = Modifier.width(Sizes.segmentLabelWidth),
            )
            IconSegmentedControl(
                options = ReaderTextAlign.entries,
                selected = settings.align,
                onSelect = { align -> onChange { it.copy(align = align) } },
                groupDescription = stringResource(R.string.epub_text_alignment),
                icon = { it.icon },
                label = { stringResource(it.labelRes) },
                modifier = Modifier.weight(1f),
            )
        }

        if (distractionFree != null) {
            Section(stringResource(R.string.epub_reading)) {
                DistractionFreeRow(enabled = settings.distractionFree, ui = distractionFree)
            }
        }
    }
}

@Composable
private fun DistractionFreeRow(enabled: Boolean, ui: DistractionFreeUi) {
    val colors = ReaderTheme.colors
    val typography = ReaderTheme.typography
    val needsAccess = enabled && !ui.hasAccess
    val summary = when {
        needsAccess -> R.string.epub_distraction_free_needs_access
        else -> R.string.epub_distraction_free_summary
    }
    SettingGroup {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.stepperRowMinHeight)
                .toggleable(value = enabled, role = Role.Switch, onValueChange = ui.onToggle)
                .padding(vertical = Spacing.s6),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s12),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                Text(
                    stringResource(R.string.epub_distraction_free),
                    style = typography.settingLabel,
                    color = colors.text,
                )
                Text(
                    text = stringResource(summary),
                    style = typography.label,
                    color = colors.muted,
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accent,
                    uncheckedThumbColor = colors.muted,
                    uncheckedTrackColor = colors.page,
                    uncheckedBorderColor = colors.muted,
                ),
            )
        }
        if (needsAccess) {
            TextButton(onClick = ui.onAllow, modifier = Modifier.align(Alignment.End)) {
                Text(
                    stringResource(R.string.epub_distraction_free_allow),
                    style = typography.settingLabel,
                    color = colors.accent,
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s10)) {
        Text(
            text = title,
            style = ReaderTheme.typography.label,
            color = ReaderTheme.colors.muted,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

@Preview(widthDp = 390)
@Composable
private fun AppearanceSheetPreview(@PreviewParameter(ReadingThemePreviewProvider::class) theme: ReadingTheme) {
    EpubTheme(theme) {
        Column(Modifier.padding(top = Spacing.s8)) {
            AppearanceSheetContent(
                state = AppearanceUiState(
                    settings = ReaderSettings(theme = theme),
                    ranges = ReaderSettings.Ranges.forLanguage("ta"),
                ),
                onChange = {},
                onReset = {},
                onDone = {},
                distractionFree = DistractionFreeUi(hasAccess = true, onToggle = {}, onAllow = {}),
            )
        }
    }
}
