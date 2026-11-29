package com.jskaleel.epub.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.core.os.ConfigurationCompat
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.theme.Motion
import com.jskaleel.epub.designsystem.theme.Radius
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Sizes
import com.jskaleel.epub.designsystem.theme.Spacing
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** Rounded group that holds several [SettingStepper] rows (Appearance sheet, Listen player). */
@Composable
internal fun SettingGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.settingGroup))
            .background(ReaderTheme.colors.chip)
            .padding(horizontal = Spacing.s14, vertical = Spacing.s6),
        verticalArrangement = Arrangement.spacedBy(Spacing.s6),
        content = content,
    )
}

/**
 * label · − · value · + (CLAUDE.md §6.2). Holding a button repeats the step every 120 ms after 400 ms.
 * The − button is disabled at the minimum and + at the maximum. Value changes are announced politely.
 *
 * @param valueText the formatted value ("18", "1.8", "1.25×").
 */
@Composable
internal fun SettingStepper(
    label: String,
    value: Double,
    valueText: String,
    spec: StepperSpec,
    onValueChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    val typography = ReaderTheme.typography
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.ROOT
    val spokenLabel = label.lowercase(locale)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.stepperRowMinHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s10),
    ) {
        Text(text = label, modifier = Modifier.weight(1f), style = typography.settingLabel, color = colors.text)
        StepperButton(
            icon = Icons.Rounded.Remove,
            contentDescription = stringResource(R.string.epub_cd_decrease, spokenLabel),
            enabled = StepperMath.canDecrement(value, spec),
            onStep = { currentOnValueChange(StepperMath.decrement(currentValue, spec)) },
        )
        Text(
            text = valueText,
            modifier = Modifier
                .width(Sizes.stepperValueWidth)
                .semantics { liveRegion = LiveRegionMode.Polite },
            style = typography.value,
            color = colors.text,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        StepperButton(
            icon = Icons.Rounded.Add,
            contentDescription = stringResource(R.string.epub_cd_increase, spokenLabel),
            enabled = StepperMath.canIncrement(value, spec),
            onStep = { currentOnValueChange(StepperMath.increment(currentValue, spec)) },
        )
    }
}

/** Remembers whether the current press already stepped by repeating, so the release click is skipped. */
private class RepeatTracker {
    var repeated: Boolean = false
}

private const val DISABLED_ALPHA = 0.4f

@Composable
private fun StepperButton(icon: ImageVector, contentDescription: String, enabled: Boolean, onStep: () -> Unit) {
    val colors = ReaderTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val currentOnStep by rememberUpdatedState(onStep)
    val tracker = remember { RepeatTracker() }

    LaunchedEffect(interactionSource, enabled) {
        tracker.repeated = false
        if (!enabled) return@LaunchedEffect
        interactionSource.interactions.collectLatest { interaction ->
            if (interaction is PressInteraction.Press) {
                tracker.repeated = false
                delay(Motion.STEPPER_REPEAT_DELAY_MILLIS)
                while (true) {
                    tracker.repeated = true
                    currentOnStep()
                    delay(Motion.STEPPER_REPEAT_INTERVAL_MILLIS)
                }
            }
        }
    }

    FilledTonalIconButton(
        onClick = {
            if (tracker.repeated) tracker.repeated = false else currentOnStep()
        },
        enabled = enabled,
        modifier = Modifier.size(Sizes.stepperButton),
        interactionSource = interactionSource,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = colors.accentTint,
            contentColor = colors.accent,
            disabledContainerColor = colors.accentTint.copy(alpha = colors.accentTint.alpha * DISABLED_ALPHA),
            disabledContentColor = colors.accent.copy(alpha = DISABLED_ALPHA),
        ),
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, modifier = Modifier.size(Sizes.smallIcon))
    }
}
