package com.jskaleel.epub.feature.listen

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.component.ReaderIconButton
import com.jskaleel.epub.designsystem.component.SettingGroup
import com.jskaleel.epub.designsystem.component.SettingStepper
import com.jskaleel.epub.designsystem.component.StepperSpec
import com.jskaleel.epub.designsystem.preview.ReadingThemePreviewProvider
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.designsystem.theme.Motion
import com.jskaleel.epub.designsystem.theme.Radius
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Sizes
import com.jskaleel.epub.designsystem.theme.Spacing
import com.jskaleel.epub.engine.tts.ReadAlongParagraph
import com.jskaleel.epub.engine.tts.Sentence
import com.jskaleel.epub.engine.tts.TtsProblem
import com.jskaleel.epub.engine.tts.TtsVoice
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.ReadingTheme
import com.jskaleel.epub.model.TtsSettings
import java.math.BigDecimal
import java.util.Locale

internal class ListenActions(
    val onBack: () -> Unit = {},
    val onTogglePlay: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onSentence: (Sentence) -> Unit = {},
    val onToggleHighlight: () -> Unit = {},
    val onSpeed: (Double) -> Unit = {},
    val onPitch: (Double) -> Unit = {},
    val onVoice: (VoiceOption) -> Unit = {},
    val onReset: () -> Unit = {},
)

/** "1×", "1.25×", "0.5×". */
internal fun formatSpeed(speed: Double): String = BigDecimal.valueOf(speed).stripTrailingZeros().toPlainString() + "×"

@Composable
internal fun ListenScreen(state: ListenUiState, actions: ListenActions, modifier: Modifier = Modifier) {
    val colors = ReaderTheme.colors
    Column(modifier.fillMaxSize().background(colors.page)) {
        ListenHeader(state, actions)
        Box(Modifier.weight(1f)) {
            ReadAlongText(state, actions.onSentence)
        }
        PlayerSheet(state, actions)
    }
}

@Composable
private fun ListenHeader(state: ListenUiState, actions: ListenActions) {
    val colors = ReaderTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.topBarPadding, vertical = Spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReaderIconButton(Icons.Rounded.ChevronLeft, stringResource(R.string.epub_cd_back_to_book), actions.onBack)
        Column(Modifier.weight(1f).padding(horizontal = Spacing.s4)) {
            Text(
                text = stringResource(R.string.epub_listening).uppercase(),
                style = ReaderTheme.typography.overline,
                color = colors.muted,
            )
            Text(
                text = state.title,
                style = ReaderTheme.typography.bookTitle,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
        }
        Row(
            modifier = Modifier
                .heightIn(min = Sizes.touchTarget)
                .toggleable(value = state.highlightSentence, role = Role.Checkbox, onValueChange = {
                    actions.onToggleHighlight()
                })
                .padding(horizontal = Spacing.s8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = state.highlightSentence,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(checkedColor = colors.accent, uncheckedColor = colors.muted),
            )
            Text(
                stringResource(R.string.epub_highlight),
                style = ReaderTheme.typography.label,
                color = colors.text,
                modifier = Modifier.padding(start = Spacing.s6),
            )
        }
    }
}

/**
 * The chapter text, one paragraph per item, each sentence tappable. The spoken sentence gets an accent-tint
 * background that fades in over 200 ms, and the list keeps it about a third of the way down.
 */
@Composable
private fun ReadAlongText(state: ListenUiState, onSentence: (Sentence) -> Unit) {
    val colors = ReaderTheme.colors
    val listState = rememberLazyListState()
    val fade = remember { Animatable(0f) }
    val current = state.currentSentence
    val paragraphStarts = remember(state.paragraphs) {
        state.paragraphs.runningFold(0) { acc, p -> acc + p.sentences.size }
    }
    val currentParagraph = current?.let { c ->
        paragraphStarts.indexOfLast { it <= c }.coerceAtMost(state.paragraphs.lastIndex)
    }

    val layouts = remember(state.paragraphs) { mutableStateMapOf<Int, TextLayoutResult>() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val thirdPx = with(LocalDensity.current) { (maxHeight / 3).roundToPx() }
        LaunchedEffect(current) {
            fade.snapTo(0f)
            if (currentParagraph != null && currentParagraph >= 0) {
                // Put the spoken sentence's own line a third of the way down, even inside a long paragraph.
                val firstInParagraph = paragraphStarts[currentParagraph]
                val charOffset = state.paragraphs[currentParagraph].sentences
                    .take(current - firstInParagraph)
                    .sumOf { it.text.length + 1 }
                val lineTop = layouts[currentParagraph]?.let { layout ->
                    layout.getLineTop(layout.getLineForOffset(charOffset.coerceAtMost(layout.layoutInput.text.length)))
                } ?: 0f
                listState.animateScrollToItem(currentParagraph, scrollOffset = lineTop.toInt() - thirdPx)
            }
            fade.animateTo(1f, tween(Motion.TTS_HIGHLIGHT_FADE_MILLIS))
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = Spacing.s24,
                vertical = Spacing.s16,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.s14),
        ) {
            itemsIndexed(state.paragraphs) { index, paragraph ->
                val firstIndex = paragraphStarts[index]
                Text(
                    text = buildAnnotatedString {
                        paragraph.sentences.forEachIndexed { i, sentence ->
                            val isCurrent = state.highlightSentence && firstIndex + i == current
                            val highlight = if (isCurrent) {
                                colors.accentTint.copy(
                                    alpha =
                                        colors.accentTint.alpha * fade.value,
                                )
                            } else {
                                Color.Transparent
                            }
                            // Plain text: sentences are tappable but must not look like links.
                            val link = LinkAnnotation.Clickable(tag = "s${firstIndex + i}", styles = PlainLink) {
                                onSentence(sentence)
                            }
                            withLink(link) {
                                withStyle(SpanStyle(background = highlight)) { append(sentence.text) }
                            }
                            if (i < paragraph.sentences.lastIndex) append(' ')
                        }
                    },
                    style = ReaderTheme.typography.bookExcerpt.copy(
                        fontSize =
                            ReaderTheme.typography.bookExcerpt.fontSize * 1.125f,
                    ),
                    color = colors.text,
                )
            }
        }
    }
}

