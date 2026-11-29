package com.jskaleel.epub.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jskaleel.epub.R
import com.jskaleel.epub.designsystem.component.ReaderIconButton
import com.jskaleel.epub.designsystem.preview.ReadingThemePreviewProvider
import com.jskaleel.epub.designsystem.theme.EpubTheme
import com.jskaleel.epub.designsystem.theme.Radius
import com.jskaleel.epub.designsystem.theme.ReaderTheme
import com.jskaleel.epub.designsystem.theme.SearchHitFill
import com.jskaleel.epub.designsystem.theme.Sizes
import com.jskaleel.epub.designsystem.theme.Spacing
import com.jskaleel.epub.designsystem.theme.fill
import com.jskaleel.epub.model.BookLocation
import com.jskaleel.epub.model.ReadingTheme

internal class SearchActions(
    val onBack: () -> Unit = {},
    val onQuery: (String) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onScope: (SearchScope) -> Unit = {},
    val onToggleWholeWord: () -> Unit = {},
    val onOpen: (SearchResult) -> Unit = {},
    val onLoadMore: () -> Unit = {},
)

private const val SNIPPET_CONTEXT = 60
private const val LOAD_MORE_THRESHOLD = 5

@Composable
internal fun SearchScreen(
    state: SearchUiState,
    actions: SearchActions,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    val colors = ReaderTheme.colors
    Column(modifier.fillMaxSize().background(colors.page)) {
        SearchField(state.query, actions, focusRequester)
        FlowRow(
            modifier = Modifier.padding(start = Spacing.s16, end = Spacing.s16, top = Spacing.s4, bottom = Spacing.s12),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
            verticalArrangement = Arrangement.spacedBy(Spacing.s8),
        ) {
            ScopeChip(stringResource(R.string.epub_scope_book), state.scope == SearchScope.BOOK) {
                actions.onScope(SearchScope.BOOK)
            }
            ScopeChip(stringResource(R.string.epub_scope_chapter), state.scope == SearchScope.CHAPTER) {
                actions.onScope(SearchScope.CHAPTER)
            }
            ScopeChip(stringResource(R.string.epub_scope_annotations), state.scope == SearchScope.ANNOTATIONS) {
                actions.onScope(SearchScope.ANNOTATIONS)
            }
            ScopeChip(
                label = stringResource(R.string.epub_whole_word),
                selected = state.wholeWord,
                role = Role.Checkbox,
                onClick = actions.onToggleWholeWord,
            )
        }
        if (state.query.isBlank()) {
            RecentSearches(state.recent, actions.onQuery)
        } else {
            Summary(state)
            Results(state, actions)
        }
    }
}

@Composable
private fun SearchField(query: String, actions: SearchActions, focusRequester: FocusRequester) {
    val colors = ReaderTheme.colors
    val fieldLabel = stringResource(R.string.epub_search_hint)
    val fieldState = rememberTextFieldState(query)
    val currentOnQuery by rememberUpdatedState(actions.onQuery)
    val currentQuery by rememberUpdatedState(query)
    // The field drives the query; outside changes (a recent search, Clear, a query from the selection bar) flow back.
    // Only real edits are reported, so the field's initial text can't overwrite a query set from outside.
    LaunchedEffect(fieldState) {
        snapshotFlow { fieldState.text.toString() }.collect { text -> if (text != currentQuery) currentOnQuery(text) }
    }
    LaunchedEffect(query) {
        if (fieldState.text.toString() != query) fieldState.setTextAndPlaceCursorAtEnd(query)
    }
    Row(
        modifier = Modifier.padding(start = Spacing.s4, end = Spacing.s12, top = Spacing.s8, bottom = Spacing.s8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        ReaderIconButton(Icons.Rounded.ChevronLeft, stringResource(R.string.epub_cd_back_to_book), actions.onBack)
        Row(
            modifier = Modifier
                .weight(1f)
                .height(Sizes.searchFieldHeight)
                .clip(RoundedCornerShape(Radius.chip))
                .background(colors.chip)
                .padding(start = Spacing.s12, end = Spacing.s6),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        fieldLabel,
                        style = ReaderTheme.typography.bookExcerpt.copy(fontSize = 17.sp),
                        color = colors.muted,
                    )
                }
                BasicTextField(
                    state = fieldState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = ReaderTheme.typography.bookExcerpt.copy(fontSize = 17.sp, color = colors.text),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { actions.onSubmit() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .semantics { contentDescription = fieldLabel },
                )
            }
            if (query.isNotEmpty()) {
                val clear = stringResource(R.string.epub_cd_clear_search)
                Box(
                    modifier = Modifier
                        .size(Sizes.touchTarget)
                        .clickable(role = Role.Button, onClick = { actions.onQuery("") })
                        .semantics { contentDescription = clear },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).background(colors.divider),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScopeChip(label: String, selected: Boolean, role: Role = Role.RadioButton, onClick: () -> Unit) {
    val colors = ReaderTheme.colors
    val shape = RoundedCornerShape(50)
    val clickModifier = if (role == Role.Checkbox) {
        Modifier.toggleable(value = selected, role = role, onValueChange = { onClick() })
    } else {
        Modifier.selectable(selected = selected, role = role, onClick = onClick)
    }
    Box(
        modifier = Modifier
            .heightIn(min = Sizes.touchTarget)
            .padding(vertical = Spacing.s6)
            .clip(shape)
            .background(if (selected) colors.accentTint else Color.Transparent)
            .border(Sizes.divider, if (selected) colors.accent else colors.divider, shape)
            .then(clickModifier)
            .padding(horizontal = Spacing.s14),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = ReaderTheme.typography.label,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.accent else colors.text,
        )
    }
}

@Composable
private fun Summary(state: SearchUiState) {
    val colors = ReaderTheme.colors
    val results = state.results
    val text = when {
        results.isSearching && results.results.isEmpty() -> stringResource(R.string.epub_searching)

        results.results.isEmpty() -> stringResource(R.string.epub_no_results)

        else -> stringResource(
            R.string.epub_results_summary,
            pluralStringResource(R.plurals.epub_result_count, results.results.size, results.results.size),
            pluralStringResource(R.plurals.epub_chapter_count, state.chapterCount, state.chapterCount),
        )
    }
    HorizontalDivider(thickness = Sizes.divider, color = colors.divider)
    Text(
        text = text,
        style = ReaderTheme.typography.label,
        fontWeight = FontWeight.Normal,
        color = colors.muted,
        modifier = Modifier.fillMaxWidth().background(
            colors.chip.copy(alpha = 0.4f),
        ).padding(Spacing.screenHorizontal, Spacing.s10),
    )
    HorizontalDivider(thickness = Sizes.divider, color = colors.divider)
}

@Composable
private fun Results(state: SearchUiState, actions: SearchActions) {
    val colors = ReaderTheme.colors
    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - LOAD_MORE_THRESHOLD
        }
    }
    LaunchedEffect(nearEnd, state.results.results.size) {
        if (nearEnd && !state.results.isComplete) actions.onLoadMore()
    }
    val groups = state.results.results.groupBy { it.chapterTitle }
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 24.dp)) {
        groups.forEach { (chapter, results) ->
            item(key = "header-$chapter") {
                Text(
                    text = (chapter ?: "").uppercase(),
                    style = ReaderTheme.typography.overline,
                    color = colors.muted,
                    modifier = Modifier
                        .padding(
                            start = Spacing.screenHorizontal,
                            end = Spacing.screenHorizontal,
                            top = Spacing.s20,
                            bottom = Spacing.s4,
                        )
                        .semantics { heading() },
                )
            }
            items(results) { result -> ResultRow(result, onClick = { actions.onOpen(result) }) }
        }
    }
}

