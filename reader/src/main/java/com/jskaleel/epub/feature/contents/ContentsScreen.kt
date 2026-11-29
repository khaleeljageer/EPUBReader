package com.jskaleel.epub.feature.contents

import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.component.ReaderIconButton
import com.jskaleel.epub.designsystem.preview.ReadingThemePreviewProvider
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.designsystem.theme.Radius
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.Sizes
import com.jskaleel.epub.designsystem.theme.Spacing
import com.jskaleel.epub.designsystem.theme.fill
import com.jskaleel.epub.designsystem.theme.labelRes
import com.jskaleel.epub.designsystem.theme.swatch
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.Bookmark
import com.jskaleel.epub.model.Highlight
import com.jskaleel.epub.model.HighlightColor
import com.jskaleel.epub.model.ReadingTheme
import com.jskaleel.epub.model.TocEntry
import java.io.File

/** Callbacks of the Contents screen. */
internal class ContentsActions(
    val onClose: () -> Unit = {},
    val onTab: (ContentsTab) -> Unit = {},
    val onGoTo: (BookLocation) -> Unit = {},
    val onDeleteBookmark: (Bookmark) -> Unit = {},
    val onEditNote: (HighlightItem) -> Unit = {},
    val onDeleteHighlight: (Highlight) -> Unit = {},
    val onFilter: (HighlightColor?) -> Unit = {},
    val onGoToPage: () -> Unit = {},
    val onExport: () -> Unit = {},
)

@Composable
internal fun ContentsScreen(
    state: ContentsUiState,
    tab: ContentsTab,
    actions: ContentsActions,
    modifier: Modifier = Modifier,
) {
    val colors = ReaderTheme.colors
    Column(modifier.fillMaxSize().background(colors.page)) {
        ContentsHeader(state, actions.onClose)
        ContentsTabs(state, tab, actions.onTab)
        Box(Modifier.weight(1f)) {
            when (tab) {
                ContentsTab.CONTENTS -> TocList(state.toc, actions.onGoTo)
                ContentsTab.BOOKMARKS -> BookmarkList(state.bookmarks, actions)
                ContentsTab.NOTES -> NoteList(state.notes, actions)
                ContentsTab.HIGHLIGHTS -> HighlightList(state, actions)
            }
        }
        HorizontalDivider(thickness = Sizes.divider, color = colors.divider)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.s12),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s12),
        ) {
            OutlinedButton(
                onClick = actions.onGoToPage,
                enabled = state.pageCount != null,
                modifier = Modifier.weight(1f).heightIn(min = Sizes.touchTarget),
            ) { Text(stringResource(R.string.epub_go_to_page_ellipsis), color = colors.text) }
            Button(
                onClick = actions.onExport,
                enabled = state.highlights.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier.weight(1f).heightIn(min = Sizes.touchTarget),
            ) { Text(stringResource(R.string.epub_export_notes)) }
        }
    }
}

