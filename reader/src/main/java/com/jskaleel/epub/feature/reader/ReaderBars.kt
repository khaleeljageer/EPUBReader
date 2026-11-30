package com.jskaleel.epub.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.component.AccentPillButton
import com.jskaleel.epub.designsystem.component.ReaderIconButton
import com.jskaleel.epub.designsystem.component.ReaderIconToggleButton
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Sizes
import com.jskaleel.epub.designsystem.theme.Spacing
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReaderTopBar(
    title: String,
    author: String?,
    isBookmarked: Boolean,
    onBack: () -> Unit,
    onOpenContents: () -> Unit,
    onOpenSearch: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenAppearance: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    Column(modifier.fillMaxWidth().background(colors.page)) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBarsIgnoringVisibility))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Sizes.topBarHeight)
                .padding(horizontal = Spacing.topBarPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReaderIconButton(Icons.Rounded.ChevronLeft, stringResource(R.string.epub_cd_back_to_library), onBack)
            Column(Modifier.weight(1f).padding(horizontal = Spacing.s4)) {
                Text(
                    text = title,
                    style = ReaderTheme.typography.bookTitle,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!author.isNullOrBlank()) {
                    Text(
                        text = author,
                        style = ReaderTheme.typography.caption,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            ReaderIconButton(
                Icons.AutoMirrored.Rounded.FormatListBulleted,
                stringResource(R.string.epub_cd_table_of_contents),
                onOpenContents,
            )
            ReaderIconButton(Icons.Rounded.Search, stringResource(R.string.epub_cd_search_in_book), onOpenSearch)
            ReaderIconToggleButton(
                checked = isBookmarked,
                onCheckedChange = { onToggleBookmark() },
                icon = Icons.Rounded.BookmarkBorder,
                checkedIcon = Icons.Rounded.Bookmark,
                contentDescription = stringResource(R.string.epub_cd_bookmark_page),
                checkedContentDescription = stringResource(R.string.epub_cd_remove_bookmark),
            )
            AppearanceButton(onOpenAppearance)
        }
        HorizontalDivider(thickness = Sizes.divider, color = colors.divider)
    }
}

/** The "Aa" text button that opens the Appearance sheet. */
@Composable
private fun AppearanceButton(onClick: () -> Unit) {
    val description = stringResource(R.string.epub_cd_appearance)
    Box(
        modifier = Modifier
            .size(Sizes.touchTarget)
            .clip(RoundedCornerShape(Spacing.s10))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.epub_appearance_button),
            style = ReaderTheme.typography.titleMedium.copy(fontSize = 19.sp, letterSpacing = (-0.5).sp),
            fontWeight = FontWeight.SemiBold,
            color = ReaderTheme.colors.text,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReaderBottomBar(
    state: ReaderUiState,
    onScrub: (Float) -> Unit,
    onListen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    var dragging by remember { mutableStateOf<Float?>(null) }
    val count = state.pageCount
    val shownPage = dragging?.let { fraction -> count?.let { (fraction * it).roundToInt().coerceIn(1, it) } }
        ?: state.page
    val label = when {
        shownPage == null || count == null -> ""

        state.chapterTitle != null && dragging == null ->
            stringResource(R.string.epub_titled_chapter_page, state.chapterTitle, shownPage, count)

        state.chapterNumber != null && dragging == null ->
            stringResource(R.string.epub_chapter_page, state.chapterNumber, shownPage, count)

        else -> stringResource(R.string.epub_page_of, shownPage, count)
    }
    val positionLabel = stringResource(R.string.epub_reading_position)
    val sliderDescription = if (shownPage != null && count != null) {
        stringResource(R.string.epub_page_of, shownPage, count)
    } else {
        ""
    }
    val currentOnScrub by rememberUpdatedState(onScrub)
    val sliderState = remember { SliderState(value = state.progression.toFloat()) }
    // Follow the reader while the user isn't dragging.
    LaunchedEffect(state.progression) {
        if (dragging == null) sliderState.value = state.progression.toFloat()
    }

    Column(modifier.fillMaxWidth().background(colors.page)) {
        HorizontalDivider(thickness = Sizes.divider, color = colors.divider)
        Column(
            modifier = Modifier.padding(
                start = Spacing.screenHorizontal,
                end = Spacing.screenHorizontal,
                top = Spacing.s12,
                bottom = Spacing.s24,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.s10),
        ) {
            Slider(
                state = sliderState,
                onValueChange = { value ->
                    sliderState.value = value
                    dragging = value
                },
                onValueChangeFinished = {
                    dragging?.let(currentOnScrub)
                    dragging = null
                },
                enabled = count != null,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accent,
                    activeTrackColor = colors.accent,
                    inactiveTrackColor = colors.divider,
                ),
                modifier = Modifier.semantics {
                    contentDescription = positionLabel
                    stateDescription = sliderDescription
                },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = ReaderTheme.typography.label,
                    fontWeight = FontWeight.Normal,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                AccentPillButton(
                    text = stringResource(R.string.epub_listen),
                    icon = Icons.Rounded.Headphones,
                    onClick = onListen,
                )
            }
        }
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBarsIgnoringVisibility))
    }
}

/** The 22 × 34 dp accent ribbon shown at the top right of a bookmarked page. */
@Composable
internal fun BookmarkRibbon(modifier: Modifier = Modifier) {
    val accent = ReaderTheme.colors.accent
    val description = stringResource(R.string.epub_cd_bookmarked_page)
    Box(
        modifier = modifier
            .size(width = Sizes.ribbonWidth, height = Sizes.ribbonHeight)
            .semantics { contentDescription = description }
            .drawBehind {
                // The design's "M0 0h22v34l-11-8-11 8z", scaled to the box.
                val notchY = size.height * RIBBON_NOTCH
                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width, size.height)
                    lineTo(size.width / 2f, notchY)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(path, accent)
            },
    )
}

private const val RIBBON_NOTCH = 26f / 34f

/** "x of y" pages in the current chapter, near the bottom of the page. */
@Composable
internal fun PageCounter(page: Int, pageCount: Int, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.epub_page_counter, page, pageCount),
        style = ReaderTheme.typography.caption,
        color = ReaderTheme.colors.muted,
        modifier = modifier,
    )
}