@Composable
private fun ResultRow(result: SearchResult, onClick: () -> Unit) {
    val colors = ReaderTheme.colors
    val markStyle = SpanStyle(
        background = result.highlightColor?.fill(colors.isDark) ?: SearchHitFill,
        fontWeight = FontWeight.SemiBold,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.s12),
        verticalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        Text(
            text = buildAnnotatedString {
                val before = result.before.replace(WHITESPACE, " ")
                val after = result.after.replace(WHITESPACE, " ")
                if (before.length > SNIPPET_CONTEXT) append("…")
                append(before.takeLast(SNIPPET_CONTEXT).trimStart())
                withStyle(markStyle) { append(result.match) }
                append(after.take(SNIPPET_CONTEXT).trimEnd())
                if (after.length > SNIPPET_CONTEXT) append("…")
            },
            style = ReaderTheme.typography.bookExcerpt,
            color = colors.text,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        result.page?.let {
            Text(
                stringResource(R.string.epub_page_label, it),
                style = ReaderTheme.typography.caption,
                color = colors.muted,
            )
        }
    }
    HorizontalDivider(thickness = Sizes.divider, color = colors.divider)
}

private val WHITESPACE = Regex("\\s+")

@Composable
private fun RecentSearches(recent: List<String>, onPick: (String) -> Unit) {
    if (recent.isEmpty()) return
    val colors = ReaderTheme.colors
    Column(Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.s8)) {
        Text(
            text = stringResource(R.string.epub_recent_searches).uppercase(),
            style = ReaderTheme.typography.overline,
            color = colors.muted,
            modifier = Modifier.padding(bottom = Spacing.s8).semantics { heading() },
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
            verticalArrangement = Arrangement.spacedBy(Spacing.s8),
        ) {
            recent.forEach { text ->
                Row(
                    modifier = Modifier
                        .heightIn(min = Sizes.touchTarget)
                        .padding(vertical = Spacing.s6)
                        .clip(RoundedCornerShape(50))
                        .background(colors.chip)
                        .clickable(onClick = { onPick(text) })
                        .padding(horizontal = Spacing.s14),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s6),
                ) {
                    Icon(
                        Icons.Rounded.History,
                        contentDescription = null,
                        tint = colors.muted,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text,
                        style = ReaderTheme.typography.bookExcerpt.copy(fontSize = 15.sp),
                        color = colors.text,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SearchPreview(@PreviewParameter(ReadingThemePreviewProvider::class) theme: ReadingTheme) {
    val location = BookLocation("{}")
    EpubTheme(theme) {
        SearchScreen(
            state = SearchUiState(
                query = "அன்பு",
                results = SearchResults(
                    listOf(
                        SearchResult(
                            location,
                            "2. அன்பு",
                            "உங்களை அழைக்கும் போது ",
                            "அன்பு",
                            " உங்களைப் பின்தொடருங்கள்",
                            15,
                        ),
                        SearchResult(location, "3. திருமணம்", "நீங்கள் ", "அன்பு", " செய்யுங்கள்", 18),
                    ),
                ),
            ),
            actions = SearchActions(),
        )
    }
}
