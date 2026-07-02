package com.jskaleel.reader.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jskaleel.reader.domain.model.Bookmark
import com.jskaleel.reader.domain.model.Highlight
import com.jskaleel.reader.presentation.MarksTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarksSheet(
    tab: MarksTab,
    highlights: List<Highlight>,
    bookmarks: List<Bookmark>,
    colors: ChromeColors,
    onTabChange: (MarksTab) -> Unit,
    onHighlightSelected: (String) -> Unit,
    onRemoveHighlight: (String) -> Unit,
    onBookmarkSelected: (String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.background) {
        Text(
            text = "குறிப்புகள்",
            color = colors.onBackground,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )

        TabRow(selectedTabIndex = tab.ordinal, containerColor = colors.background, contentColor = colors.accent) {
            MarksTab.entries.forEach { entry ->
                Tab(
                    selected = tab == entry,
                    onClick = { onTabChange(entry) },
                    text = { Text(entry.label(), fontSize = 13.sp, color = colors.onBackground) },
                )
            }
        }

        val notes = highlights.filter { !it.note.isNullOrBlank() }
        LazyColumn(
            modifier = Modifier.navigationBarsPadding(),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            when (tab) {
                MarksTab.HIGHLIGHTS -> items(highlights) { highlight ->
                    HighlightRow(
                        highlight = highlight,
                        colors = colors,
                        showNote = false,
                        onClick = { onHighlightSelected(highlight.locatorJson) },
                        onDelete = { onRemoveHighlight(highlight.id) },
                    )
                    HorizontalDivider(color = colors.divider)
                }

                MarksTab.NOTES -> items(notes) { highlight ->
                    HighlightRow(
                        highlight = highlight,
                        colors = colors,
                        showNote = true,
                        onClick = { onHighlightSelected(highlight.locatorJson) },
                        onDelete = { onRemoveHighlight(highlight.id) },
                    )
                    HorizontalDivider(color = colors.divider)
                }

                MarksTab.BOOKMARKS -> items(bookmarks) { bookmark ->
                    BookmarkRow(
                        bookmark = bookmark,
                        colors = colors,
                        onClick = { onBookmarkSelected(bookmark.locatorJson) },
                        onDelete = { onDeleteBookmark(bookmark.id) },
                    )
                    HorizontalDivider(color = colors.divider)
                }
            }
        }
    }
}

@Composable
private fun HighlightRow(
    highlight: Highlight,
    colors: ChromeColors,
    showNote: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(Color(highlight.tint)),
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(text = highlight.quote, color = colors.onBackground, fontSize = 14.sp, maxLines = 2)
            if (showNote && !highlight.note.isNullOrBlank()) {
                Text(text = highlight.note, color = colors.onBackgroundMuted, fontSize = 12.sp, maxLines = 2)
            }
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = colors.onBackgroundMuted)
        }
    }
}

@Composable
private fun BookmarkRow(
    bookmark: Bookmark,
    colors: ChromeColors,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = bookmark.label.ifBlank { "நிலை" },
            color = colors.onBackground,
            fontSize = 14.sp,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = colors.onBackgroundMuted)
        }
    }
}

private fun MarksTab.label(): String = when (this) {
    MarksTab.HIGHLIGHTS -> "சிறப்பம்சம்"
    MarksTab.NOTES -> "குறிப்புகள்"
    MarksTab.BOOKMARKS -> "புத்தகக்குறி"
}