@Composable
private fun PlayerSheet(state: ListenUiState, actions: ListenActions) {
    val colors = ReaderTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = Sizes.listenSheetHeight)
            .clip(RoundedCornerShape(topStart = Radius.sheetTop, topEnd = Radius.sheetTop))
            .background(colors.sheet)
            .verticalScroll(rememberScrollState())
            .padding(
                start = Spacing.screenHorizontal,
                end = Spacing.screenHorizontal,
                top = Spacing.s16,
                bottom = Spacing.s24,
            ),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        val problem = state.problem
        if (problem is TtsProblem.MissingVoice) {
            MissingVoice(state.language)
            return@Column
        }
        Progress(state, actions.onReset)
        Transport(state, actions)
        SettingGroup {
            SettingStepper(
                label = stringResource(R.string.epub_speed),
                value = state.settings.speed,
                valueText = formatSpeed(state.settings.speed),
                spec = StepperSpec(TtsSettings.SPEED.min, TtsSettings.SPEED.max, TtsSettings.SPEED.step),
                onValueChange = actions.onSpeed,
            )
            SettingStepper(
                label = stringResource(R.string.epub_pitch),
                value = state.settings.pitch,
                valueText = String.format(Locale.ROOT, "%.1f", state.settings.pitch),
                spec = StepperSpec(TtsSettings.PITCH.min, TtsSettings.PITCH.max, TtsSettings.PITCH.step),
                onValueChange = actions.onPitch,
            )
        }
        Voices(state, actions.onVoice)
        if (problem is TtsProblem.Failed) {
            Text(
                stringResource(R.string.epub_tts_failed),
                style = ReaderTheme.typography.bodySmall,
                color = colors.muted,
            )
        }
    }
}

@Composable
private fun Progress(state: ListenUiState, onReset: () -> Unit) {
    val colors = ReaderTheme.colors
    val total = state.sentenceCount
    val current = state.currentSentence?.plus(1)
    LinearProgressIndicator(
        progress = { if (total > 0 && current != null) current.toFloat() / total else 0f },
        modifier = Modifier.fillMaxWidth(),
        color = colors.accent,
        trackColor = colors.divider,
        drawStopIndicator = {},
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        val label = when {
            current != null && state.page != null && state.pageCount != null ->
                stringResource(R.string.epub_sentence_page, current, total, state.page, state.pageCount)

            current != null -> stringResource(R.string.epub_sentence_of, current, total)

            else -> stringResource(R.string.epub_tts_preparing)
        }
        Text(label, style = ReaderTheme.typography.caption, color = colors.muted, modifier = Modifier.weight(1f))
        TextButton(onClick = onReset) {
            Icon(
                Icons.Rounded.Refresh,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                stringResource(R.string.epub_reset),
                style = ReaderTheme.typography.label,
                color = colors.accent,
                modifier = Modifier.padding(start = Spacing.s4),
            )
        }
    }
}

@Composable
private fun Transport(state: ListenUiState, actions: ListenActions) {
    val colors = ReaderTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s28, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReaderIconButton(
            Icons.Rounded.SkipPrevious,
            stringResource(R.string.epub_cd_previous_sentence),
            actions.onPrevious,
        )
        FilledIconButton(
            onClick = actions.onTogglePlay,
            modifier = Modifier.size(Sizes.playButton),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = colors.accent,
                contentColor = colors.onAccent,
            ),
        ) {
            Icon(
                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(
                    if (state.isPlaying) R.string.epub_cd_pause else R.string.epub_cd_play,
                ),
                modifier = Modifier.size(32.dp),
            )
        }
        ReaderIconButton(Icons.Rounded.SkipNext, stringResource(R.string.epub_cd_next_sentence), actions.onNext)
    }
}