@Composable
private fun ContentsHeader(state: ContentsUiState, onClose: () -> Unit) {
    val colors = ReaderTheme.colors
    val typography = ReaderTheme.typography
    Row(
        modifier = Modifier.padding(start = Spacing.screenHorizontal, top = Spacing.s8, end = Spacing.s8),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s14),
    ) {
        Cover(state.coverPath, state.title, Modifier.padding(top = Spacing.s8))
        Column(Modifier.weight(1f).padding(top = Spacing.s14), verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
            Text(
                text = state.title,
                style = typography.bookTitleLarge,
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            val chapters = pluralStringResource(R.plurals.epub_chapter_count, state.chapterCount, state.chapterCount)
            Text(
                text = listOfNotNull(state.author?.takeIf { it.isNotBlank() }, chapters).joinToString(" · "),
                style = typography.label,
                fontWeight = FontWeight.Normal,
                color = colors.muted,
            )
            val reading = when {
                state.currentChapterTitle != null -> stringResource(
                    R.string.epub_reading_titled_chapter,
                    state.currentChapterTitle,
                )

                state.currentChapter != null -> stringResource(R.string.epub_reading_chapter, state.currentChapter)

                else -> null
            }
            reading?.let {
                Text(
                    it,
                    style = typography.label,
                    color = colors.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ReaderIconButton(Icons.Rounded.Close, stringResource(R.string.epub_cd_close_contents), onClose)
    }
}

@Composable
private fun Cover(path: String?, title: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(Radius.cover)
    Box(
        modifier = modifier
            .size(Sizes.coverWidth, Sizes.coverHeight)
            .clip(shape)
            .background(ReaderTheme.colors.chip),
        contentAlignment = Alignment.Center,
    ) {
        if (path != null) {
            AsyncImage(
                model = File(path),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = title,
                style = ReaderTheme.typography.caption.copy(fontSize = 9.sp, lineHeight = 10.sp),
                color = ReaderTheme.colors.muted,
                maxLines = 4,
                modifier = Modifier.padding(Spacing.s4),
            )
        }
    }
}

@Composable
private fun ContentsTabs(state: ContentsUiState, selected: ContentsTab, onTab: (ContentsTab) -> Unit) {
    val colors = ReaderTheme.colors
    val labels = listOf(
        ContentsTab.CONTENTS to stringResource(R.string.epub_tab_contents),
        ContentsTab.BOOKMARKS to stringResource(R.string.epub_tab_bookmarks, state.bookmarks.size),
        ContentsTab.NOTES to stringResource(R.string.epub_tab_notes, state.notes.size),
        ContentsTab.HIGHLIGHTS to stringResource(R.string.epub_tab_highlights, state.highlights.size),
    )
    SecondaryTabRow(
        selectedTabIndex = selected.ordinal,
        modifier = Modifier.padding(top = Spacing.s18),
        containerColor = colors.page,
        contentColor = colors.text,
        indicator = {
            TabRowDefaults.SecondaryIndicator(
                modifier = Modifier.tabIndicatorOffset(selected.ordinal),
                color = colors.accent,
            )
        },
        divider = { HorizontalDivider(thickness = Sizes.divider, color = colors.divider) },
    ) {
        labels.forEach { (tab, label) ->
            val isSelected = tab == selected
            Tab(
                selected = isSelected,
                onClick = { onTab(tab) },
                modifier = Modifier.height(Sizes.tabHeight),
                selectedContentColor = colors.accent,
                unselectedContentColor = colors.muted,
            ) {
                Text(
                    text = label,
                    style = ReaderTheme.typography.label,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

private val ListPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
private const val TOC_CONTEXT_ROWS = 2
private const val SWIPE_THRESHOLD = 0.4f

@Composable
private fun TocList(rows: List<TocRow>, onGoTo: (BookLocation) -> Unit) {
    val colors = ReaderTheme.colors
    val listState = rememberLazyListState()
    val currentIndex = rows.indexOfFirst { it.isCurrent }
    // Open with the current chapter in view (a couple of rows of context above it; +1 for the header item).
    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0) listState.scrollToItem((currentIndex + 1 - TOC_CONTEXT_ROWS).coerceAtLeast(0))
    }
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = ListPadding) {
        item {
            Text(
                text = stringResource(R.string.epub_contents_sections).uppercase(),
                style = ReaderTheme.typography.overline,
                color = colors.muted,
                modifier = Modifier.padding(start = Spacing.screenHorizontal, top = Spacing.s14, bottom = Spacing.s6),
            )
        }
        items(rows) { row ->
            val location = row.entry.location
            if (location == null) {
                SectionHeader(row.entry)
            } else {
                TocItem(row, onClick = { onGoTo(location) })
            }
        }
    }
}

@Composable
private fun SectionHeader(entry: TocEntry) {
    Text(
        text = entry.title.uppercase(),
        style = ReaderTheme.typography.overline,
        color = ReaderTheme.colors.muted,
        modifier = Modifier
            .padding(
                start = Spacing.screenHorizontal + Sizes.tocIndentPerLevel * entry.level,
                top = Spacing.s14,
                bottom = Spacing.s6,
            )
            .semantics { heading() },
    )
}

@Composable
private fun TocItem(row: TocRow, onClick: () -> Unit) {
    val colors = ReaderTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.tocRowHeight)
            .background(if (row.isCurrent) colors.accentTint else Color.Transparent)
            .selectable(selected = row.isCurrent, onClick = onClick, role = Role.Button)
            .padding(
                start = Spacing.screenHorizontal + Sizes.tocIndentPerLevel * row.entry.level,
                end = Spacing.screenHorizontal,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s12),
    ) {
        Box(
            Modifier
                .size(Spacing.s6)
                .clip(CircleShape)
                .background(if (row.isCurrent) colors.accent else Color.Transparent),
        )
        Text(
            text = row.entry.title,
            style = ReaderTheme.typography.bookExcerpt.copy(lineHeight = 24.sp),
            fontWeight = if (row.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
            color = colors.text,
            modifier = Modifier.weight(1f).padding(vertical = Spacing.s10),
        )
        row.page?.let {
            Text(
                it.toString(),
                style = ReaderTheme.typography.label,
                fontWeight = FontWeight.Normal,
                color = colors.muted,
            )
        }
    }
}

@Composable
private fun whereAndWhen(chapterTitle: String?, page: Int?, time: Long): String {
    val where = when {
        !chapterTitle.isNullOrBlank() && page != null -> stringResource(
            R.string.epub_quote_chapter_page,
            chapterTitle,
            page,
        )

        page != null -> stringResource(R.string.epub_page_label, page)

        else -> chapterTitle.orEmpty()
    }
    val whenText = DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
    return listOf(where, whenText.toString()).filter { it.isNotBlank() }.joinToString(" · ")
}

@Composable
private fun EmptyState(text: String) {
    Text(
        text = text,
        style = ReaderTheme.typography.body,
        color = ReaderTheme.colors.muted,
        modifier = Modifier.fillMaxWidth().padding(Spacing.screenHorizontal, Spacing.s28),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookmarkList(items: List<BookmarkItem>, actions: ContentsActions) {
    if (items.isEmpty()) return EmptyState(stringResource(R.string.epub_empty_bookmarks))
    val colors = ReaderTheme.colors
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        items(items, key = { it.bookmark.id }) { item ->
            // Not saveable on purpose: a saved "dismissed" state would make an undone bookmark delete itself again.
            val dismissState = remember(item.bookmark.id) {
                SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * SWIPE_THRESHOLD })
            }
            SwipeToDismissBox(
                state = dismissState,
                enableDismissFromStartToEnd = false,
                onDismiss = { value ->
                    if (value ==
                        SwipeToDismissBoxValue.EndToStart
                    ) {
                        actions.onDeleteBookmark(item.bookmark)
                    }
                },
                backgroundContent = { Box(Modifier.fillMaxSize().background(colors.chip)) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.page)
                        .combinedClickable(
                            onClick = { actions.onGoTo(item.bookmark.location) },
                            onLongClick = { actions.onDeleteBookmark(item.bookmark) },
                            onLongClickLabel = stringResource(R.string.epub_action_delete),
                        )
                        .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.s16),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s14),
                ) {
                    Icon(
                        Icons.Rounded.Bookmark,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.padding(top = 2.dp).size(Sizes.smallIcon),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                        Text(
                            whereAndWhen(item.bookmark.chapterTitle, item.page, item.bookmark.createdAt),
                            style = ReaderTheme.typography.caption,
                            color = colors.muted,
                        )
                        Text(
                            text = item.bookmark.excerpt,
                            style = ReaderTheme.typography.bookExcerpt,
                            color = colors.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            HorizontalDivider(thickness = Sizes.divider, color = colors.divider)
        }
    }
}

@Composable
private fun Quote(highlight: Highlight) {
    val colors = ReaderTheme.colors
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(background = highlight.color.fill(colors.isDark))) { append(highlight.text) }
        },
        style = ReaderTheme.typography.bookExcerpt,
        color = colors.text,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteList(items: List<HighlightItem>, actions: ContentsActions) {
    if (items.isEmpty()) return EmptyState(stringResource(R.string.epub_empty_notes))
    val colors = ReaderTheme.colors
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        items(items, key = { it.highlight.id }) { item ->
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { actions.onGoTo(item.highlight.location) },
                            onLongClick = { menuOpen = true },
                        )
                        .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.s16),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s8),
                ) {
                    Text(
                        whereAndWhen(item.highlight.chapterTitle, item.page, item.highlight.updatedAt),
                        style = ReaderTheme.typography.caption,
                        color = colors.muted,
                    )
                    Quote(item.highlight)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                        Icon(
                            Icons.Rounded.ChatBubbleOutline,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.padding(top = 3.dp).size(16.dp),
                        )
                        Text(
                            text = item.highlight.note.orEmpty(),
                            style = ReaderTheme.typography.bookExcerpt.copy(fontSize = 15.sp),
                            color = colors.text,
                        )
                    }
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.epub_action_edit_note)) },
                        onClick = {
                            menuOpen = false
                            actions.onEditNote(item)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.epub_action_delete)) },
                        onClick = {
                            menuOpen = false
                            actions.onDeleteHighlight(item.highlight)
                        },
                    )
                }
            }
            HorizontalDivider(thickness = Sizes.divider, color = colors.divider)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HighlightList(state: ContentsUiState, actions: ContentsActions) {
    val colors = ReaderTheme.colors
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)) {
        item { ColorFilters(state.filter, actions.onFilter) }
        val items = state.filteredHighlights
        if (items.isEmpty()) {
            item {
                val message = if (state.highlights.isEmpty()) {
                    R.string.epub_empty_highlights
                } else {
                    R.string.epub_empty_highlights_colour
                }
                EmptyState(stringResource(message))
            }
        }
        itemsIndexed(items, key = { _, it -> it.highlight.id }) { _, item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { actions.onGoTo(item.highlight.location) },
                        onLongClick = { actions.onDeleteHighlight(item.highlight) },
                        onLongClickLabel = stringResource(R.string.epub_action_delete),
                    )
                    .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.s16),
                verticalArrangement = Arrangement.spacedBy(Spacing.s8),
            ) {
                Text(
                    whereAndWhen(item.highlight.chapterTitle, item.page, item.highlight.createdAt),
                    style = ReaderTheme.typography.caption,
                    color = colors.muted,
                )
                Quote(item.highlight)
            }
            HorizontalDivider(thickness = Sizes.divider, color = colors.divider)
        }
    }
}