@Composable
private fun Voices(state: ListenUiState, onVoice: (VoiceOption) -> Unit) {
    val colors = ReaderTheme.colors
    val languageName = state.language?.let { Locale.forLanguageTag(it).displayName }.orEmpty()
    val selected = state.selectedVoice
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s10)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.epub_voice), style = ReaderTheme.typography.settingLabel, color = colors.text)
            Text(
                text = selected?.let { voiceSummary(languageName, it) }.orEmpty(),
                style = ReaderTheme.typography.caption,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = Spacing.s12),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            state.voices.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                    row.forEach { option ->
                        VoiceCard(option, option.voice.id == selected?.voice?.id, {
                            onVoice(option)
                        }, Modifier.weight(1f))
                    }
                    if (row.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun voiceName(option: VoiceOption): String = when {
    !option.voice.isNatural -> stringResource(R.string.epub_voice_number, option.number)

    option.voice.id.endsWith(
        "male",
    ) && !option.voice.id.endsWith("female") -> stringResource(R.string.epub_voice_natural_male)

    else -> stringResource(R.string.epub_voice_natural_female)
}

@Composable
private fun voiceSummary(languageName: String, option: VoiceOption): String {
    val name = voiceName(option)
    val where =
        stringResource(if (option.voice.requiresNetwork) R.string.epub_voice_online else R.string.epub_voice_offline)
    return listOf(languageName, "$name ($where)").filter { it.isNotBlank() }.joinToString(" · ")
}

@Composable
private fun VoiceCard(option: VoiceOption, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ReaderTheme.colors
    val shape = RoundedCornerShape(Radius.voiceCard)
    val details = when {
        !option.enabled -> stringResource(R.string.epub_voice_needs_internet)

        else -> listOfNotNull(
            stringResource(R.string.epub_voice_on_device_ai).takeIf { option.voice.isNatural },
            stringResource(R.string.epub_voice_high_quality).takeIf {
                option.voice.isHighQuality &&
                    !option.voice.isNatural
            },
            stringResource(
                if (option.voice.requiresNetwork) R.string.epub_voice_online else R.string.epub_voice_offline,
            ),
        ).joinToString(" · ")
    }
    Row(
        modifier = modifier
            .heightIn(min = Sizes.voiceCardHeight)
            .clip(shape)
            .background(if (selected) colors.accentTint else colors.chip)
            .border(
                if (selected) Sizes.selectedBorder else 0.dp,
                if (selected) colors.accent else Color.Transparent,
                shape,
            )
            .selectable(selected = selected, enabled = option.enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Spacing.s12, vertical = Spacing.s6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                voiceName(option),
                style = ReaderTheme.typography.settingLabel,
                color = if (option.enabled) colors.text else colors.muted,
            )
            Text(
                details,
                style = ReaderTheme.typography.caption,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun MissingVoice(language: String?) {
    val colors = ReaderTheme.colors
    val context = LocalContext.current
    val languageName = language?.let { Locale.forLanguageTag(it).displayName }.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s12)) {
        Text(
            stringResource(R.string.epub_tts_missing_title, languageName),
            style = ReaderTheme.typography.titleMedium,
            color = colors.text,
        )
        Text(
            stringResource(R.string.epub_tts_missing_body),
            style = ReaderTheme.typography.bodySmall,
            color = colors.muted,
        )
        Button(
            onClick = { openSafely(context, Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) },
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.touchTarget),
        ) { Text(stringResource(R.string.epub_tts_install_voice)) }
        OutlinedButton(
            onClick = { openSafely(context, Intent(TTS_SETTINGS)) },
            modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.touchTarget),
        ) { Text(stringResource(R.string.epub_tts_open_settings), color = colors.text) }
    }
}

private const val TTS_SETTINGS = "com.android.settings.TTS_SETTINGS"

private val PlainLink = TextLinkStyles(style = SpanStyle())

private fun openSafely(context: Context, intent: Intent) {
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun ListenPreview(@PreviewParameter(ReadingThemePreviewProvider::class) theme: ReadingTheme) {
    val location = BookLocation("{}")
    EpubTheme(theme) {
        ListenScreen(
            state = ListenUiState(
                title = "தீர்க்கதரிசி",
                language = "ta-IN",
                isStarting = false,
                isPlaying = true,
                paragraphs = listOf(
                    ReadAlongParagraph(
                        listOf(
                            Sentence(
                                "அன்பினது வழி கரடுமுரடாகவும் பள்ளத்தாக்குகள் நிறைந்ததாகவும் இருப்பினும்,",
                                location,
                            ),
                            Sentence("அன்பு உங்களை அழைக்கும்போது அதைப் பின்பற்றிச் செல்லுங்கள்.", location),
                        ),
                    ),
                ),
                currentSentence = 1,
                page = 15,
                pageCount = 86,
                voices = listOf(
                    VoiceOption(TtsVoice("a", true, true), 1, true),
                    VoiceOption(TtsVoice("b", true, false), 2, true),
                    VoiceOption(TtsVoice("c", false, false), 3, true),
                ),
            ),
            actions = ListenActions(),
        )
    }
}