@Composable
private fun ColorFilters(selected: HighlightColor?, onFilter: (HighlightColor?) -> Unit) {
    val options: List<HighlightColor?> = listOf(null) + HighlightColor.entries
    FlowRow(
        modifier = Modifier.padding(
            start = Spacing.screenHorizontal,
            end = Spacing.screenHorizontal,
            bottom = Spacing.s8,
        )
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
        verticalArrangement = Arrangement.spacedBy(Spacing.s8),
    ) {
        options.forEach { option ->
            FilterPill(
                label = option?.let { stringResource(it.labelRes) } ?: stringResource(R.string.epub_filter_all),
                dot = option?.swatch,
                selected = option == selected,
                onClick = { onFilter(option) },
            )
        }
    }
}

@Composable
private fun FilterPill(label: String, dot: Color?, selected: Boolean, onClick: () -> Unit) {
    val colors = ReaderTheme.colors
    val shape = CircleShape
    Row(
        modifier = Modifier
            .heightIn(min = Sizes.touchTarget)
            .padding(vertical = Spacing.s6)
            .clip(shape)
            .background(if (selected) colors.accentTint else colors.chip)
            .border(Sizes.divider, if (selected) colors.accent else Color.Transparent, shape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = Spacing.s14),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s6),
    ) {
        if (dot != null) Box(Modifier.size(Spacing.s10).clip(CircleShape).background(dot))
        Text(label, style = ReaderTheme.typography.label, fontWeight = FontWeight.Normal, color = colors.text)
        Spacer(Modifier.width(0.dp))
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun ContentsPreview(@PreviewParameter(ReadingThemePreviewProvider::class) theme: ReadingTheme) {
    val location = BookLocation("{}")
    EpubTheme(theme) {
        ContentsScreen(
            state = ContentsUiState(
                title = "தீர்க்கதரிசி",
                author = "கலீல் ஜிப்ரான்",
                chapterCount = 28,
                currentChapter = 2,
                toc = listOf(
                    TocRow(TocEntry("பொது முன்னுரை", 0, location, "a"), 4, false),
                    TocRow(TocEntry("1. தோற்றுவாய்", 0, location, "b"), 7, true),
                    TocRow(TocEntry("2. அன்பு", 0, location, "c"), 11, false),
                ),
                pageCount = 86,
            ),
            tab = ContentsTab.CONTENTS,
            actions = ContentsActions(),
        )
    }
}
